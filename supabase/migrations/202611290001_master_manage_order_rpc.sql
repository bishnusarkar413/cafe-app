-- V3.18: Master ke liye Order Cancel / Delete seedha database function se (Edge Function ki zaroorat nahi).
-- Sirf active, unblocked MASTER chala sakta hai. Additive: kuch purana delete nahi hota jab tak Master khud Delete na dabaye.
CREATE OR REPLACE FUNCTION public.master_manage_order(p_action text, p_order_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_status text;
  v_proof text;
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM public.staff_profiles sp
    WHERE sp.user_id = auth.uid() AND sp.staff_role = 'master'
      AND sp.is_active = true AND sp.is_blocked = false
  ) THEN
    RAISE EXCEPTION 'Master permission required' USING ERRCODE = '42501';
  END IF;

  SELECT o.status, o.delivery_proof_path INTO v_status, v_proof FROM public.orders o WHERE o.id = p_order_id;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Order नहीं मिला';
  END IF;

  IF p_action = 'cancel' THEN
    IF v_status = 'delivered' THEN RAISE EXCEPTION 'Delivered order cancel नहीं हो सकता'; END IF;
    UPDATE public.orders SET status = 'cancelled', updated_at = now() WHERE id = p_order_id;
    RETURN jsonb_build_object('success', true, 'status', 'cancelled');
  ELSIF p_action = 'delete' THEN
    DELETE FROM public.delivery_locations WHERE order_id = p_order_id;
    DELETE FROM public.orders WHERE id = p_order_id;
    RETURN jsonb_build_object('success', true, 'deleted', true, 'proof_path', v_proof);
  END IF;
  RAISE EXCEPTION 'Unsupported action';
END $$;

REVOKE ALL ON FUNCTION public.master_manage_order(text, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.master_manage_order(text, uuid) TO authenticated;

-- Delivery photo ki file bhi Master app se hata sake (optional; fail hone par bhi order delete ho jata hai).
DROP POLICY IF EXISTS master_read_delivery_proofs ON storage.objects;
CREATE POLICY master_read_delivery_proofs ON storage.objects FOR SELECT TO authenticated
  USING (bucket_id = 'delivery-proofs' AND public.current_staff_role() = 'master');
DROP POLICY IF EXISTS master_delete_delivery_proofs ON storage.objects;
CREATE POLICY master_delete_delivery_proofs ON storage.objects FOR DELETE TO authenticated
  USING (bucket_id = 'delivery-proofs' AND public.current_staff_role() = 'master');
