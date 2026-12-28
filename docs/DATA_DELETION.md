# Data Deletion — Wizarr for Android

- **App:** Wizarr for Android (`io.github.ricolehn.wizarr`)
- **Maintainer:** Enrico Lehn ([ricolehn](https://github.com/ricolehn))

Wizarr for Android does not use any developer-managed accounts or cloud servers. All data stays on your device and on your own Wizarr server.

## Deleting local app data

1. Open **Wizarr**.
2. Go to **Home → Settings** (gear icon).
3. Scroll to the bottom and tap **Sign out**, then confirm.

Signing out immediately removes:
- **On your device:** server URL, username, encrypted API key and session cookies, cached lists, cached posters/avatars, widget state, notification history, and server-specific settings.
- **On your Wizarr server:** the API key created by the app and its active web session.

If the server is unreachable during sign-out, the app shows the API key name so you can revoke it manually in Wizarr under **Settings → API Keys**.

Appearance settings (theme, dynamic color) and the App Lock toggle remain until you uninstall the app or clear its storage in Android Settings.

### Removing data without opening the app

- Uninstall the app, or clear storage under **Android Settings → Apps → Wizarr → Storage → Clear storage**.
- In the Wizarr web UI, open **Settings → API Keys** and delete the key starting with `Wizarr for Android`.

If you signed in with your own pre-existing API key, the app does not delete it on sign-out.

## Deleting data on your Wizarr server

User accounts, invites, and watch history live on your Wizarr server and are unaffected by uninstalling the app.

- **Admins** can delete invites or users directly in the app or via the Wizarr web UI.
- **Invited users** should contact their server administrator.

## Questions

Open an issue on [GitHub](https://github.com/ricolehn/wizarr-android/issues) without including private credentials or personal data. See also the [Privacy Policy](PRIVACY.md).
