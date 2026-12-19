# 📚 Mock4U Final — Pehle Ye Padho

Bhai, is ZIP me tera pura project hai — Android app, web app, founder system, admin, seed data, sab kuch. Web app me ab **full Google login system + white/light theme + real exam logos + emojis** sab hai.

## ZIP me kya-kya hai

- `Mock4U-Final.html` — ek hi file wali web app (CSS, JS, photo, logos sab andar). iPad par kholo, internet chahiye kyunki data Firebase se aata hai.
- `web/` — web app ka pura source (deploy karne ke liye yahi folder use hoga).
- `app/` — tera Android project, jaisa tha waisa hi (koi change nahi).
- `firestore.rules` — Firestore ke complete rules.
- `storage.rules` — Storage ke rules.
- `firestore.indexes.json` — zaroori indexes ki list.
- `firebase.json` — Firebase deploy settings.
- `web/assets/logos/` — exam logos + `SOURCES.txt` (har logo kahan se aaya).

## 🔥 Firebase Console me 3 kaam karne hain (iPad se ho jayenge)

### 1. Sign-in methods ON karo
Firebase Console → **Authentication → Sign-in method**:
- **Google** → Enable → Save  *(bas yahi chahiye)*
- **Anonymous** → **band hi rakho** (Guest mode hata diya hai, rules anonymous ko access dete hi nahi)

### 2. Firestore rules paste karo
Firebase Console → **Firestore Database → Rules** tab:
- Wahan jo purana text hai, sab delete karo
- Is ZIP ki `firestore.rules` file ka pura text paste karo
- **Publish** dabao

### 3. Storage rules paste karo
Firebase Console → **Storage → Rules** tab:
- Purana text delete karke `storage.rules` ka pura text paste karo
- **Publish** dabao

### 4. Indexes (agar error aaye to)
App chalane par agar console me "index required" wala error/link aaye, to us link par click karke index bana do (1 click me ban jata hai). Ya `firestore.indexes.json` me diye indexes Firestore → **Indexes** tab me manually add kar do.

## 👤 Login kaise kaam karta hai?

- Sirf **Google login** hai — Guest mode hata diya gaya hai.
- Login ke baad founder intro → pehli baar profile setup → dashboard.
- Profile, attempts aur scores cloud me save hote hain.
- Admin console sirf verified admin email ko dikhta hai.

## 🌐 Web app chalana / deploy karna

- **Sabse asaan:** `Mock4U-Final.html` file kholo. Bas internet on rakho.
- **Online dalna hai to:** Firebase Console → **Hosting** se `web/` folder deploy kar sakte ho, ya kisi bhi static hosting par `web/` folder upload kar do.

## 🏛️ Logos ke baare me

Exam logos (SSC, Railways, IBPS, SBI, Indian Army, UP Police) `web/assets/logos/` me hain. Har logo ka source `SOURCES.txt` me likha hai. Ye logos unki apni organisations ke trademarks hain — app me sirf exam pehchanne ke liye (nominative use) lage hain, ye mat dikhana ki Mock4U unse affiliated hai.

## ⚠️ Dhyaan do

- Rules publish kiye bina app khulega zaroor, par data (mocks/notes) load nahi hoga.
- Admin console sirf usi email se khulega jo code me admin set hai, aur wo email verified hona chahiye.
