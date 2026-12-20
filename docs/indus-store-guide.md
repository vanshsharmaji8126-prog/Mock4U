# Mock4U — Indus Appstore Publishing Guide

## 1. Create Your Permanent Release Keystore (Once in Cloud Shell)
Keep this keystore and its passwords **strictly private** — never commit them to GitHub and never share them in chat.

```bash
keytool -genkeypair -keystore my-upload-key.jks -storetype JKS -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Print the public **SHA-1** fingerprint to add in Firebase Console:

```bash
keytool -list -v -keystore my-upload-key.jks -alias upload | grep SHA1
```

Convert to Base64 for GitHub Secrets:

```bash
base64 -w 0 my-upload-key.jks > release_base64.txt
```

## 2. Add 3 GitHub Secrets
In `vanshsharmaji8126-prog/Mock4U` → **Settings → Secrets and variables → Actions**:
- `RELEASE_KEYSTORE_BASE64` → contents of `release_base64.txt`
- `RELEASE_STORE_PASSWORD` → keystore password you chose
- `RELEASE_KEY_PASSWORD` → key password you chose

## 3. Add Release SHA-1 to Firebase Console
1. Open **Firebase Console → `gen-lang-client-0250046483` → Project settings → `com.aistudio.mock4u.prepzx` → Add fingerprint**.
2. Paste the **SHA-1** from Step 1 (keep existing AI Studio & debug fingerprints!).
3. Save and download the updated `google-services.json` into `app/google-services.json`.

## 4. Build Signed Release APK & AAB
GitHub → **Actions → Build Signed Release for Indus Appstore → Run workflow**.
Download `Mock4U-release-v1.0.<N>.apk` (or `.aab`) from **Releases** or the `mock4u-indus-release` artifact.

## 5. Enable Privacy Policy URL (GitHub Pages)
GitHub repo → **Settings → Pages** → Source: **Deploy from a branch** → Branch: `main`, Folder: `/docs` → **Save**.
Your live Privacy Policy URL becomes:
`https://vanshsharmaji8126-prog.github.io/Mock4U/privacy-policy.html`

## 6. Copy-Paste Listing Details for Indus Appstore Developer Console
- **App Name:** `Mock4U`
- **Package Name:** `com.aistudio.mock4u.prepzx`
- **Category:** Education
- **Short Description (under 80 chars):**
  `Bilingual mock tests, analytics, study notes & alerts for SSC, Railways & Bank.`
- **Full Description:**
  `Mock4U — Practice. Analyze. Succeed. Complete exam preparation app for SSC, Railways, Banking, Defence, and State exams. Attempt TCS iON, NTA, and Eduquity style bilingual mock tests (English/Hindi), view instant cut-off comparisons, accuracy and topic-wise analytics, read curated study notes & PDFs, build daily vocabulary with quizzes, and get timely exam notices and magazines.`
- **Support Email:** `vanshsharmaji8126@gmail.com`
- **Privacy Policy URL:** `https://vanshsharmaji8126-prog.github.io/Mock4U/privacy-policy.html`
- **App Icon:** Export `app/src/main/res/drawable/mock4u_icon_clean.png` as a `512×512` PNG.
- **Content Rating:** Everyone / 13+ (Educational, No Ads)
