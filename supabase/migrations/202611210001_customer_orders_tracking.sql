-- 24 MEMORY RECORD CAFE: customer checkout + private order tracking.
-- Additive migration. Run only after reviewing/backup of the production database.

ALTER TABLE public.orders
  ADD COLUMN IF NOT EXISTS customer_latitude double precision,
  ADD COLUMN IF NOT EXISTS customer_longitude double precision,
  ADD COLUMN IF NOT EXISTS tracking_token_hash text;

CREATE UNIQUE INDEX IF NOT EXISTS orders_tracking_token_hash_uidx
  ON public.orders(tracking_token_hash) WHERE tracking_token_hash IS NOT NULL;
CREATE INDEX IF NOT EXISTS delivery_locations_order_latest_idx
  ON public.delivery_locations(order_id, recorded_at DESC);

-- Keep order creation and token lookup server-side in the customer-orders Edge Function.
-- No anon INSERT/SELECT policy is added to orders.

DROP POLICY IF EXISTS locations_insert_self ON public.delivery_locations;
CREATE POLICY locations_insert_self ON public.delivery_locations FOR INSERT TO authenticated
  WITH CHECK (
    delivery_user_id = auth.uid()
    AND public.current_staff_role() = 'delivery_boy'
    AND order_id IS NOT NULL
    AND EXISTS (
      SELECT 1 FROM public.orders o
      WHERE o.id = delivery_locations.order_id
        AND o.assigned_delivery_user_id = auth.uid()
        AND o.status = 'out_for_delivery'
    )
  );

-- The Edge Function uses the service role; this table remains unavailable to anon.
