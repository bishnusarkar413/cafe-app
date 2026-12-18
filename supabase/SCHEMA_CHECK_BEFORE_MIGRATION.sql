-- READ-ONLY CHECK: run before applying the integration migration.
-- 1) Existing table columns
SELECT table_name, column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = 'public'
  AND table_name IN ('staff_profiles', 'orders', 'delivery_locations')
ORDER BY table_name, ordinal_position;

-- 2) Existing RLS policies on these tables
SELECT schemaname, tablename, policyname, cmd, roles, qual, with_check
FROM pg_policies
WHERE schemaname = 'public'
  AND tablename IN ('staff_profiles', 'orders', 'delivery_locations')
ORDER BY tablename, policyname;
