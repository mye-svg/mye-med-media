#!/usr/bin/env python3
"""Local manifest server for the six App A tests.

Serves a directory over http on 127.0.0.1:8099 (reached from the emulator through `adb reverse`),
and appends one line per request to requests.log so a test can prove the app did NOT call it.

The mode file switches what /version.json returns, so the same running server can serve the live
manifest, a manifest with one byte changed, or a manifest whose signature is missing:

  live     version.json + version.json.rsa.sig exactly as published
  flipped  version-flipped.json (one byte changed) + the real signature
  nosig    version.json, and the signature URL answers 404
"""
import http.server
import os
import socketserver
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
SERVED = os.path.join(ROOT, "served")
LOG = os.path.join(ROOT, "requests.log")
MODE = os.path.join(ROOT, "mode")
PORT = 8099


def mode():
    try:
        with open(MODE) as f:
            return f.read().strip() or "live"
    except OSError:
        return "live"


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **kw):
        super().__init__(*a, directory=SERVED, **kw)

    def log_message(self, fmt, *args):
        with open(LOG, "a") as f:
            f.write("%s %s\n" % (self.path, fmt % args))

    def do_GET(self):
        m = mode()
        path = self.path.split("?")[0]
        if path == "/version.json":
            name = "version-flipped.json" if m == "flipped" else "version.json"
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            with open(os.path.join(SERVED, name), "rb") as f:
                body = f.read()
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        if path == "/version.json.rsa.sig" and m == "nosig":
            self.send_error(404, "no signature")
            return
        super().do_GET()


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True


if __name__ == "__main__":
    os.makedirs(SERVED, exist_ok=True)
    with Server(("127.0.0.1", PORT), Handler) as httpd:
        sys.stderr.write("serving %s on %d\n" % (SERVED, PORT))
        httpd.serve_forever()
