# Wizarr for Android

Native Android client for administering a self-hosted [Wizarr](https://github.com/wizarrrr/wizarr) server. Built with Jetpack Compose and Material 3.

Works against an unchanged upstream Wizarr instance — no server-side plugin or fork required.

- **Min SDK:** Android 8.0 (API 26)
- **Target SDK:** Android 17 (API 37)
- **Tested server version:** Wizarr 2026.12.x
- **Languages:** English, German

## Features

- **Home:** active streams, each with a live page (progress, viewer, device, server, stream details), quick stats for the past week, and an inbox for offline servers, expiring accounts, and unused invites.
- **People:** unified user list across all connected media servers, expiry management, library/permission toggles, password reset links, and recent watch history.
- **Invites:** create invites with live ticket preview, QR code, and link/image sharing.
- **Activity:** playback charts, top users, top titles, and full watch history with a page for every play.
- **Servers & Settings:** server health status, API key management, notifications (periodic polling via WorkManager, no push server), biometric app lock, home screen widget, and theme options.
- **Demo mode:** offline in-memory backend for trying out the app without a server.

### Limitations

Wizarr's REST API does not expose endpoints for editing media servers, libraries, wizard steps, or invitation page appearance — those actions open the corresponding page in the browser.

Live playback, per-user permissions/libraries, and full watch history require signing in with admin credentials (web session). When signed in with an API key only, those sections are omitted.

## Building

Requires JDK 17+ and Android SDK (API 37):

```sh
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

Note: Compose performance should always be evaluated on a `release` build rather than `debug`.

### Release signing

Create a `keystore.properties` file in the project root (git-ignored):

```properties
storeFile=upload-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```

If absent, release builds are produced unsigned.

### Policy URLs

`gradle.properties` defines `wizarr.docsUrl` and `wizarr.sourceUrl`. In-app links to `PRIVACY.md` and `DATA_DELETION.md` are built from `wizarr.docsUrl`.

## Testing

```sh
./gradlew :app:testDebugUnitTest
```

- `data/` — REST/web client tests against recorded upstream fixtures (`app/src/test/resources/upstream`), auth/session handling, caching, and picture resolution.
- `ui/` — Compose UI, accessibility, contrast, and screenshot generation (`app/build/outputs/screens`; set `WIZARR_SHOTS_LANGUAGE=de` for German).
- `UpstreamContractTest` — integration test against a live Wizarr instance (skipped unless `WIZARR_TEST_URL`, `WIZARR_TEST_USER`, and `WIZARR_TEST_PASSWORD` are set; creates/deletes test invites and modifies the first user temporarily — only run against a test instance).

## Project structure

```
app/src/main/kotlin/io/github/ricolehn/wizarr/
├── AppGraph.kt      manual DI container
├── data/
│   ├── net/         REST client, web session, HTML scrapers
│   ├── repo/        connection lifecycle, feeds, snapshot cache
│   ├── pictures/    poster/avatar resolution and Coil disk cache
│   ├── store/       DataStore preferences and Android Keystore encryption
│   ├── demo/        in-memory backend for demo mode and tests
│   └── model/       domain models
├── ui/
│   ├── app/         navigation, scaffold, transitions
│   ├── theme/       colors, typography, motion
│   ├── components/  reusable Compose components
│   └── ...          feature screens (home, people, invites, activity, playback, servers, settings, connect, lock)
├── watch/           WorkManager polling and local notifications
└── widget/          Glance home screen widget
```

## License

MIT. This is an independent community client and is not affiliated with the Wizarr project.
