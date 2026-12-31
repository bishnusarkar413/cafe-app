-- 202612310001_security.sql ke BAAD chalayein. pg_cron ON hona chahiye.
create table if not exists public.orders_archive (
  id uuid primary key, archived_at timestamptz not null default now(), data jsonb not null);
alter table public.orders_archive enable row level security;
revoke all on public.orders_archive from anon, authenticated;
create index if not exists orders_archive_utr on public.orders_archive ((data->>'payment_utr'));

-- Archive ho chuka UTR dobara istemal na ho.
create or replace function public.block_old_utr() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  if new.payment_utr is distinct from old.payment_utr and new.payment_utr is not null
     and exists (select 1 from orders_archive where data->>'payment_utr' = new.payment_utr) then
    raise exception 'Yeh UTR pehle hi istemal ho chuka hai';
  end if;
  return new;
end $$;
drop trigger if exists block_old_utr on public.orders;
create trigger block_old_utr before update on public.orders for each row execute function public.block_old_utr();

-- 90 din purane khatam orders archive me (customer ka naam/phone/address/location hata kar).
create or replace function public.archive_old_orders() returns void
language plpgsql security definer set search_path = public as $$
declare ids uuid[];
begin
  select array_agg(id) into ids from (
    select id from orders where status in ('delivered','completed','cancelled')
      and created_at < now() - interval '90 days' limit 1000 for update) x;
  if ids is null then return; end if;
  insert into orders_archive (id, data)
    select id, to_jsonb(o) - array['customer_name','customer_phone','delivery_address','customer_latitude','customer_longitude','tracking_token_hash']
    from orders o where id = any(ids) on conflict (id) do nothing;
  delete from delivery_locations where order_id = any(ids);
  delete from orders where id = any(ids);
  delete from rate_limits where start < now() - interval '1 day';
end $$;
revoke all on function public.archive_old_orders() from public, anon, authenticated;

-- Roz ki bikri (sirf delivered orders), pehle se jodi hui.
create materialized view if not exists public.daily_sales as
  select (created_at at time zone 'Asia/Kolkata')::date as day, count(*) as orders, sum(total_amount) as total
  from (
    select created_at, total_amount, status from public.orders
    union all
    select (data->>'created_at')::timestamptz, (data->>'total_amount')::numeric, data->>'status' from public.orders_archive
  ) a where status in ('delivered','completed') group by 1;
create unique index if not exists daily_sales_day on public.daily_sales(day);
revoke all on public.daily_sales from anon, authenticated;

create or replace function public.sales_report()
returns table(day date, orders bigint, total numeric)
language plpgsql security definer set search_path = public as $$
begin
  if coalesce(public.current_staff_role(), '') not in ('master','admin') then raise exception 'Sirf Admin/Master'; end if;
  return query select d.day, d.orders, d.total from daily_sales d order by d.day desc limit 30;
end $$;
revoke all on function public.sales_report() from public, anon;
grant execute on function public.sales_report() to authenticated;

create extension if not exists pg_cron;
select cron.schedule('archive-old-orders', '30 21 * * *', 'select public.archive_old_orders()');
select cron.schedule('refresh-daily-sales', '5 * * * *', 'refresh materialized view concurrently public.daily_sales');
notify pgrst, 'reload schema';
