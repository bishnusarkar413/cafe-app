-- Cash on Delivery ON/OFF (pehle 202612250001_upi_payment.sql chalna zaroori hai).
alter table public.payment_config alter column upi_id set default '';
alter table public.payment_config add column if not exists cod_enabled boolean not null default false;
insert into public.payment_config (id) values (1) on conflict (id) do nothing;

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
     and new.payment_status is not null and new.payment_status not in ('paid','cod') then
    raise exception 'Payment confirm hone se pehle order aage nahi badhega';
  end if;
  return new;
end $$;

create or replace function public.customer_payment_info(p_token text)
returns jsonb language sql security definer set search_path = public as $$
  select jsonb_build_object(
    'amount', o.total_amount, 'status', o.status,
    'payment_status', o.payment_status, 'utr', o.payment_utr,
    'upi_id', c.upi_id, 'payee_name', c.payee_name,
    'cod_enabled', coalesce(c.cod_enabled, false))
  from orders o left join payment_config c on c.id = 1
  where o.tracking_token_hash = encode(sha256(convert_to(p_token,'UTF8')),'hex')
$$;

create or replace function public.choose_cod(p_token text)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from payment_config where id = 1 and cod_enabled) then
    raise exception 'Cash on Delivery abhi band hai';
  end if;
  update orders set payment_status = 'cod'
   where tracking_token_hash = encode(sha256(convert_to(p_token,'UTF8')),'hex')
     and status = 'placed' and payment_status in ('pending','rejected');
  if not found then raise exception 'Is order par Cash on Delivery nahi ho sakta'; end if;
  return public.customer_payment_info(p_token);
end $$;

-- p_enabled NULL ho to sirf halat padhta hai.
create or replace function public.cod_setting(p_enabled boolean default null)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if coalesce(public.current_staff_role(), '') not in ('master','admin') then
    raise exception 'Sirf Admin/Master';
  end if;
  if p_enabled is not null then
    update payment_config set cod_enabled = p_enabled where id = 1;
  end if;
  return (select jsonb_build_object('enabled', cod_enabled) from payment_config where id = 1);
end $$;

revoke all on function public.cod_setting(boolean) from public, anon;
grant execute on function public.cod_setting(boolean) to authenticated;
grant execute on function public.choose_cod(text) to anon, authenticated;
notify pgrst, 'reload schema';
