# Signing updates

The Android app (and any later Windows build) refuses an update unless the manifest it reads
carries a detached signature made with the private half of the update key. This is what stops a
network attacker from rewriting `version.json` or the atlas manifest and pointing the app at
their own file.

* Public key: built into the app (`Trust.java`), fingerprint `84:5c:02:67:…:c1:b9:83`.
* Private key: **not in this repository**. It lives at
  `~/.vault/mye-update-signing/update-signing-private.pem` (mode 600). Losing it means a new
  build; leaking it means the whole update channel is compromised.

## Every time a manifest changes

    python3 scripts/sign-update.py path/to/version.json
    python3 scripts/sign-update.py path/to/cand/layers/manifest.json

That writes `version.json.sig` and `manifest.json.sig` next to the files (base64, one line).
Publish each `.sig` beside the file it signs, in the same deploy. Without it the app treats the
manifest as untrusted and simply does not offer the update (it never installs an unverified file).

## What the app checks before installing an APK

1. `version.json.sig` verifies against the pinned key — otherwise the offer is ignored.
2. The APK's byte length matches `size` from the signed manifest.
3. The APK's SHA-256 matches `apkSha256` when present, and its md5 matches `md5`.
4. The APK is signed with the same certificate as the installed app.

Any mismatch: the file is deleted and the reader sees a plain message. The atlas layers are
checked the same way — the manifest signature first, then the per-file hash from that manifest.
