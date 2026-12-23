-- V3.37: Menu ab server (Supabase) par rahega, taaki Admin ka add kiya item sab customers ke phone par dikhe.
-- Additive & safe: koi data delete nahi hota. Zaroori: public.current_staff_role() pehle se maujood ho (migration 202611160001).

CREATE TABLE IF NOT EXISTS public.menu_items (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name text NOT NULL UNIQUE,
  category text NOT NULL DEFAULT 'COMBO',
  price integer NOT NULL DEFAULT 0 CHECK (price >= 0),
  description text NOT NULL DEFAULT '',
  emoji text NOT NULL DEFAULT '🍽️',
  available boolean NOT NULL DEFAULT true,
  image_path text NOT NULL DEFAULT '',
  discount_percent integer NOT NULL DEFAULT 0 CHECK (discount_percent BETWEEN 0 AND 90),
  rating numeric(2,1) NOT NULL DEFAULT 0 CHECK (rating BETWEEN 0 AND 5),
  sort_order integer NOT NULL DEFAULT 0,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.menu_items ENABLE ROW LEVEL SECURITY;

-- Customer (anon) aur staff sab menu padh sakte hain.
GRANT SELECT ON public.menu_items TO anon, authenticated;
-- Likhne ka kaam sirf master/admin (RLS se) karenge.
GRANT INSERT, UPDATE, DELETE ON public.menu_items TO authenticated;

DROP POLICY IF EXISTS menu_public_read ON public.menu_items;
CREATE POLICY menu_public_read ON public.menu_items FOR SELECT TO anon, authenticated USING (true);

DROP POLICY IF EXISTS menu_staff_write ON public.menu_items;
CREATE POLICY menu_staff_write ON public.menu_items FOR ALL TO authenticated
  USING (public.current_staff_role() IN ('master','admin'))
  WITH CHECK (public.current_staff_role() IN ('master','admin'));
