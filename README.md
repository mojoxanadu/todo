# Todo List

A single-user Android app for keeping a hierarchical checklist that lives **encrypted** in this very GitHub repo.

- Material Design 3 UI (Jetpack Compose)
- Hierarchical checkboxes with add / delete / check / indent / unindent
- Autosaves to GitHub (debounced ~0.8s) using the Contents API
- AES-256-GCM with a key derived from your password via PBKDF2-HMAC-SHA256 (210k iterations)
- The server only ever stores ciphertext — your password never leaves your phone

## Vault file

A single file at the repo root, `todo.enc.json`, holds the entire vault:

```json
{
  "v": 1,
  "kdf": "PBKDF2-HMAC-SHA256",
  "iter": 210000,
  "salt": "<base64>",
  "iv":   "<base64>",
  "ct":   "<base64>"
}
```

`salt` is generated on first use and reused across saves so the same password keeps deriving the same key. `iv` is fresh every save (mandatory for GCM).

## Build

1. Open the project in **Android Studio Iguana** or newer.
2. Let Gradle sync — it will download all dependencies. (The Gradle wrapper is intentionally not committed; Studio will offer to generate it, or run `gradle wrapper` once at the project root if you have a system Gradle.)
3. Run on a device / emulator with Android 8.0 (API 26) or newer.

On first launch:
- Enter your **GitHub personal access token** (repo scope), the owner (`mojoxanadu`), and the repo (`todo`).
- Pick a password. If the vault does not exist yet, it will be created and pushed.

## Security notes

- The token is stored in DataStore (app-private storage). Treat the device as part of your trust boundary.
- If you ever leak the token publicly, **revoke it at https://github.com/settings/tokens** and create a new one — re-entering it in the app is enough.
- The password is held in memory only while the vault is unlocked, and zeroed on lock.
