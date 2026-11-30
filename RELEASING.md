# Releasing bunnyscan

bunnyscan reaches a phone through Google Play's internal testing track: a private release that only the people on its tester list can find and install. Each new version is an Android App Bundle (`.aab`, the file format Play takes) uploaded in Play Console.

## App ids and keys

| Build | App id | Signed with | Label on the phone |
|---|---|---|---|
| Play (release) | `dev.migs.bunnyscan` | Google's app signing key | bunnyscan |
| Debug | `dev.migs.bunnyscan.debug` | the laptop's debug key | bunnyscan debug |

The two builds are separate apps with separate scans, so a debug build installed over USB never clashes with the Play build.

The release build is signed with the upload key: `bunnyscan-upload.jks`, with its passwords in `keystore.properties`. Both files sit in the repo root and git ignores them. Keep a copy of both in a password manager. Play re-signs every upload with an app signing key that Google holds, so a lost upload key can be replaced from Play Console; the app itself never changes key. Without `keystore.properties` the release build falls back to the debug key, and Play refuses that bundle.

## First release (once)

1. In Play Console, create an app named bunnyscan: default language, App, Free.
2. Under Testing > Internal testing > Testers, create an email list holding the Google account on the phone. Copy the "Join on the web" link.
3. Build the bundle: `./gradlew :app:bundleRelease`. It lands in `app/build/outputs/bundle/release/app-release.aab`.
4. Under Internal testing, create a new release. Accept Play App Signing with a key that Google generates, upload `app-release.aab`, then save, review and roll out.
5. Play Console lists any declarations it still needs before the release goes out, such as the privacy policy, data safety, ads and content rating. Fill those in where it asks.
6. On the phone, open the join link, accept the invitation, and install bunnyscan from the Play Store.

## Each update

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName`. Play refuses a `versionCode` it has already received.
2. Run the checks: `./gradlew :app:testDebugUnitTest :app:lintDebug`.
3. Build the bundle with `./gradlew :app:bundleRelease`.
4. Under Internal testing, create a new release with the new bundle and roll it out. The phone picks the update up through the Play Store.
