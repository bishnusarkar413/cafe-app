// Secret RECOVERY login for the Master. Deploy with:
//   supabase functions deploy master-recovery --no-verify-jwt
// Set the secret recovery credentials ONCE (never put them in the app/APK or in code):
//   supabase secrets set RECOVERY_LOGIN_ID="your_secret_id" RECOVERY_PASSWORD="your_strong_secret_password"
//
// Flow: Master forgot username/password -> taps "FORGOT?" in the app -> enters the secret recovery
// id+password and chooses a NEW master username + password -> the master account is updated and
// the app logs in automatically with the new credentials.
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
  const recId = (Deno.env.get('RECOVERY_LOGIN_ID') ?? '').trim().toLowerCase();
  const recPw = Deno.env.get('RECOVERY_PASSWORD') ?? '';
  if (!url || !anon || !serviceKey || recId.length < 3 || recPw.length < 8)
    return json({ error: 'Recovery login is not configured' }, 500);

  let body: { recovery_username?: string; recovery_password?: string; new_username?: string; new_password?: string };
  try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }

  const ip = (req.headers.get('x-forwarded-for') ?? '').split(',')[0].trim();
  if (true) {
    const { data: allowed } = await createClient(url, serviceKey).rpc('hit_rate', { p_key: 'master-recovery:' + ip, p_max: 10, p_seconds: 900 });
    if (allowed === false) return json({ error: 'Bahut zyada koshish. 15 minute baad karein.' }, 429);
  }
  const okId = safeEqual((body.recovery_username ?? '').trim().toLowerCase(), recId);
  const okPw = safeEqual(body.recovery_password ?? '', recPw);
  if (!(okId && okPw)) {
    await new Promise((r) => setTimeout(r, 1500)); // slow down guessing
    return json({ error: 'Recovery Username/Password galat hai' }, 401);
  }

  const newId = (body.new_username ?? '').trim().toLowerCase();
  const newPw = body.new_password ?? '';
  if (!/^[a-z0-9._-]{3,30}$/.test(newId)) return json({ error: 'Naya Username 3-30 akshar (a-z, 0-9, . _ -) ka hona chahiye' }, 400);
  if (newPw.length < 8) return json({ error: 'Naya Password kam se kam 8 akshar ka hona chahiye' }, 400);

  const admin = createClient(url, serviceKey);
  const email = `${newId}@staff.mummysredcafe.app`;

  const { data: existing } = await admin.from('staff_profiles').select('user_id')
    .eq('staff_role', 'master').order('created_at', { ascending: true }).limit(1).maybeSingle();
  let userId: string | undefined = existing?.user_id;

  // New username must not already belong to another staff member.
  const { data: clash } = await admin.from('staff_profiles').select('user_id').eq('login_id', newId).limit(1).maybeSingle();
  if (clash && clash.user_id !== userId) return json({ error: 'Yeh Username pehle se kisi aur Staff ka hai' }, 409);

  if (userId) {
    const { error } = await admin.auth.admin.updateUserById(userId, { email, password: newPw, email_confirm: true });
    if (error) return json({ error: error.message }, 500);
    const { error: pe } = await admin.from('staff_profiles')
      .update({ login_id: newId, is_active: true, is_blocked: false, updated_at: new Date().toISOString() }).eq('user_id', userId);
    if (pe) return json({ error: pe.message }, 500);
  } else {
    const created = await admin.auth.admin.createUser({ email, password: newPw, email_confirm: true });
    if (!created.data.user) return json({ error: created.error?.message ?? 'Master create failed' }, 500);
    userId = created.data.user.id;
    const { error: ie } = await admin.from('staff_profiles').insert({
      user_id: userId, staff_role: 'master', login_id: newId, display_name: 'Master Owner', is_active: true, is_blocked: false
    });
    if (ie) return json({ error: ie.message }, 500);
  }

  const { data: s, error: se } = await createClient(url, anon, { global: { headers: { 'User-Agent': req.headers.get('user-agent') ?? '' } } }).auth.signInWithPassword({ email, password: newPw });
  if (se || !s.session) return json({ error: se?.message ?? 'Sign-in failed' }, 500);
  return json({
    access_token: s.session.access_token, refresh_token: s.session.refresh_token,
    expires_in: s.session.expires_in, user: { id: userId }
  });
});
