-- V3.9: Delivery photo proof + delivery boy ko customer ka number/address sirf active order tak.
-- Additive. Purana order data delete nahi hota; Master/Admin ke records poore rehte hain.
ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS delivered_at timestamptz,
  ADD COLUMN IF NOT EXISTS delivery_proof_path text;

-- Delivery boy sirf apne ACTIVE order dekh sakta hai. Delivered/cancelled order uske liye gayab ho jata hai
-- (customer ka number + address delivery app se hat jata hai). Master/Admin sab dekhte rehte hain.
DROP POLICY IF EXISTS orders_staff_read ON public.orders;
CREATE POLICY orders_staff_read ON public.orders
FOR SELECT TO authenticated
USING (
  EXISTS (
    SELECT 1 FROM public.staff_profiles sp
    WHERE sp.user_id = auth.uid() AND sp.is_active = true AND sp.is_blocked = false
      AND sp.staff_role IN ('master', 'admin')
  )
  OR (
    EXISTS (
      SELECT 1 FROM public.staff_profiles sp
      WHERE sp.user_id = auth.uid() AND sp.is_active = true AND sp.is_blocked = false
        AND sp.staff_role = 'delivery_boy'
        AND sp.user_id = public.orders.assigned_delivery_user_id
    )
    AND COALESCE(public.orders.status, 'placed') NOT IN ('delivered', 'completed', 'cancelled')
  )
);

-- Delivery boy seedha status='delivered' nahi kar sakta; sirf photo ke saath complete-delivery function se.
CREATE OR REPLACE FUNCTION public.block_direct_delivered()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = public
AS $$
BEGIN
  IF NEW.status = 'delivered' AND OLD.status IS DISTINCT FROM 'delivered'
     AND public.current_staff_role() = 'delivery_boy' THEN
    RAISE EXCEPTION 'Delivery complete karne ke liye photo zaroori hai';
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS orders_block_direct_delivered ON public.orders;
CREATE TRIGGER orders_block_direct_delivered BEFORE UPDATE ON public.orders
  FOR EACH ROW EXECUTE FUNCTION public.block_direct_delivered();

-- Private bucket for delivery photos (service role hi likh/padh sakta hai).
INSERT INTO storage.buckets (id, name, public) VALUES ('delivery-proofs', 'delivery-proofs', false)
ON CONFLICT (id) DO NOTHING;
