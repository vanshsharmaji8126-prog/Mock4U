# Mock4U DBByte Storage — Setup (iPad-friendly, ₹0)

DBByte settings used: endpoint `https://s3.dbbyte.com`, region **`auto`**,
forcePathStyle `true`, private bucket `mock4u-files`.
Keys live ONLY in the Cloudflare Worker secrets — never in website code,
never send them in chat.

## 1. DBByte bucket
- Bucket name: `mock4u-files` (if yours is different, use that name in step 3).
- Keep the bucket **private**. Do not make it public.
- Bucket CORS (DBByte dashboard → bucket → CORS), paste exactly:

```json
[
  {
    "AllowedOrigins": ["https://gen-lang-client-0250046483.web.app"],
    "AllowedMethods": ["PUT", "GET", "HEAD"],
    "AllowedHeaders": ["Content-Type"],
    "ExposeHeaders": ["ETag"],
    "MaxAgeSeconds": 3600
  }
]
```

## 2. Cloudflare Worker (free)
1. cloudflare.com → sign up free → Workers & Pages → Create → Worker.
2. Name it `mock4u-dbbyte`, Deploy the starter, then **Edit code**.
3. Delete the starter code, paste the full contents of
   `worker-dbbyte/worker.js` from this ZIP, Deploy.
4. Copy the Worker URL (like `https://mock4u-dbbyte.<you>.workers.dev`).

## 3. Worker variables & secrets
Worker → Settings → Variables and Secrets → add:
- Secret `DBBYTE_ACCESS_KEY_ID` = your DBByte access key
- Secret `DBBYTE_SECRET_ACCESS_KEY` = your DBByte secret key
- Variable `ADMIN_EMAIL` = the same admin email the app already uses
- Variable `FIREBASE_PROJECT_ID` = your Firebase project id
- Variable `DBBYTE_BUCKET` = `mock4u-files` (only if bucket name differs)
- Variable `ALLOWED_ORIGIN` = `https://gen-lang-client-0250046483.web.app`
  (only needed if your site domain changes)

Then Deploy again so the variables apply.

## 4. Connect the website
1. Open `web/dbbyte-config.js`, paste the Worker URL:
   `export const DBBYTE_WORKER_URL = 'https://mock4u-dbbyte.<you>.workers.dev';`
2. Redeploy hosting from Cloud Shell (same as before):

```bash
cd ~ && rm -rf mock4u_new && mkdir mock4u_new && unzip -o ~/Mock4U-DBByte.zip -d mock4u_new && cd mock4u_new && firebase deploy --config firebase.web.json --only hosting --project gen-lang-client-0250046483
```

## 5. Test
- Login as admin → Admin → Add study note with a small PDF → progress % →
  "Study note published". Open it as a student → file opens.
- Same for Current Affairs magazine PDF.
- Delete the note/magazine → file is removed from DBByte too.
- Old notes with external file links keep working unchanged.

## Notes
- Firebase Auth, Firestore, rules, design: untouched. No Firebase Storage
  (Blaze) needed anymore for uploads.
- Upload limit stays 10 MB, PDF/PNG/JPG only (same as before).
- Download links are short-lived (10 minutes) and need login.
- If upload fails with a CORS error, recheck step 1 CORS JSON.
