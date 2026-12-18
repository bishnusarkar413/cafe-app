// Deploy: supabase functions deploy manage-order
// Sirf MASTER: order Cancel ya hamesha ke liye Delete (delivery photo + GPS points samet).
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
  if (!profile || profile.staff_role !== 'master' || !profile.is_active || profile.is_blocked) return json({ error: 'Master permission required' }, 403);
  let body: any; try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  const orderId = String(body.order_id ?? '');
  if (!/^[0-9a-f-]{36}$/i.test(orderId)) return json({ error: 'Invalid order id' }, 400);
  const { data: order } = await admin.from('orders').select('id,status,delivery_proof_path').eq('id', orderId).maybeSingle();
  if (!order) return json({ error: 'Order नहीं मिला' }, 404);

  if (body.action === 'cancel') {
    if (order.status === 'delivered') return json({ error: 'Delivered order cancel नहीं हो सकता' }, 400);
    if (order.status === 'cancelled') return json({ success: true, status: 'cancelled' });
    const { error } = await admin.from('orders').update({ status: 'cancelled', updated_at: new Date().toISOString() }).eq('id', orderId);
    if (error) return json({ error: error.message }, 500);
    return json({ success: true, status: 'cancelled' });
  }

  if (body.action === 'delete') {
    if (order.delivery_proof_path) await admin.storage.from('delivery-proofs').remove([order.delivery_proof_path]);
    await admin.from('delivery_locations').delete().eq('order_id', orderId);
    const { error } = await admin.from('orders').delete().eq('id', orderId);
    if (error) return json({ error: error.message }, 500);
    return json({ success: true, deleted: true });
  }
  return json({ error: 'Unsupported action' }, 400);
});
