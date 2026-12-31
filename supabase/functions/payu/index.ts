import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';
const json = (b: unknown, s = 200) => new Response(JSON.stringify(b), { status: s, headers: { 'Content-Type': 'application/json' } });
const text = (b: string, s = 200) => new Response(b, { status: s, headers: { 'Content-Type': 'text/plain; charset=utf-8' } });
const hex = (b: ArrayBuffer | Uint8Array) => Array.from(new Uint8Array(b)).map((x) => x.toString(16).padStart(2, '0')).join('');
const sha = async (alg: string, v: string) => hex(await crypto.subtle.digest(alg, new TextEncoder().encode(v)));

Deno.serve(async (req) => {
  if (req.method !== 'POST') return text('POST required', 405);
  const key = Deno.env.get('PAYU_KEY'), salt = Deno.env.get('PAYU_SALT');
  const url = Deno.env.get('SUPABASE_URL')!, service = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!;
  if (!key || !salt) return json({ error: 'PayU secrets set nahi hain' }, 500);
  const test = Deno.env.get('PAYU_ENV') === 'test';
  const db = createClient(url, service);

  if ((req.headers.get('content-type') ?? '').includes('application/json')) {
    const body = await req.json().catch(() => ({}));
    if (body.action === 'start') {
      const token = String(body.tracking_token ?? '');
      if (!/^[a-f0-9]{64}$/.test(token)) return json({ error: 'Invalid tracking code' }, 400);
      const { data: o } = await db.from('orders').select('id,total_amount,status,payment_status,customer_name,customer_phone')
        .eq('tracking_token_hash', await sha('SHA-256', token)).maybeSingle();
      if (!o) return json({ error: 'Order nahi mila' }, 404);
      if (o.status !== 'placed' || !['pending', 'submitted', 'rejected'].includes(o.payment_status)) return json({ error: 'Is order par payment nahi ho sakta' }, 409);
      const txnid = 'c' + hex(crypto.getRandomValues(new Uint8Array(12)));
      const amount = Number(o.total_amount).toFixed(2);
      const firstname = String(o.customer_name ?? '').replace(/[^a-zA-Z ]/g, '').trim().slice(0, 40) || 'Customer';
      const email = 'customer@example.com', productinfo = 'Cafe order';
      const hash = await sha('SHA-512', [key, txnid, amount, productinfo, firstname, email, o.id, '', '', '', '', '', '', '', '', '', salt].join('|'));
      const back = `${url}/functions/v1/payu`;
      return json({
        url: test ? 'https://test.payu.in/_payment' : 'https://secure.payu.in/_payment',
        fields: { key, txnid, amount, productinfo, firstname, email, phone: String(o.customer_phone ?? '').replace(/\D/g, '').slice(-10), udf1: o.id, surl: back, furl: back, hash },
      });
    }
    return json({ error: 'Unsupported action' }, 400);
  }

  // PayU ka redirect / webhook. Is data par bharosa nahi: PayU se dobara poochte hain.
  const form = new URLSearchParams(await req.text());
  const txnid = String(form.get('txnid') ?? '');
  if (!/^c[a-f0-9]{24}$/.test(txnid)) return text('Invalid request', 400);
  const check = await fetch(test ? 'https://test.payu.in/merchant/postservice?form=2' : 'https://info.payu.in/merchant/postservice.php?form=2', {
    method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ key, command: 'verify_payment', var1: txnid, hash: await sha('SHA-512', `${key}|verify_payment|${txnid}|${salt}`) }),
  }).then((r) => r.json()).catch(() => null);
  const t = check?.transaction_details?.[txnid];
  if (!t) return text('Payment check nahi ho paya. App me REFRESH dabayein.', 502);
  if (t.status !== 'success') return text('Payment poora nahi hua.');
  const { data: o } = await db.from('orders').select('id,total_amount,status,payment_status').eq('id', t.udf1).maybeSingle();
  if (!o || Math.abs(Number(t.amt) - Number(o.total_amount)) > 0.01) return text('Amount match nahi hua. Cafe se sampark karein.', 409);
  if (o.payment_status !== 'paid') {
    const change: Record<string, string> = { payment_status: 'paid', payment_utr: `PAYU-${t.mihpayid}` };
    if (o.status === 'placed') change.status = 'accepted';
    const { error } = await db.from('orders').update(change).eq('id', o.id);
    if (error) return text('Order update nahi hua. Cafe se sampark karein.', 500);
  }
  return text('Payment safal. Order confirm ho gaya.');
});
