# Google Play Release Checklist

Reference notes for publishing `io.github.ricolehn.wizarr` on Google Play.

## Prerequisites

1. **Branding approval:** Confirm permission from the Wizarr maintainers before publishing under the "Wizarr" name/logo, or rebrand (`app_name` in `strings.xml`, `fastlane/` titles, and launcher/wizard drawables).
2. **Public policy URLs:** Verify both links are publicly accessible on `main`:
   - <https://github.com/ricolehn/wizarr-android/blob/main/docs/PRIVACY.md>
   - <https://github.com/ricolehn/wizarr-android/blob/main/docs/DATA_DELETION.md>
3. **Upload key:** Generate a dedicated release keystore and configure `keystore.properties` (see [README](../README.md#release-signing)):

   ```sh
   keytool -genkeypair -v -keystore upload-key.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

## Release steps

1. Bump `wizarr.versionCode` and `wizarr.versionName` in [`gradle.properties`](../gradle.properties) and add release notes under `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt`.
2. Build the App Bundle: `./gradlew :app:bundleRelease` (`app/build/outputs/bundle/release/app-release.aab`).
3. Upload metadata and screenshots from [`fastlane/metadata/android`](../fastlane/metadata/android) (Category: **Tools**, free, no ads).
4. Test via Internal Testing, then Closed Testing (12 testers / 14 days for personal accounts), before promoting to Production.

## Regenerating store screenshots

```sh
WIZARR_STORE=1 ./gradlew :app:testDebugUnitTest --tests '*StoreShots*'
WIZARR_STORE=1 WIZARR_SHOTS_LANGUAGE=de ./gradlew :app:testDebugUnitTest --tests '*StoreShots*'
```

## Play Console declarations

| Field | Value |
| --- | --- |
| Privacy policy | <https://github.com/ricolehn/wizarr-android/blob/main/docs/PRIVACY.md> |
| Data deletion | <https://github.com/ricolehn/wizarr-android/blob/main/docs/DATA_DELETION.md> |
| Ads | No |
| Advertising ID | Not used |
| Target audience | 18+ |
| Content rating | Utility / Tools (no user-to-user chat, purchases, or location) |

### Review instructions (App Access)

> Wizarr for Android is a client for a self-hosted Wizarr server. Tap "Try it with demo data" on the sign-in screen to explore the full app offline with sample users, invites, servers, and activity data — no server or credentials required. To exit demo mode, open Settings (top-right gear on Home) and tap "Leave the demo".

### Data safety

All requests go strictly to the user's self-hosted server (plus unauthenticated artwork fetches from their configured media servers / `plex.tv`). Nothing is sent to the developer. Following Google Play's strict definition of off-device transmission:

- **Name** (optional guest name on invites): Collected, not shared, App functionality, Optional.
- **User IDs** (admin username, media server usernames/IDs): Collected, not shared, App functionality & Account management, Required.
- **Other user-generated content** (invite message/note): Collected, not shared, App functionality, Optional.
- **Encrypted in transit:** No (HTTPS is used when available, but plain HTTP is allowed for local home servers).
- **Deletion link:** `DATA_DELETION.md` URL above.

### Local network permission (`ACCESS_LOCAL_NETWORK`)

Required on Android 17+ because most self-hosted Wizarr instances run on private LAN addresses (e.g. `192.168.x.x:5690`) without mDNS/DNS-SD discovery. Requested only when connecting to a local address; remote HTTPS servers and demo mode continue to work if denied.
