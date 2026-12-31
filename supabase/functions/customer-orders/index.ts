import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';
const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type', 'Access-Control-Allow-Methods': 'POST, OPTIONS' };
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
const hex = (bytes: Uint8Array) => Array.from(bytes).map(x => x.toString(16).padStart(2, '0')).join('');
async function sha256(value: string) { return hex(new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value)))); }
let settingsCache: { at: number; p: Promise<Record<string, unknown>> } | null = null;
Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: cors });
  if (req.method !== 'POST') return json({ error: 'POST required' }, 405);
  const url = Deno.env.get('SUPABASE_URL'); const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  if (!url || !serviceKey) return json({ error: 'Server secrets are not configured' }, 500);
  let body: any; try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  const admin = createClient(url, serviceKey);
  const ip = (req.headers.get('x-forwarded-for') ?? '').split(',')[0].trim();
  const limit = async (k: string, max: number, sec: number) => (await admin.rpc('hit_rate', { p_key: k, p_max: max, p_seconds: sec })).data !== false;
  const busy = () => json({ error: 'Bahut zyada request. Thodi der baad koshish karein.' }, 429);
  if (body.action === 'create' && !(await limit('order:' + ip, 5, 600) && await limit('order:all', 200, 600))) return busy();
  if (body.action !== 'create' && !(await limit('other:' + ip, 120, 60))) return busy();
  if (body.action === 'create') {
    const name = String(body.customer_name ?? '').trim(); const phone = String(body.customer_phone ?? '').trim(); const address = String(body.delivery_address ?? '').trim();
    const lat = Number(body.customer_latitude); const lon = Number(body.customer_longitude);
    if (name.length < 2 || name.length > 100 || !/^\+?[0-9 ()-]{10,18}$/.test(phone) || address.length < 8 || address.length > 500)
      return json({ error: 'Valid customer name, phone and delivery address are required' }, 400);
    if (!Number.isFinite(lat) || lat < -90 || lat > 90 || !Number.isFinite(lon) || lon < -180 || lon > 180)
      return json({ error: 'Current customer location is required to place this order' }, 400);
    if (!Array.isArray(body.items) || body.items.length < 1 || body.items.length > 20) return json({ error: 'Order must contain 1 to 20 items' }, 400);
    // Har customer (phone) ke liye: 1 ghante me 3 order.
    if (!(await limit('phone:' + await sha256(phone.replace(/\D/g, '').slice(-10)), 3, 3600))) return busy();
    let total = 0; const items = [];
    for (const raw of body.items) {
      const itemName = String(raw?.name ?? '').trim();
      // Qeemat hamesha server ke menu se, phone se nahi.
      const { data: m } = await admin.from('menu_items').select('price,discount_percent,available').eq('name', itemName).maybeSingle();
      if (!m || !m.available) return json({ error: 'Item abhi menu me nahi hai: ' + itemName.slice(0, 60) }, 400);
      const price = m.discount_percent > 0 ? Math.floor((m.price * (100 - m.discount_percent) + 50) / 100) : m.price; const qty = Number(raw?.quantity);
      if (!itemName || itemName.length > 120 || !Number.isInteger(price) || price < 0 || price > 100000 || !Number.isInteger(qty) || qty < 1 || qty > 20)
        return json({ error: 'Invalid order item' }, 400);
      total += price * qty; items.push({ name: itemName, category: String(raw.category ?? '').slice(0, 30), unit_price: price, quantity: qty });
    }
    if (!Number.isFinite(total) || total <= 0 || total > 500000) return json({ error: 'Invalid order total' }, 400);
    // Delivery charge is read from cafe_settings (set by Master) and added as its own line item.
    const { data: feeRow } = await admin.from('cafe_settings').select('setting_value').eq('setting_key', 'delivery_fee').maybeSingle();
    const fee = Math.min(1000, Math.max(0, Math.round(Number(feeRow?.setting_value ?? 0)) || 0));
    if (fee > 0) { items.push({ name: 'Delivery charge', category: 'DELIVERY', unit_price: fee, quantity: 1 }); total += fee; }
    const rawToken = hex(crypto.getRandomValues(new Uint8Array(32))); const tokenHash = await sha256(rawToken);
    const { data, error } = await admin.from('orders').insert({
      customer_name: name, customer_phone: phone, delivery_address: address,
      customer_latitude: lat, customer_longitude: lon, items, total_amount: total,
      status: 'placed', tracking_token_hash: tokenHash
    }).select('id').single();
    if (error) return json({ error: 'Could not create order: ' + error.message }, 400);
    return json({ order_id: data.id, tracking_token: rawToken, status: 'placed' }, 201);
  }
  if (body.action === 'track') {
    const token = String(body.tracking_token ?? '');
    if (!/^[a-f0-9]{64}$/.test(token)) return json({ error: 'Invalid tracking code' }, 400);
    const hash = await sha256(token);
    const { data: order, error } = await admin.from('orders').select('id,status,assigned_delivery_user_id,customer_latitude,customer_longitude').eq('tracking_token_hash', hash).maybeSingle();
    if (error || !order) return json({ error: 'Order not found for this tracking code' }, 404);
    let location = null;
    if (['picked_up', 'out_for_delivery'].includes(order.status) && order.assigned_delivery_user_id) {
      const { data } = await admin.from('delivery_locations').select('latitude,longitude,accuracy_m,recorded_at')
        .eq('order_id', order.id).eq('delivery_user_id', order.assigned_delivery_user_id).order('recorded_at', { ascending: false }).limit(1).maybeSingle();
      location = data;
    }
    return json({ order_id: order.id, status: order.status, customer_latitude: order.customer_latitude, customer_longitude: order.customer_longitude, location });
  }
  if (body.action === 'delete_my_data') {
    const token = String(body.tracking_token ?? '');
    if (!/^[a-f0-9]{64}$/.test(token)) return json({ error: 'Invalid tracking code' }, 400);
    const hash = await sha256(token);
    const { data: order } = await admin.from('orders').select('id,status').eq('tracking_token_hash', hash).maybeSingle();
    if (!order) return json({ error: 'Order not found for this tracking code' }, 404);
    if (order.status !== 'delivered' && order.status !== 'cancelled')
      return json({ error: 'Order abhi chalu hai. Delivery ya cancel hone ke baad data hata sakte hain, ya cafe se sampark karein.' }, 409);
    const { error } = await admin.rpc('scrub_order_personal_data', { p_order_id: order.id });
    if (error) return json({ error: 'Could not delete data: ' + error.message }, 500);
    return json({ deleted: true });
  }
  if (body.action === 'public_settings') {
    // Ek saath aayi requests ek hi query ka intezaar karti hain (stampede nahi).
    if (!settingsCache || Date.now() - settingsCache.at > 30_000) {
      settingsCache = { at: Date.now(), p: (async () => {
        const { data, error } = await admin.from('cafe_settings').select('setting_key,setting_value').in('setting_key', ['accepting_orders', 'contact_phone', 'announcement', 'offer_enabled', 'offer_title', 'offer_text', 'cafe_address', 'cafe_location', 'delivery_fee']);
        if (error) throw error;
        return Object.fromEntries((data ?? []).map((r: any) => [r.setting_key, r.setting_value]));
      })() };
    }
    try { return json({ settings: await settingsCache.p }); }
    catch { settingsCache = null; return json({ error: 'Settings abhi nahi mili' }, 500); }
  }
  return json({ error: 'Unsupported action' }, 400);
});
