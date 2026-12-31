// Deploy with: supabase functions deploy master-manage-staff
// SUPABASE_SERVICE_ROLE_KEY is read only from Supabase Edge Function secrets.
import { createClient } from 'https://esm.sh/@supabase/supabase-js@2';
const cors = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type', 'Access-Control-Allow-Methods': 'POST, OPTIONS' };
Deno.serve(async (req) => {
  const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
  if (req.method === 'OPTIONS') return new Response('ok', { headers: cors });
  if (req.method !== 'POST') return json({ error: 'POST required' }, 405);
  const auth = req.headers.get('Authorization');
  if (!auth) return json({ error: 'Authentication required' }, 401);
  const url = Deno.env.get('SUPABASE_URL');
  const anon = Deno.env.get('SUPABASE_ANON_KEY');
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY');
  if (!url || !anon || !serviceKey) return json({ error: 'Edge Function secrets are not configured' }, 500);
  const caller = createClient(url, anon, { global: { headers: { Authorization: auth } } });
  const { data: userData, error: userError } = await caller.auth.getUser();
  if (userError || !userData.user) return json({ error: 'Invalid session' }, 401);
  const admin = createClient(url, serviceKey);
  const { data: profile, error: profileError } = await admin.from('staff_profiles')
    .select('staff_role,is_active,is_blocked').eq('user_id', userData.user.id).maybeSingle();
  if (profileError || !profile || !['master', 'admin'].includes(profile.staff_role) || !profile.is_active || profile.is_blocked)
    return json({ error: 'Master/Admin permission required' }, 403);
  const callerRole = profile.staff_role as string;
  let body: { action?: string; email?: string; username?: string; password?: string; current_password?: string; display_name?: string; role?: string; user_id?: string; active?: boolean };
  try { body = await req.json(); } catch { return json({ error: 'Invalid JSON' }, 400); }
  if (!['create', 'reset_password', 'set_active'].includes(body.action ?? '')) return json({ error: 'Unsupported action' }, 400);
  // Create / Block / Unblock sirf Master kar sakta hai. Password change Master + Admin (neeche ke rules ke saath).
  if (body.action !== 'reset_password' && callerRole !== 'master') return json({ error: 'Master permission required' }, 403);

  if (body.action === 'create') {
    const role = body.role;
    const username = (body.username ?? '').trim().toLowerCase();
    if (!/^[a-z0-9._-]{3,30}$/.test(username) || !body.password || body.password.length < 8 || !body.display_name?.trim() || !['admin', 'delivery_boy'].includes(role ?? ''))
      return json({ error: 'Valid username, display name, admin/delivery_boy role and 8+ character password required' }, 400);
    const email = `${username}@staff.mummysredcafe.app`;
    const { data, error } = await admin.auth.admin.createUser({ email, password: body.password, email_confirm: true });
    if (error || !data.user) return json({ error: error?.message ?? 'User creation failed' }, 400);
    const { error: insertError } = await admin.from('staff_profiles').insert({
      user_id: data.user.id, staff_role: role, login_id: username, display_name: body.display_name.trim(), is_active: true, is_blocked: false
    });
    if (insertError) { await admin.auth.admin.deleteUser(data.user.id); return json({ error: insertError.message }, 400); }
    await admin.from('audit_log').insert({ actor: userData.user.id, action: 'staff create ' + role, target: data.user.id });
    return json({ user_id: data.user.id, role });
  }

  if (!body.user_id) return json({ error: 'user_id required' }, 400);
  const { data: target } = await admin.from('staff_profiles').select('staff_role').eq('user_id', body.user_id).maybeSingle();
  if (!target) return json({ error: 'Target account not found' }, 404);
  const audit = () => admin.from('audit_log').insert({ actor: userData.user.id, action: 'staff ' + body.action, target: body.user_id });
  const isSelf = body.user_id === userData.user.id;

  if (body.action === 'reset_password') {
    // Password permission matrix:
    //   master -> apna khud ka, admin, delivery_boy
    //   admin  -> apna khud ka, delivery_boy
    //   delivery_boy -> (is function se kuch nahi)
    const allowed = isSelf
      || (callerRole === 'master' && ['admin', 'delivery_boy'].includes(target.staff_role))
      || (callerRole === 'admin' && target.staff_role === 'delivery_boy');
    if (!allowed) return json({ error: 'आपको इस account का Password बदलने की अनुमति नहीं है' }, 403);
    if (!body.password || body.password.length < 8) return json({ error: 'New password must be at least 8 characters' }, 400);
    if (isSelf) {
      // Apna password badalne par purana password verify hona zaroori hai.
      if (!body.current_password) return json({ error: 'पुराना Password डालना जरूरी है' }, 400);
      const verifier = createClient(url, anon);
      const { error: verifyError } = await verifier.auth.signInWithPassword({ email: userData.user.email ?? '', password: body.current_password });
      if (verifyError) return json({ error: 'पुराना Password गलत है' }, 400);
    }
    const { error } = await admin.auth.admin.updateUserById(body.user_id, { password: body.password });
    if (error) return json({ error: error.message }, 400);
    await admin.from('staff_profiles').update({ updated_at: new Date().toISOString() }).eq('user_id', body.user_id);
    await audit();
    return json({ success: true });
  }

  // set_active: Master only, master account protected.
  if (target.staff_role === 'master') return json({ error: 'Target not found or protected master account' }, 404);
  const active = !!body.active;
  const { error } = await admin.from('staff_profiles').update({ is_active: active, is_blocked: !active, updated_at: new Date().toISOString() }).eq('user_id', body.user_id);
  if (error) return json({ error: error.message }, 400);
  await audit();
  return json({ success: true, active });
});
