# Privacy Policy — Wizarr for Android

- **App:** Wizarr for Android (`io.github.ricolehn.wizarr`)
- **Maintainer:** Enrico Lehn ([ricolehn](https://github.com/ricolehn))
- **Last updated:** 28 December 2026

Wizarr for Android is a client for a self-hosted [Wizarr](https://github.com/wizarrrr/wizarr) server. The app communicates directly with your configured server (and, for artwork, with the media servers configured in Wizarr or `plex.tv` as described below).

**Summary:** The developer does not collect, receive, or process any personal data. There are no ads, analytics, telemetry, crash reporting services, or developer-operated servers.

## Data stored on your device

| Data | Purpose |
| --- | --- |
| Wizarr server URL | Connecting to your server |
| Admin username | Displaying the active session |
| API key and session cookies | Staying signed in |
| Cached snapshots of users, invites, servers, and libraries | Fast startup before the next refresh |
| Cached posters, avatars, and last shared ticket image | Avoiding redundant image downloads |
| App preferences and notification state | Persisting settings and preventing duplicate alerts |

All data is stored in the app's private storage directory. API keys and session cookies are encrypted using a key stored in the Android Keystore that cannot be extracted from the device. Android cloud backup and device-to-device transfer are disabled (`allowBackup=false`).

Your admin password is sent directly to your Wizarr server during sign-in and is never stored on the device.

If you add the home screen widget, it displays user/invite counts and upcoming expirations. When App Lock is enabled, usernames are omitted from the widget.

## Network communication

The app sends requests only to the Wizarr server URL you configure (sign-in, creating/deleting invites, managing user access and permissions). Data handling on that server is controlled by whoever operates it.

### Artwork & Avatars

Wizarr does not expose a dedicated artwork endpoint for all media items, so the app loads posters and user avatars from:

- **Your connected media servers** (Jellyfin, Emby, Audiobookshelf, RomM) when they serve artwork without authentication, using the URLs configured in Wizarr.
- **`plex.tv`** for Plex user avatars referenced by Wizarr.

Artwork requests only reference item or user IDs and never include Wizarr API keys or session cookies.

HTTPS is used whenever the server supports it. Plain HTTP is supported for local/home network setups, with a warning before sending credentials over unencrypted internet connections.

## Permissions

| Permission | Purpose |
| --- | --- |
| `INTERNET` | Communicating with your Wizarr server and loading artwork |
| `ACCESS_NETWORK_STATE` | Detecting connectivity changes and active VPNs |
| `ACCESS_LOCAL_NETWORK` (Android 17+) | Reaching Wizarr and media servers on your local network |
| `POST_NOTIFICATIONS` | Optional local notifications when enabled in Settings |
| `USE_BIOMETRIC` / `USE_FINGERPRINT` | Optional App Lock using system biometrics |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` | Used by WorkManager for periodic background polling |

## Background checks

When notifications are enabled or the home screen widget is placed, WorkManager polls your Wizarr server roughly every 30 minutes directly from the device. No push notification service (FCM or similar) is used.

## Deleting data

See [DATA_DELETION.md](DATA_DELETION.md) for instructions on clearing local data and revoking server API keys.

## Changes & contact

Updates to this policy are tracked in the [git history](https://github.com/ricolehn/wizarr-android/commits/main/docs/PRIVACY.md). For questions, open an issue on [GitHub](https://github.com/ricolehn/wizarr-android/issues) (avoid posting private server details or credentials in public issues).
