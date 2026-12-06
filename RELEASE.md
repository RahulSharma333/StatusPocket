# Releasing Status Pocket to Google Play

## 1. Create the upload key (once)

Run in the project folder (Android Studio terminal):

```
mkdir -p keys
keytool -genkeypair -v -keystore keys/statuspocket-upload.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Then copy `keystore.properties.example` to `keystore.properties` and fill in the passwords.
Back up `keys/statuspocket-upload.jks` and the passwords in two safe places (for example a password
manager and an offline drive). Both files are ignored by git.

Alternatively use Android Studio: Build → Generate Signed App Bundle → Create new.

## 2. Build the release bundle

```
./gradlew clean testDebugUnitTest bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`.
Install the release build on a real phone and test it before uploading (R8 shrinking is on).

## 3. Before every upload

- Crash reports: if the Crashlytics Gradle plugin had to be removed (AGP 9 issue), upload
  `app/build/outputs/mapping/release/mapping.txt` to Firebase Console → Crashlytics after each release.

- Raise `versionCode` by 1 in `app/build.gradle.kts` (and `versionName` when users should see a new version).
- Tag the release: `git tag v1.0.0 && git push bitbucket --tags`

## 4. Play Console (first release)

1. Create the app: name "Status Pocket", default language English (United States) or English (India), App, Free.
2. Turn on **Play App Signing** and upload the AAB to **Testing → Closed testing**.
   Personal developer accounts must run a closed test with at least 12 testers for 14 days before production.
3. **App content**
   - Privacy policy: https://rahulsharma333.github.io/privacy/ (source in `website/`).
   - Website: https://rahulsharma333.github.io/  ·  Email: rlssharma3110@gmail.com
   - Ads: **Yes, my app contains ads.**
   - Advertising ID: **Yes**, used for Advertising or marketing and Analytics.
   - App access: All functionality is available without special access.
   - Content rating: complete the questionnaire (utility app, no user-generated content shared through the app).
   - Target audience: 13+ (do not select children).
   - Data safety (Firebase Analytics, Crashlytics and AdMob):
     - Data collected and shared: Yes. Encrypted in transit: Yes.
     - Location → Approximate location: collected and shared; Advertising or marketing (AdMob, from IP address).
     - App activity → App interactions: collected and shared; Analytics, Advertising or marketing.
     - App info and performance → Crash logs and Diagnostics: collected; App functionality, Analytics.
     - Device or other IDs: collected and shared; Analytics, Advertising or marketing, Fraud prevention.
     - Collection is required (not optional); data is processed ephemerally: No.
     - Users can request deletion: Yes, by email (see the privacy policy).
     - Photos/videos: NOT collected (they never leave the phone).
4. **AdMob**: after the app is published, link it in AdMob (App settings → Link to app store) so `app-ads.txt` is verified.
   Release builds use the real ad units; debug builds use Google's test ads. Never tap your own live ads.
5. **Store listing**: use `store/listing.md`, `store/play_icon_512.png` and `store/feature_graphic_1024x500.png`,
   plus at least 2 phone screenshots. Do not show the WhatsApp logo or name in screenshots or graphics.

## 5. Force an update (Firebase Remote Config)

The app reads `min_supported_version_code` from Firebase Remote Config at start-up.
Installs with a lower `versionCode` must update before they can use the app.

1. Firebase console → project `statuspocket-7ae6a` → **Remote Config** → **Add parameter**.
2. Key `min_supported_version_code`, type **Number**, default value `1`. **Publish changes**.
3. To force everyone below version N to update: change the value to N and publish. Use only for
   serious problems (crashes, broken features). Users get Play's full-screen update screen.

Normal updates need nothing: when a newer version has been on Play for 2+ days, the app downloads
it in the background (asking at most every 3 days) and offers "Restart".
In-app updates only work for installs from Play; test them with Play Console **internal app sharing**.

