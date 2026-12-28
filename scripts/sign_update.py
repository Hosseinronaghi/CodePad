"""Sign a release locally. No keystore creation, password files or remote upload."""
from pathlib import Path
import argparse, re, subprocess, shutil, tempfile, hashlib


def run(*args):
    return subprocess.check_output(args, text=True, encoding="utf-8", errors="replace")


def signer(tool, apk):
    data = run(tool, "verify", "--print-certs", str(apk))
    # Build-tools may add a platform version to the signer label.
    # Only use a signer's certificate, never a key digest or source stamp.
    pins = set()
    for line in data.splitlines():
        if not re.match(r"^\s*(?:V[1-9](?:\.\d+)?\s+)?Signer\b",line,re.I):
            continue
        match = re.search(r"\bcertificate\s+SHA-?256\s+digest:\s*([0-9a-f: ]+)\s*$",line,re.I)
        if match:
            digest = re.sub(r"[: ]", "", match[1]).lower()
            if len(digest) != 64:
                raise ValueError("Invalid certificate fingerprint")
            pins.add(digest)
    if len(pins) != 1:
        raise ValueError("One verified signer is required. Check apksigner verify --print-certs.")
    return pins.pop()


def package(tool, apk):
    meta = run(tool, "dump", "badging", str(apk))
    match = re.search(r"package: name='([^']+)' versionCode='(\d+)'", meta)
    if not match or match[1] != "com.codepad.editor" or "application-debuggable" in meta:
        raise ValueError("Select an unsigned production package, not the preview")
    return int(match[2])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--unsigned", required=True, type=Path)
    parser.add_argument("--previous", required=True, type=Path)
    parser.add_argument("--keystore", required=True, type=Path)
    parser.add_argument("--alias", required=True)
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args()
    sign = shutil.which("apksigner")
    aapt = shutil.which("aapt")
    if not sign or not aapt:
        raise SystemExit("Add Android SDK build-tools to PATH.")
    if args.out.exists():
        raise SystemExit("Choose a new output filename.")
    prior = signer(sign, args.previous)
    old = run(aapt, "dump", "badging", str(args.previous))
    m = re.search(r"package: name='com\.codepad\.editor' versionCode='(\d+)'", old)
    if not m or package(aapt, args.unsigned) <= int(m[1]):
        raise SystemExit("Package mismatch or versionCode did not increase.")
    print("Required SHA-256:", prior)
    with tempfile.TemporaryDirectory() as work:
        candidate = Path(work) / "candidate.apk"
        subprocess.run([sign, "sign", "--ks", str(args.keystore), "--ks-key-alias", args.alias,
                        "--out", str(candidate), str(args.unsigned)], check=True)
        if signer(sign, candidate) != prior:
            raise SystemExit("Signer mismatch. No update exported. Keep the existing app installed.")
        with args.out.open("xb") as target, candidate.open("rb") as source:
            shutil.copyfileobj(source, target)
    print("Verified signer and version. APK SHA-256:", hashlib.sha256(args.out.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
