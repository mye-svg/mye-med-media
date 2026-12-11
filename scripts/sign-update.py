#!/usr/bin/env python3
"""Sign an update file for the MYE_N apps.

The Android app and the Windows app carry the public half of this key. They refuse any update
whose manifest does not carry a signature made with the private half, so changing the manifest on
the site is not enough to push a file to a phone.

    python3 scripts/sign-update.py version.json

writes version.json.sig (base64, one line). The private key lives outside the repo:
MYE_UPDATE_KEY, or ~/.vault/mye-update-signing/update-signing-private.pem
"""
import base64
import os
import subprocess
import sys

KEY = os.environ.get("MYE_UPDATE_KEY") or os.path.expanduser(
    "~/.vault/mye-update-signing/update-signing-private.pem")


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    for path in sys.argv[1:]:
        if not os.path.isfile(path):
            print("missing:", path)
            return 1
        if not os.path.isfile(KEY):
            print("private key not found:", KEY)
            return 1
        out = subprocess.run(
            ["openssl", "dgst", "-sha256", "-sign", KEY, path],
            check=True, capture_output=True).stdout
        sig = base64.b64encode(out).decode("ascii")
        with open(path + ".sig", "w", encoding="ascii") as f:
            f.write(sig + "\n")
        print(path + ".sig", len(sig), "chars")
    return 0


if __name__ == "__main__":
    sys.exit(main())
