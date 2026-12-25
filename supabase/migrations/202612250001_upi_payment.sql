-- UPI payment: order tabhi confirm hoga jab Admin "Payment mila" dabaye.
alter table public.orders add column if not exists payment_status text;
alter table public.orders add column if not exists payment_utr text;
-- Purane orders NULL rahenge (un par rok nahi); naye orders 'pending'.
alter table public.orders alter column payment_status set default 'pending';
create unique index if not exists orders_payment_utr_unique
  on public.orders (payment_utr) where payment_utr is not null;

create table if not exists public.payment_config (
  id int primary key default 1 check (id = 1),
  upi_id text not null,
  payee_name text not null default '24 MEMORY RECORD CAFE'
);
alter table public.payment_config enable row level security;

create or replace function public.guard_order_payment()
returns trigger language plpgsql set search_path = public as $$
begin
  if new.payment_status is distinct from old.payment_status
     and auth.role() = 'authenticated'
     and coalesce(public.current_staff_role(), '') not in ('master','admin') then
    raise exception 'Payment status sirf Admin badal sakta hai';
  end if;
  if new.status is distinct from old.status
     and new.status not in ('placed','cancelled')
     and new.payment_status is not null and new.payment_status <> 'paid' then
    raise exception 'Payment confirm hone se pehle order aage nahi badhega';
  end if;
  return new;
end $$;
drop trigger if exists guard_order_payment on public.orders;
create trigger guard_order_payment before update on public.orders
  for each row execute function public.guard_order_payment();

create or replace function public.customer_payment_info(p_token text)
returns jsonb language sql security definer set search_path = public as $$
  select jsonb_build_object(
    'amount', o.total_amount, 'status', o.status,
    'payment_status', o.payment_status, 'utr', o.payment_utr,
    'upi_id', c.upi_id, 'payee_name', c.payee_name)
  from orders o left join payment_config c on c.id = 1
  where o.tracking_token_hash = encode(sha256(convert_to(p_token,'UTF8')),'hex')
$$;

create or replace function public.submit_payment_utr(p_token text, p_utr text)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if p_utr !~ '^[0-9]{12}$' then raise exception 'UTR 12 ank ka hona chahiye'; end if;
  update orders set payment_utr = p_utr, payment_status = 'submitted'
   where tracking_token_hash = encode(sha256(convert_to(p_token,'UTF8')),'hex')
     and status = 'placed' and payment_status in ('pending','submitted','rejected');
  if not found then raise exception 'Is order par payment jama nahi ho sakta'; end if;
  return public.customer_payment_info(p_token);
exception when unique_violation then
  raise exception 'Yeh UTR pehle hi istemal ho chuka hai';
end $$;

create or replace function public.confirm_payment(p_order_id uuid, p_received boolean)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if coalesce(public.current_staff_role(), '') not in ('master','admin') then
    raise exception 'Sirf Admin/Master';
  end if;
  update orders set
    payment_status = case when p_received then 'paid' else 'rejected' end,
    status = case when p_received then 'accepted' else status end
   where id = p_order_id and status = 'placed';
  if not found then raise exception 'Order nahi mila ya pehle hi aage badh chuka hai'; end if;
  return jsonb_build_object('ok', true);
end $$;

revoke all on function public.confirm_payment(uuid, boolean) from public, anon;
grant execute on function public.confirm_payment(uuid, boolean) to authenticated;
grant execute on function public.customer_payment_info(text) to anon, authenticated;
grant execute on function public.submit_payment_utr(text, text) to anon, authenticated;
notify pgrst, 'reload schema';
