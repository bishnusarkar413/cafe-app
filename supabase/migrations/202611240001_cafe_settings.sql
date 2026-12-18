-- Additive settings storage for 24 MEMORY RECORD CAFE. Does not alter existing customer/staff/order rows.
CREATE TABLE IF NOT EXISTS public.cafe_settings (
  setting_key text PRIMARY KEY,
  setting_value jsonb NOT NULL DEFAULT '{}'::jsonb,
  updated_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE public.cafe_settings ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.cafe_settings FROM anon, authenticated;
