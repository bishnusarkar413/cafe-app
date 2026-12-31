// Permanent (fixed) Master login. Deploy with:
//   supabase functions deploy master-login --no-verify-jwt
// Set the fixed credentials ONCE as secrets (never put them in the app/APK or in code):
//   supabase secrets set MASTER_LOGIN_ID="your_master_id" MASTER_PASSWORD="your_strong_password"
//
// Behaviour: when exactly these credentials are entered, the master account is (re)created / repaired
// (password, login id/e-mail, role, active, not blocked) and a fresh session is returned -> automatic login.
// So even if someone changes the master's username or password (or blocks/deletes it), this login always works again.
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';
const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type', 'Access-Control-Allow-Methods': 'POST, OPTIONS' };

function safeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder(); const x = enc.encode(a); const y = enc.encode(b);
  let diff = x.length ^ y.length;
  const n = Math.max(x.length, y.length);
  for (let i = 0; i < n; i++) diff |= (x[i] ?? 0) ^ (y[i] ?? 0);
  return diff === 0;
}

Deno.serve(async (req) => {
  const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
  if (req.method === 'OPTIONS') return new Response('ok', { headers: cors });
  if (req.method !== 'POST') return json({ error: 'POST required' }, 405);

  const url = Deno.env.get('SUPABASE_URL');
  const anon = Deno.env.get('SUPABASE_ANON_KEY');
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  const fixedId = (Deno.env.get('MASTER_LOGIN_ID') ?? '').trim().toLowerCase();
  const fixedPw = Deno.env.get('MASTER_PASSWORD') ?? '';
  if (!url || !anon || !serviceKey || !/^[a-z0-9._-]{3,30}$/.test(fixedId) || fixedPw.length < 8)
    return json({ error: 'Master login is not configured' }, 500);

  let body: { username?: string; password?: string };
  try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  const username = (body.username ?? '').trim().toLowerCase();
  const ip = (req.headers.get('x-forwarded-for') ?? '').split(',')[0].trim();
  if (username === fixedId) {
    const { data: allowed } = await createClient(url, serviceKey).rpc('hit_rate', { p_key: 'master-login:' + ip, p_max: 10, p_seconds: 900 });
    if (allowed === false) return json({ error: 'Bahut zyada koshish. 15 minute baad karein.' }, 429);
  }
  const idOk = safeEqual(username, fixedId);
  const pwOk = safeEqual(body.password ?? '', fixedPw);
  if (!(idOk && pwOk)) {
    await new Promise((r) => setTimeout(r, 800)); // slow down guessing
    return json({ error: 'Not the permanent master login' }, 401);
  }

  const admin = createClient(url, serviceKey);
  const email = `${fixedId}@staff.mummysredcafe.app`;

  // 1) Find the existing master (whatever its current username/password is).
  const { data: existing } = await admin.from('staff_profiles').select('user_id')
    .eq('staff_role', 'master').order('created_at', { ascending: true }).limit(1).maybeSingle();
  let userId: string | undefined = existing?.user_id;

  if (userId) {
    // 2a) Restore fixed e-mail(login id) + password, even if someone changed them.
    const { error } = await admin.auth.admin.updateUserById(userId, { email, password: fixedPw, email_confirm: true });
    if (error) return json({ error: error.message }, 500);
    const { error: pe } = await admin.from('staff_profiles')
      .update({ login_id: fixedId, is_active: true, is_blocked: false, updated_at: new Date().toISOString() }).eq('user_id', userId);
    if (pe) return json({ error: pe.message }, 500);
  } else {
    // 2b) No master profile (deleted / first run): create or re-attach the auth user.
    const created = await admin.auth.admin.createUser({ email, password: fixedPw, email_confirm: true });
    if (created.data.user) userId = created.data.user.id;
    else {
      const { data: list } = await admin.auth.admin.listUsers({ page: 1, perPage: 1000 });
      const found = list?.users?.find((u) => (u.email ?? '').toLowerCase() === email);
      if (!found) return json({ error: created.error?.message ?? 'Master create failed' }, 500);
      userId = found.id;
      const { error } = await admin.auth.admin.updateUserById(userId, { password: fixedPw, email_confirm: true });
      if (error) return json({ error: error.message }, 500);
    }
    const { error: ie } = await admin.from('staff_profiles').insert({
      user_id: userId, staff_role: 'master', login_id: fixedId, display_name: 'Master Owner', is_active: true, is_blocked: false
    });
    if (ie) return json({ error: ie.message }, 500);
  }

  // 3) Sign in -> automatic login session for the app.
  const { data: s, error: se } = await createClient(url, anon, { global: { headers: { 'User-Agent': req.headers.get('user-agent') ?? '' } } }).auth.signInWithPassword({ email, password: fixedPw });
  if (se || !s.session) return json({ error: se?.message ?? 'Sign-in failed' }, 500);
  return json({
    access_token: s.session.access_token, refresh_token: s.session.refresh_token,
    expires_in: s.session.expires_in, user: { id: userId }
  });
});
