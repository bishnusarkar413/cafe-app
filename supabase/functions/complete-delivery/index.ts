// Deploy: supabase functions deploy complete-delivery
// Delivery boy photo bhejta hai -> order 'delivered' hota hai. Master/Admin 'proof_url' se photo dekh sakte hain.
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
  if (!profile || !profile.is_active || profile.is_blocked) return json({ error: 'Active staff account required' }, 403);
  let body: any; try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  const orderId = String(body.order_id ?? '');
  if (!/^[0-9a-f-]{36}$/i.test(orderId)) return json({ error: 'Invalid order id' }, 400);

  if (body.action === 'proof_url') {
    if (!['master', 'admin'].includes(profile.staff_role)) return json({ error: 'Master/Admin permission required' }, 403);
    const { data: o } = await admin.from('orders').select('delivery_proof_path').eq('id', orderId).maybeSingle();
    if (!o?.delivery_proof_path) return json({ error: 'इस order की delivery photo नहीं मिली' }, 404);
    const { data, error } = await admin.storage.from('delivery-proofs').createSignedUrl(o.delivery_proof_path, 300);
    if (error || !data) return json({ error: error?.message ?? 'Photo link नहीं बना' }, 500);
    return json({ url: data.signedUrl });
  }

  if (profile.staff_role !== 'delivery_boy') return json({ error: 'Delivery Boy permission required' }, 403);
  const { data: order } = await admin.from('orders').select('id,status,assigned_delivery_user_id').eq('id', orderId).maybeSingle();
  if (!order || order.assigned_delivery_user_id !== ud.user.id) return json({ error: 'यह order आपको assign नहीं है' }, 403);
  if (order.status !== 'out_for_delivery') return json({ error: 'Order अभी Out for Delivery नहीं है' }, 400);

  let b64 = String(body.photo_base64 ?? ''); const comma = b64.indexOf(','); if (b64.startsWith('data:') && comma > 0) b64 = b64.slice(comma + 1);
  if (b64.length < 1000 || b64.length > 6_000_000) return json({ error: 'Photo सही नहीं है या बहुत बड़ी है' }, 400);
  let bytes: Uint8Array;
  try { bytes = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0)); } catch { return json({ error: 'Photo decode नहीं हुई' }, 400); }
  if (bytes.length < 500 || bytes[0] !== 0xff || bytes[1] !== 0xd8) return json({ error: 'सिर्फ JPEG photo मान्य है' }, 400);

  const path = `${order.id}.jpg`;
  const up = await admin.storage.from('delivery-proofs').upload(path, bytes, { contentType: 'image/jpeg', upsert: true });
  if (up.error) return json({ error: 'Photo upload failed: ' + up.error.message }, 500);
  const now = new Date().toISOString();
  const { error } = await admin.from('orders').update({ status: 'delivered', delivered_at: now, delivery_proof_path: path, updated_at: now }).eq('id', order.id);
  if (error) return json({ error: error.message }, 500);
  return json({ success: true });
});
