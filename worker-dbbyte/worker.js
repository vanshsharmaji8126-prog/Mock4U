// Mock4U DBByte storage backend — Cloudflare Worker (free tier).
// DBByte S3-compatible config: endpoint https://s3.dbbyte.com, region "auto",
// forcePathStyle: true (path-style URLs: endpoint/bucket/key).
// Secrets ONLY via Worker environment variables — never hard-code keys here:
//   DBBYTE_ACCESS_KEY_ID, DBBYTE_SECRET_ACCESS_KEY (encrypted secrets)
//   ADMIN_EMAIL, FIREBASE_PROJECT_ID, DBBYTE_BUCKET (default mock4u-files),
//   ALLOWED_ORIGIN (default https://gen-lang-client-0250046483.web.app)
const ENDPOINT = 'https://s3.dbbyte.com';
const REGION = 'auto'; // DBByte region — do not change to us-east-1
const MAX_SIZE = 10 * 1024 * 1024;
const ALLOWED = { 'application/pdf': ['pdf'], 'image/png': ['png'], 'image/jpeg': ['jpg', 'jpeg'] };
const CATEGORIES = ['notes', 'magazines', 'materials', 'vocab'];
let jwksCache = null;
let fcmTokenCache = { token: null, exp: 0 };

const enc = new TextEncoder();
const hex = b => [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, '0')).join('');
async function sha256hex(s) { return hex(await crypto.subtle.digest('SHA-256', enc.encode(s))); }
async function hmac(key, s) {
  const k = await crypto.subtle.importKey('raw', typeof key === 'string' ? enc.encode(key) : key, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  return crypto.subtle.sign('HMAC', k, enc.encode(s));
}
const awsEnc = s => encodeURIComponent(s).replace(/[!'()*]/g, c => '%' + c.charCodeAt(0).toString(16).toUpperCase());

export async function presignUrl({ method, host, uri, accessKey, secretKey, region = REGION, service = 's3', date, expires = 900, extraHeaders = {} }) {
  const amzDate = date || new Date().toISOString().replace(/[:-]|\.\d{3}/g, '');
  const day = amzDate.slice(0, 8);
  const scope = `${day}/${region}/${service}/aws4_request`;
  const headers = { host, ...extraHeaders };
  const signedHeaders = Object.keys(headers).sort().join(';');
  const canonicalHeaders = Object.keys(headers).sort().map(h => `${h}:${headers[h]}\n`).join('');
  const params = {
    'X-Amz-Algorithm': 'AWS4-HMAC-SHA256', 'X-Amz-Credential': `${accessKey}/${scope}`,
    'X-Amz-Date': amzDate, 'X-Amz-Expires': String(expires), 'X-Amz-SignedHeaders': signedHeaders,
  };
  const qs = Object.keys(params).sort().map(k => `${awsEnc(k)}=${awsEnc(params[k])}`).join('&');
  const canonical = [method, uri, qs, canonicalHeaders, signedHeaders, 'UNSIGNED-PAYLOAD'].join('\n');
  const toSign = ['AWS4-HMAC-SHA256', amzDate, scope, await sha256hex(canonical)].join('\n');
  let k = await hmac('AWS4' + secretKey, day);
  k = await hmac(k, region); k = await hmac(k, service); k = await hmac(k, 'aws4_request');
  const signature = hex(await hmac(k, toSign));
  return `https://${host}${uri}?${qs}&X-Amz-Signature=${signature}`;
}

function objectUrl(env, key) { // path-style (forcePathStyle: true)
  const bucket = env.DBBYTE_BUCKET || 'mock4u-files';
  return { host: 's3.dbbyte.com', uri: `/${bucket}/${key.split('/').map(awsEnc).join('/')}` };
}
export function validateUpload({ category, fileName, contentType, size }) {
  if (!CATEGORIES.includes(category)) return 'Invalid category';
  const ext = String(fileName || '').split('.').pop().toLowerCase();
  if (!ALLOWED[contentType] || !ALLOWED[contentType].includes(ext)) return 'Only PDF, PNG, JPG and JPEG files are allowed';
  if (!size || size > MAX_SIZE) return 'File must be between 1 byte and 10 MB';
  return null;
}
export function safeKey(category, fileName) {
  const clean = String(fileName).replace(/[^A-Za-z0-9.\-_]/g, '_').replace(/\.{2,}/g, '.').slice(-80);
  return `${category}/${crypto.randomUUID().replaceAll('-', '').slice(0, 18)}-${clean}`;
}
const validKey = k => typeof k === 'string' && /^(notes|magazines|materials|vocab)\/[A-Za-z0-9.\-_]+$/.test(k) && !k.includes('..');

async function verifyFirebaseToken(token, projectId) {
  const [h, p, s] = token.split('.');
  if (!h || !p || !s) throw new Error('bad token');
  const header = JSON.parse(atob(h.replace(/-/g, '+').replace(/_/g, '/')));
  const payload = JSON.parse(atob(p.replace(/-/g, '+').replace(/_/g, '/')));
  if (payload.aud !== projectId || payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error('bad aud/iss');
  if (payload.exp * 1000 < Date.now()) throw new Error('expired');
  if (!jwksCache) jwksCache = await (await fetch('https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com')).json();
  const jwk = jwksCache.keys.find(k => k.kid === header.kid);
  if (!jwk) throw new Error('unknown kid');
  const key = await crypto.subtle.importKey('jwk', jwk, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['verify']);
  const sig = Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0));
  const ok = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', key, sig, enc.encode(`${h}.${p}`));
  if (!ok) throw new Error('bad signature');
  return payload;
}

function b64url(bytesOrStr) {
  const bytes = typeof bytesOrStr === 'string' ? enc.encode(bytesOrStr) : new Uint8Array(bytesOrStr);
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

async function getFcmAccessToken(serviceAccountJson) {
  if (fcmTokenCache.token && Date.now() < fcmTokenCache.exp - 60000) return fcmTokenCache.token;
  const sa = typeof serviceAccountJson === 'string' ? JSON.parse(serviceAccountJson) : serviceAccountJson;
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const claim = b64url(JSON.stringify({
    iss: sa.client_email,
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600,
  }));
  const unsigned = `${header}.${claim}`;
  const pem = sa.private_key.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s+/g, '');
  const der = Uint8Array.from(atob(pem), c => c.charCodeAt(0));
  const key = await crypto.subtle.importKey('pkcs8', der, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign']);
  const sig = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, enc.encode(unsigned));
  const jwt = `${unsigned}.${b64url(sig)}`;
  const resp = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: `grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion=${encodeURIComponent(jwt)}`,
  });
  const data = await resp.json();
  if (!resp.ok || !data.access_token) throw new Error(data.error_description || data.error || 'OAuth2 token failed');
  fcmTokenCache = { token: data.access_token, exp: Date.now() + (data.expires_in || 3600) * 1000 };
  return { token: data.access_token, projectId: sa.project_id };
}

export default {
  async fetch(request, env) {
    const origin = env.ALLOWED_ORIGIN || 'https://mock4u-prep-c0086.web.app';
    const cors = { 'Access-Control-Allow-Origin': origin, 'Access-Control-Allow-Headers': 'Authorization, Content-Type', 'Access-Control-Allow-Methods': 'POST, OPTIONS' };
    const json = (obj, status = 200) => new Response(JSON.stringify(obj), { status, headers: { ...cors, 'Content-Type': 'application/json' } });
    if (request.method === 'OPTIONS') return new Response(null, { headers: cors });
    if (request.method !== 'POST') return json({ error: 'POST only' }, 405);
    let user;
    try {
      const token = (request.headers.get('Authorization') || '').replace('Bearer ', '');
      if (!token) return json({ error: 'Login required' }, 401);
      user = await verifyFirebaseToken(token, env.FIREBASE_PROJECT_ID);
    } catch { return json({ error: 'Invalid or expired login token' }, 401); }
    // Same admin rule as the existing app + Firestore rules:
    const isAdmin = user.email_verified === true && (user.email || '').toLowerCase() === (env.ADMIN_EMAIL || '').toLowerCase() && !!env.ADMIN_EMAIL;
    const body = await request.json().catch(() => ({}));
    const path = new URL(request.url).pathname;
    try {
      if (path === '/send-push') {
        if (!isAdmin) return json({ error: 'Admin only' }, 403);
        if (!env.FCM_SERVICE_ACCOUNT_JSON) return json({ error: 'FCM_SERVICE_ACCOUNT_JSON secret not configured on Cloudflare Worker' }, 500);
        const title = String(body.title || '').trim().slice(0, 160);
        const message = String(body.message || '').trim().slice(0, 1000);
        const rawLink = String(body.link || '').trim().slice(0, 500);
        const link = /^https?:\/\/.+/.test(rawLink) ? rawLink : '';
        const tokens = Array.isArray(body.tokens) ? [...new Set(body.tokens.map(t => String(t || '').trim()).filter(Boolean))].slice(0, 500) : [];
        if (!title || !message) return json({ error: 'Title and message are required' }, 400);
        if (!tokens.length) return json({ sent: 0, failed: 0, deadTokens: [] });
        const sa = JSON.parse(env.FCM_SERVICE_ACCOUNT_JSON);
        const auth = await getFcmAccessToken(sa);
        const accessToken = typeof auth === 'string' ? auth : auth.token;
        const projectId = sa.project_id || env.FIREBASE_PROJECT_ID;
        const fcmUrl = `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`;
        let sent = 0, failed = 0;
        const deadTokens = [];
        for (const tok of tokens) {
          const r = await fetch(fcmUrl, {
            method: 'POST',
            headers: { Authorization: `Bearer ${accessToken}`, 'Content-Type': 'application/json' },
            body: JSON.stringify({
              message: {
                token: tok,
                notification: { title, body: message },
                data: { title, body: message, ...(link ? { link } : {}) },
                android: { priority: 'high', notification: { channel_id: 'mock4u_updates' } },
                webpush: {
                  headers: { Urgency: 'high' },
                  notification: { title, body: message, icon: '/icon-192.png', badge: '/icon-192.png' },
                  ...(link ? { fcm_options: { link } } : {}),
                },
              },
            }),
          });
          if (r.ok) {
            sent++;
          } else {
            failed++;
            const errBody = await r.json().catch(() => ({}));
            const codes = JSON.stringify(errBody);
            if (r.status === 404 || codes.includes('UNREGISTERED') || codes.includes('INVALID_ARGUMENT')) {
              deadTokens.push(tok);
            }
          }
        }
        return json({ sent, failed, deadTokens });
      }
      if (!env.DBBYTE_ACCESS_KEY_ID || !env.DBBYTE_SECRET_ACCESS_KEY) return json({ error: 'DBByte secrets not configured on server' }, 500);
      if (path === '/presign-upload') {
        if (!isAdmin) return json({ error: 'Admin only' }, 403);
        const err = validateUpload(body);
        if (err) return json({ error: err }, 400);
        const key = safeKey(body.category, body.fileName);
        const { host, uri } = objectUrl(env, key);
        const url = await presignUrl({ method: 'PUT', host, uri, accessKey: env.DBBYTE_ACCESS_KEY_ID, secretKey: env.DBBYTE_SECRET_ACCESS_KEY, expires: 900, extraHeaders: { 'content-type': body.contentType } });
        return json({ url, objectKey: key, expiresIn: 900 });
      }
      if (path === '/presign-download') {
        if (!validKey(body.objectKey)) return json({ error: 'Invalid file key' }, 400);
        const { host, uri } = objectUrl(env, body.objectKey);
        const url = await presignUrl({ method: 'GET', host, uri, accessKey: env.DBBYTE_ACCESS_KEY_ID, secretKey: env.DBBYTE_SECRET_ACCESS_KEY, expires: 600 });
        return json({ url, expiresIn: 600 });
      }
      if (path === '/delete') {
        if (!isAdmin) return json({ error: 'Admin only' }, 403);
        if (!validKey(body.objectKey)) return json({ error: 'Invalid file key' }, 400);
        const { host, uri } = objectUrl(env, body.objectKey);
        const url = await presignUrl({ method: 'DELETE', host, uri, accessKey: env.DBBYTE_ACCESS_KEY_ID, secretKey: env.DBBYTE_SECRET_ACCESS_KEY, expires: 300 });
        const r = await fetch(url, { method: 'DELETE' });
        if (!r.ok && r.status !== 404) return json({ error: 'DBByte delete failed (' + r.status + ')' }, 502);
        return json({ ok: true });
      }
      return json({ error: 'Not found' }, 404);
    } catch (e) { return json({ error: 'Server error: ' + e.message }, 500); }
  },
};
