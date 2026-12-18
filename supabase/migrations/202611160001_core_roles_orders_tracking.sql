-- 24 MEMORY RECORD CAFE - align existing Supabase schema for Android client.
-- Safe/additive for the existing staff_profiles table; does not delete user data.

-- Existing app schema uses staff_role/login_id/is_active/is_blocked.
ALTER TABLE public.staff_profiles
  ADD COLUMN IF NOT EXISTS login_id text,
  ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true,
  ADD COLUMN IF NOT EXISTS is_blocked boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

ALTER TABLE public.staff_profiles DROP CONSTRAINT IF EXISTS staff_profiles_staff_role_check;
ALTER TABLE public.staff_profiles ADD CONSTRAINT staff_profiles_staff_role_check
  CHECK (staff_role IN ('master', 'admin', 'delivery_boy'));

CREATE OR REPLACE FUNCTION public.current_staff_role()
RETURNS text LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$ SELECT staff_role FROM public.staff_profiles
      WHERE user_id = auth.uid() AND is_active = true AND is_blocked = false LIMIT 1 $$;

CREATE OR REPLACE FUNCTION public.is_staff_active()
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$ SELECT EXISTS (SELECT 1 FROM public.staff_profiles
      WHERE user_id = auth.uid() AND is_active = true AND is_blocked = false) $$;
GRANT EXECUTE ON FUNCTION public.current_staff_role() TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_staff_active() TO authenticated;
GRANT SELECT ON public.staff_profiles TO authenticated;
REVOKE INSERT, UPDATE, DELETE ON public.staff_profiles FROM authenticated;

-- Additive columns expected by the Android order dashboard. Existing columns/data remain intact.
ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS customer_name text,
  ADD COLUMN IF NOT EXISTS customer_phone text,
  ADD COLUMN IF NOT EXISTS delivery_address text,
  ADD COLUMN IF NOT EXISTS status text DEFAULT 'placed',
  ADD COLUMN IF NOT EXISTS assigned_delivery_user_id uuid REFERENCES auth.users(id),
  ADD COLUMN IF NOT EXISTS total_amount numeric(10,2) DEFAULT 0,
  ADD COLUMN IF NOT EXISTS created_at timestamptz DEFAULT now(),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz DEFAULT now();

-- Standardized GPS fields added to the existing delivery_locations table.
ALTER TABLE public.delivery_locations
  ADD COLUMN IF NOT EXISTS delivery_user_id uuid REFERENCES auth.users(id) ON DELETE CASCADE,
  ADD COLUMN IF NOT EXISTS order_id uuid,
  ADD COLUMN IF NOT EXISTS latitude double precision,
  ADD COLUMN IF NOT EXISTS longitude double precision,
  ADD COLUMN IF NOT EXISTS accuracy_m double precision,
  ADD COLUMN IF NOT EXISTS recorded_at timestamptz NOT NULL DEFAULT now();
CREATE INDEX IF NOT EXISTS delivery_locations_latest_idx
  ON public.delivery_locations(delivery_user_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS orders_assignee_status_idx
  ON public.orders(assigned_delivery_user_id, status);
GRANT SELECT ON public.orders TO authenticated;
REVOKE UPDATE ON public.orders FROM authenticated;
GRANT UPDATE (status, updated_at, assigned_delivery_user_id) ON public.orders TO authenticated;
GRANT SELECT, INSERT ON public.delivery_locations TO authenticated;

ALTER TABLE public.staff_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.delivery_locations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS staff_read_self_or_master ON public.staff_profiles;
DROP POLICY IF EXISTS staff_read_self_or_management ON public.staff_profiles;
CREATE POLICY staff_read_self_or_management ON public.staff_profiles FOR SELECT TO authenticated
  USING (user_id = auth.uid() OR public.current_staff_role() IN ('master','admin'));

DROP POLICY IF EXISTS orders_staff_read ON public.orders;
CREATE POLICY orders_staff_read ON public.orders FOR SELECT TO authenticated
  USING (public.current_staff_role() IN ('master','admin') OR
        (public.current_staff_role() = 'delivery_boy' AND assigned_delivery_user_id = auth.uid()));
DROP POLICY IF EXISTS orders_staff_update ON public.orders;
CREATE POLICY orders_staff_update ON public.orders FOR UPDATE TO authenticated
  USING (public.current_staff_role() IN ('master','admin') OR
        (public.current_staff_role() = 'delivery_boy' AND assigned_delivery_user_id = auth.uid()))
  WITH CHECK (public.current_staff_role() IN ('master','admin') OR
        (public.current_staff_role() = 'delivery_boy' AND assigned_delivery_user_id = auth.uid()));

DROP POLICY IF EXISTS locations_insert_self ON public.delivery_locations;
CREATE POLICY locations_insert_self ON public.delivery_locations FOR INSERT TO authenticated
  WITH CHECK (delivery_user_id = auth.uid() AND public.current_staff_role() = 'delivery_boy');
DROP POLICY IF EXISTS locations_read_staff ON public.delivery_locations;
CREATE POLICY locations_read_staff ON public.delivery_locations FOR SELECT TO authenticated
  USING (public.current_staff_role() IN ('master','admin') OR
        (public.current_staff_role() = 'delivery_boy' AND delivery_user_id = auth.uid()));

DO $$ BEGIN
  ALTER PUBLICATION supabase_realtime ADD TABLE public.orders;
EXCEPTION WHEN duplicate_object THEN NULL; WHEN undefined_object THEN NULL; END $$;
DO $$ BEGIN
  ALTER PUBLICATION supabase_realtime ADD TABLE public.delivery_locations;
EXCEPTION WHEN duplicate_object THEN NULL; WHEN undefined_object THEN NULL; END $$;
