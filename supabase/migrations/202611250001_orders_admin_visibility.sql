-- 24 MEMORY RECORD CAFE: ensure authenticated staff can read newly placed orders.
-- Additive and safe: does not delete or rewrite existing orders.
GRANT SELECT ON TABLE public.orders TO authenticated;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS orders_staff_read ON public.orders;
CREATE POLICY orders_staff_read ON public.orders
FOR SELECT TO authenticated
USING (
  EXISTS (
    SELECT 1 FROM public.staff_profiles sp
    WHERE sp.user_id = auth.uid()
      AND sp.is_active = true
      AND sp.is_blocked = false
      AND sp.staff_role IN ('master', 'admin')
  )
  OR EXISTS (
    SELECT 1 FROM public.staff_profiles sp
    WHERE sp.user_id = auth.uid()
      AND sp.is_active = true
      AND sp.is_blocked = false
      AND sp.staff_role = 'delivery_boy'
      AND sp.user_id = public.orders.assigned_delivery_user_id
  )
);
