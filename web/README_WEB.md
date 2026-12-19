# Mock4U Web build

This is a browser implementation added alongside the original Android/Kotlin project. The original Android source files have not been changed or removed.

## Firebase setup
1. In Firebase Console for `gen-lang-client-0250046483`, enable **Authentication → Sign-in method → Google**.
2. In Authentication → Settings → Authorized domains, add the Firebase Hosting domain you will use (for example `gen-lang-client-0250046483.web.app`) and any custom domain.
3. Create/enable the **Cloud Firestore default database** in this project. The web app uses the default `(default)` database.
4. Deploy suitable Firestore rules before allowing real users. The existing Android project has its own named Firestore database and rules; do not assume those rules automatically apply to this new Firebase project/database.
5. Deploy hosting from the project root using `firebase deploy --config firebase.web.json --only hosting`.

## Web features in this conversion
- Google sign-in and account profile/onboarding
- Student overview, published mock tests, timed question player and result records
- Study notes and notifications
- Verified admin view for the configured admin email, with mock/notes/notification creation and mock deletion

The web client uses the Firebase config supplied by the project owner. Firebase web API keys are public identifiers; protect data with Firebase Authentication and Firestore Security Rules, never with client-side hiding alone.
