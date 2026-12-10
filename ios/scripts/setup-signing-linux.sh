#!/usr/bin/env bash
set -euo pipefail

# Zero-Mac iOS Distribution Certificate helper for Linux (OpenSSL 3 compatible).
# Usage:
#   Step 1: ./ios/scripts/setup-signing-linux.sh csr "your@email.com" "Your Name"
#           -> Upload out/distribution.certSigningRequest to developer.apple.com
#              (Certificates -> '+' -> Apple Distribution), then download distribution.cer.
#   Step 2: ./ios/scripts/setup-signing-linux.sh p12 /path/to/distribution.cer
#           -> Produces out/distribution.p12 (with -legacy for macOS security import)
#              and prints the base64 string for GitHub Secret IOS_CERTIFICATE_BASE64.

OUT_DIR="${OUT_DIR:-$HOME/.trecho-ios-signing}"
mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

cmd="${1:-}"
case "$cmd" in
  csr)
    EMAIL="${2:?Usage: $0 csr <email> <common_name>}"
    CN="${3:?Usage: $0 csr <email> <common_name>}"
    KEY="$OUT_DIR/distribution.key"
    CSR="$OUT_DIR/distribution.certSigningRequest"

    openssl genrsa -out "$KEY" 2048
    chmod 600 "$KEY"
    openssl req -new -key "$KEY" -out "$CSR" -subj "/emailAddress=${EMAIL}/CN=${CN}/C=US"

    echo ""
    echo "Created private key: $KEY"
    echo "Created CSR:         $CSR"
    echo ""
    echo "Next:"
    echo "  1. Open https://developer.apple.com/account/resources/certificates/add"
    echo "  2. Select 'Apple Distribution' and upload: $CSR"
    echo "  3. Download the resulting .cer file and run:"
    echo "     $0 p12 ~/Downloads/distribution.cer"
    ;;

  p12)
    CER="${2:?Usage: $0 p12 </path/to/distribution.cer>}"
    KEY="$OUT_DIR/distribution.key"
    PEM="$OUT_DIR/distribution.pem"
    P12="$OUT_DIR/distribution.p12"

    if [ ! -f "$KEY" ]; then
      echo "Error: $KEY not found. Run '$0 csr ...' first." >&2
      exit 1
    fi

    read -rsp "Choose a password for the .p12 (save as IOS_CERTIFICATE_PASSWORD): " P12_PASS
    echo ""

    openssl x509 -inform DER -in "$CER" -out "$PEM"
    # -legacy is critical on OpenSSL 3 so macOS 'security import' on GitHub Actions accepts the .p12
    openssl pkcs12 -export -legacy \
      -out "$P12" \
      -inkey "$KEY" \
      -in "$PEM" \
      -passout "pass:${P12_PASS}"
    chmod 600 "$P12"

    B64_FILE="$OUT_DIR/distribution.p12.base64.txt"
    base64 -w 0 "$P12" > "$B64_FILE"
    chmod 600 "$B64_FILE"

    echo ""
    echo "Saved macOS-compatible .p12: $P12"
    echo "Saved base64 for GitHub Secret IOS_CERTIFICATE_BASE64: $B64_FILE"
    echo "Keep $OUT_DIR private (never commit it to git)."
    ;;

  *)
    echo "Usage:"
    echo "  $0 csr <email> <common_name>"
    echo "  $0 p12 </path/to/distribution.cer>"
    exit 1
    ;;
esac
