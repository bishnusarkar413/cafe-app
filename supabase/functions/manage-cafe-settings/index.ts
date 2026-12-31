// Deploy: supabase functions deploy manage-cafe-settings
// Requires SUPABASE_URL, SUPABASE_ANON_KEY and SUPABASE_SERVICE_ROLE_KEY as Edge Function secrets.
// get: master + admin | set_delivery_fee: master + admin | save (sab settings): sirf master
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';
const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type', 'Access-Control-Allow-Methods': 'POST, OPTIONS' };
Deno.serve(async (req) => {
  const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
  if (req.method === 'OPTIONS') return new Response('ok', { headers: cors });
  if (req.method !== 'POST') return json({ error: 'POST required' }, 405);
  const auth = req.headers.get('Authorization'); if (!auth) return json({ error: 'Authentication required' }, 401);
  const url = Deno.env.get('SUPABASE_URL'), anon = Deno.env.get('SUPABASE_ANON_KEY'), service = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  if (!url || !anon || !service) return json({ error: 'Backend secrets missing' }, 500);
  const caller = createClient(url, anon, { global: { headers: { Authorization: auth } } });
  const { data: ud, error: ue } = await caller.auth.getUser(); if (ue || !ud.user) return json({ error: 'Invalid session' }, 401);
  const admin = createClient(url, service);
  const { data: profile } = await admin.from('staff_profiles').select('staff_role,is_active,is_blocked').eq('user_id', ud.user.id).maybeSingle();
  const role = profile?.staff_role;
  if (!profile || !profile.is_active || profile.is_blocked || !['master', 'admin'].includes(role ?? '')) return json({ error: 'Master or Admin permission required' }, 403);
  let body: any; try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  if (body.action === 'get') {
    const { data, error } = await admin.from('cafe_settings').select('setting_key,setting_value'); if (error) return json({ error: error.message }, 500);
    const settings: Record<string, unknown> = {}; for (const row of data ?? []) settings[row.setting_key] = row.setting_value;
    return json({ settings });
  }
  if (body.action === 'set_delivery_fee') {
    const fee = Number(body.delivery_fee);
    if (!Number.isInteger(fee) || fee < 0 || fee > 10000) return json({ error: 'Delivery fee 0 se 10000 ke beech poora number honi chahiye' }, 400);
    const { error } = await admin.from('cafe_settings').upsert({ setting_key: 'delivery_fee', setting_value: fee, updated_at: new Date().toISOString() }, { onConflict: 'setting_key' });
    if (error) return json({ error: error.message }, 500);
    await admin.from('audit_log').insert({ actor: ud.user.id, action: `delivery fee set to ${fee} by ${role}` });
    return json({ success: true, delivery_fee: fee });
  }
  if (role !== 'master') return json({ error: 'Master permission required' }, 403);
  if (body.action !== 'save' || !body.settings || typeof body.settings !== 'object') return json({ error: 'Unsupported action' }, 400);
  const s = body.settings; const fee = Number(s.delivery_fee);
  if (!Number.isFinite(fee) || fee < 0 || fee > 10000 || typeof s.accepting_orders !== 'boolean') return json({ error: 'Invalid settings values' }, 400);
  const safe = { accepting_orders: s.accepting_orders, delivery_fee: fee, contact_phone: String(s.contact_phone ?? '').slice(0, 30), announcement: String(s.announcement ?? '').slice(0, 300),
    offer_enabled: s.offer_enabled === true, offer_title: String(s.offer_title ?? '').slice(0, 60), offer_text: String(s.offer_text ?? '').slice(0, 300),
    cafe_address: String(s.cafe_address ?? '').slice(0, 250), cafe_location: String(s.cafe_location ?? '').slice(0, 40) };
  const rows = Object.entries(safe).map(([setting_key, setting_value]) => ({ setting_key, setting_value, updated_at: new Date().toISOString() }));
  const { error } = await admin.from('cafe_settings').upsert(rows, { onConflict: 'setting_key' }); if (error) return json({ error: error.message }, 500);
  await admin.from('audit_log').insert({ actor: ud.user.id, action: 'settings save' });
  return json({ success: true, settings: safe });
});
