# Luma Android App

Social photo & short-form reel sharing app built with **Jetpack Compose**, **Material 3**, **Media3 ExoPlayer**, **Firebase (Auth, Firestore, Storage, App Check)**, and **Firebase AI Logic (Gemini)**.

## Running on a Real Android Phone

### 1. Offline Preview Mode (No Firebase Config Required)
If you build and install the debug APK without `app/google-services.json`, the app will launch cleanly without crashing and offer a **Preview Offline Demo** mode on the sign-in screen so you can test the Feed, Stories, Camera/Gallery picker, Filters, Video Reels playback, Explore, Comments, and Profile locally on your phone.

### 2. Full Cloud Mode (Google Sign-In + Live Firestore + Storage + Gemini AI)
1. **Create / open your Firebase project** in the [Firebase Console](https://console.firebase.google.com/) and register an Android app with package name:
   - `com.aistudio.luma.kxqmvt`
2. **Generate `debug.keystore`** (if not already present at the repo root) and get its SHA-1 fingerprint:
   ```bash
   keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
   Copy the **SHA-1** fingerprint and add it to your Android app in Firebase Console -> **Project Settings** (required for Google Sign-In on a real device).
3. **Download `google-services.json`** from Firebase Console and place it at:
   - `app/google-services.json`
4. **Update Firebase IDs** if using your own Firebase project:
   - Update `firestore_database_id` and `recaptcha_site_key` in `app/src/main/res/values/firebase_applet_config.xml` (or set `firestore_database_id` to `(default)` if using the default Firestore database), and matching `database` in `firebase.json`.
   - Enable **Authentication -> Google Sign-In**, **Cloud Firestore**, **Firebase AI Logic**, and (for video Reels & cloud image hosting) **Firebase Storage**.
5. **Deploy Firestore & Storage rules + indexes**:
   ```bash
   firebase deploy --only firestore
   ```
   And copy/deploy `storage.rules` to Firebase Storage if using video Reels.
6. **Build & install on your phone via USB Debugging (`adb`)**:
   ```bash
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

## Running Tests
```bash
./gradlew testDebugUnitTest
```
