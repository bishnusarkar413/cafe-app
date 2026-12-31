-- Rate limit, audit log, logged-in devices. Additive.
create table if not exists public.rate_limits (k text primary key, start timestamptz not null, n int not null);
alter table public.rate_limits enable row level security;
revoke all on public.rate_limits from anon, authenticated;

create or replace function public.hit_rate(p_key text, p_max int, p_seconds int)
returns boolean language plpgsql security definer set search_path = public as $$
declare v int;
begin
  insert into rate_limits as r (k, start, n) values (p_key, now(), 1)
  on conflict (k) do update set
    n = case when r.start < now() - make_interval(secs => p_seconds) then 1 else r.n + 1 end,
    start = case when r.start < now() - make_interval(secs => p_seconds) then now() else r.start end
  returning n into v;
  return v <= p_max;
end $$;
revoke all on function public.hit_rate(text,int,int) from public, anon, authenticated;
grant execute on function public.hit_rate(text,int,int) to service_role;

create table if not exists public.audit_log (
  id bigint generated always as identity primary key,
  at timestamptz not null default clock_timestamp(),
  actor uuid, action text not null, target text, detail text,
  prev_hash text, hash text);
alter table public.audit_log enable row level security;
revoke all on public.audit_log from anon, authenticated, service_role;
grant select on public.audit_log to authenticated;
grant select, insert on public.audit_log to service_role;
drop policy if exists audit_master_read on public.audit_log;
create policy audit_master_read on public.audit_log for select to authenticated
  using (public.current_staff_role() = 'master');

create or replace function public.audit_chain() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  perform pg_advisory_xact_lock(724001);
  select hash into new.prev_hash from audit_log order by id desc limit 1;
  new.hash := encode(sha256(convert_to(concat_ws('|', new.prev_hash, extract(epoch from new.at), new.actor, new.action, new.target, new.detail),'UTF8')),'hex');
  return new;
end $$;
drop trigger if exists audit_chain on public.audit_log;
create trigger audit_chain before insert on public.audit_log for each row execute function public.audit_chain();

create or replace function public.audit_locked() returns trigger language plpgsql as $$
begin raise exception 'audit_log badla ya mitaya nahi ja sakta'; end $$;
drop trigger if exists audit_locked on public.audit_log;
create trigger audit_locked before update or delete or truncate on public.audit_log
  for each statement execute function public.audit_locked();

-- Sirf badle hue column ke naam, customer data nahi.
create or replace function public.audit_row() returns trigger
language plpgsql security definer set search_path = public as $$
declare o jsonb := case when tg_op <> 'INSERT' then to_jsonb(old) else '{}' end;
        n jsonb := case when tg_op <> 'DELETE' then to_jsonb(new) else '{}' end;
        r jsonb; cols text;
begin
  r := case when tg_op = 'DELETE' then o else n end;
  select string_agg(key, ',' order by key) into cols from jsonb_each(o || n) where o->key is distinct from n->key;
  insert into audit_log(actor, action, target, detail) values (auth.uid(), tg_table_name || ' ' || tg_op,
    coalesce(r->>'id', r->>'user_id', r->>'setting_key'), cols);
  return null;
end $$;
do $$ declare t text; begin
  foreach t in array array['orders','menu_items','staff_profiles','payment_config','cafe_settings'] loop
    if to_regclass('public.'||t) is not null then
      execute format('drop trigger if exists audit_row on public.%I', t);
      execute format('create trigger audit_row after insert or update or delete on public.%I for each row execute function public.audit_row()', t);
    end if;
  end loop;
end $$;

-- Staff apne logged-in devices dekhe aur hataye.
create or replace function public.my_sessions()
returns table(id uuid, device text, ip text, since timestamptz, is_current boolean)
language sql security definer set search_path = public, auth as $$
  select s.id, s.user_agent, host(s.ip), s.created_at, s.id::text = auth.jwt()->>'session_id'
  from auth.sessions s where s.user_id = auth.uid() order by s.created_at desc
$$;
create or replace function public.revoke_session(p_id uuid)
returns void language sql security definer set search_path = public, auth as $$
  delete from auth.sessions where id = p_id and user_id = auth.uid()
$$;
revoke all on function public.my_sessions() from public, anon;
revoke all on function public.revoke_session(uuid) from public, anon;
grant execute on function public.my_sessions(), public.revoke_session(uuid) to authenticated;
notify pgrst, 'reload schema';
