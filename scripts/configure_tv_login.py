"""Configure a clean Compact build from the official public client document."""
import argparse
import json
import re
from pathlib import Path
from urllib.request import HTTPRedirectHandler, build_opener

BACKEND = "https://api.nuvio.tv"


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def client_properties(document):
    if (document.get("version") != 1 or document.get("service") != "nuvio"
            or document.get("backend_url", "").rstrip("/") != BACKEND
            or document.get("capabilities", {}).get("tv_login") is not True):
        raise ValueError("Unexpected official TV login configuration")
    key = document.get("publishable_key", "")
    if not re.fullmatch(r"[A-Za-z0-9_.-]{16,4096}", key) or key.startswith("sb_secret_"):
        raise ValueError("Missing or invalid publishable key")
    return {
        "NUVIO_SUPABASE_URL": BACKEND,
        "NUVIO_SUPABASE_ANON_KEY": key,
        "TV_LOGIN_WEB_BASE_URL": "https://nuvio.tv/tv-login",
        "DEVICE_LOGIN_WEB_BASE_URL": "https://nuvio.tv/link",
        "AVATAR_PUBLIC_BASE_URL": BACKEND + "/storage/v1/object/public/avatars",
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    with build_opener(NoRedirect()).open(BACKEND + "/.well-known/nuvio", timeout=20) as response:
        values = client_properties(json.loads(response.read(65536)))
    if not args.check:
        # Never overwrite a developer's existing local configuration.
        with Path("local.properties").open("x", encoding="ascii") as target:
            for name, value in values.items():
                print(f"{name}={value}", file=target)
    print("Official Nuvio TV login configuration validated")
