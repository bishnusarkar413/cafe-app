-- V3.27: Customer personal data retention (Play Store Data Safety ke liye).
-- Order delivered/cancelled hone ke 24 ghante baad customer ka naam, phone, address, location aur tracking code mita diya jata hai.
-- Items aur total (bina personal data ke) records ke liye rehte hain. Rider GPS history bhi hat jati hai.
-- Additive: koi table/column delete nahi hota.

CREATE OR REPLACE FUNCTION public.scrub_order_personal_data(p_order_id uuid)
RETURNS void LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  UPDATE public.orders
     SET customer_name = '[deleted]',
         customer_phone = '[deleted]',
         delivery_address = '[deleted]',
         customer_latitude = NULL,
         customer_longitude = NULL,
         tracking_token_hash = NULL,
         updated_at = now()
   WHERE id = p_order_id;
  DELETE FROM public.delivery_locations WHERE order_id = p_order_id;
$$;

CREATE OR REPLACE FUNCTION public.purge_finished_customer_data()
RETURNS integer LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE r record; n integer := 0;
BEGIN
  FOR r IN
    SELECT id FROM public.orders
     WHERE status IN ('delivered', 'cancelled')
       AND coalesce(delivered_at, updated_at, created_at) < now() - interval '24 hours'
       AND (customer_phone IS DISTINCT FROM '[deleted]' OR customer_latitude IS NOT NULL OR tracking_token_hash IS NOT NULL)
  LOOP
    PERFORM public.scrub_order_personal_data(r.id);
    n := n + 1;
  END LOOP;
  RETURN n;
END $$;

REVOKE ALL ON FUNCTION public.scrub_order_personal_data(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.purge_finished_customer_data() FROM PUBLIC, anon, authenticated;

-- Roz/ghante chalane ke liye pg_cron (Supabase Dashboard > Database > Extensions me pg_cron ON karein).
DO $$ BEGIN
  CREATE EXTENSION IF NOT EXISTS pg_cron;
  PERFORM cron.unschedule('purge-finished-customer-data') WHERE EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'purge-finished-customer-data');
  PERFORM cron.schedule('purge-finished-customer-data', '15 * * * *', 'SELECT public.purge_finished_customer_data()');
EXCEPTION WHEN OTHERS THEN
  RAISE NOTICE 'pg_cron schedule nahi bana (%). Dashboard me pg_cron ON karke is file ko dobara chalayein.', SQLERRM;
END $$;
