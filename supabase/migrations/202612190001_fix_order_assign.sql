-- V3.28: Order assign / status update fix. Additive & safe (koi data delete nahi hota).
-- Master/Admin/Delivery ke liye orders UPDATE permission aur policy dobara theek karta hai.

ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS items jsonb,
  ADD COLUMN IF NOT EXISTS customer_latitude double precision,
  ADD COLUMN IF NOT EXISTS customer_longitude double precision,
  ADD COLUMN IF NOT EXISTS tracking_token_hash text,
  ADD COLUMN IF NOT EXISTS delivered_at timestamptz,
  ADD COLUMN IF NOT EXISTS delivery_proof_path text,
  ADD COLUMN IF NOT EXISTS assigned_delivery_user_id uuid REFERENCES auth.users(id),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz DEFAULT now();

-- Purane status CHECK constraint (agar ho) assign/flow ko na roke.
DO $$ DECLARE c record; BEGIN
  FOR c IN SELECT conname FROM pg_constraint
           WHERE conrelid = 'public.orders'::regclass AND contype = 'c'
             AND pg_get_constraintdef(oid) ILIKE '%status%' LOOP
    EXECUTE format('ALTER TABLE public.orders DROP CONSTRAINT %I', c.conname);
  END LOOP;
END $$;
ALTER TABLE public.orders ADD CONSTRAINT orders_status_check CHECK (status IN
  ('placed','accepted','preparing','ready_for_pickup','picked_up','out_for_delivery','delivered','completed','cancelled'));

GRANT SELECT ON public.orders TO authenticated;
GRANT UPDATE (status, updated_at, assigned_delivery_user_id) ON public.orders TO authenticated;

ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS orders_staff_update ON public.orders;
CREATE POLICY orders_staff_update ON public.orders FOR UPDATE TO authenticated
USING (
  EXISTS (SELECT 1 FROM public.staff_profiles sp WHERE sp.user_id = auth.uid()
          AND sp.is_active = true AND sp.is_blocked = false AND sp.staff_role IN ('master','admin'))
  OR (EXISTS (SELECT 1 FROM public.staff_profiles sp WHERE sp.user_id = auth.uid()
          AND sp.is_active = true AND sp.is_blocked = false AND sp.staff_role = 'delivery_boy')
      AND assigned_delivery_user_id = auth.uid())
)
WITH CHECK (
  EXISTS (SELECT 1 FROM public.staff_profiles sp WHERE sp.user_id = auth.uid()
          AND sp.is_active = true AND sp.is_blocked = false AND sp.staff_role IN ('master','admin'))
  OR (EXISTS (SELECT 1 FROM public.staff_profiles sp WHERE sp.user_id = auth.uid()
          AND sp.is_active = true AND sp.is_blocked = false AND sp.staff_role = 'delivery_boy')
      AND assigned_delivery_user_id = auth.uid())
);
