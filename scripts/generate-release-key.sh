#!/usr/bin/env bash
# ==============================================================================
# Bankit — Release Keystore Generator (Bash)
# ==============================================================================
# Generates a production-grade 4096-bit RSA PKCS12 signing keystore for Bankit,
# extracts certificate fingerprints, and produces Base64 output for GitHub Secrets.
# ==============================================================================

set -euo pipefail

KEYSTORE_NAME="bankit-release.keystore"
KEY_ALIAS="bankit-release-key"
BASE64_OUTPUT="keystore_base64.txt"
VALIDITY_DAYS=10950
KEY_SIZE=4096
DNAME="CN=Bankit Release, OU=Security, O=Bankit, C=IN"

echo "================================================================="
echo "   Bankit Android Release Keystore Generator"
echo "================================================================="

if [ -f "$KEYSTORE_NAME" ]; then
    echo "ERROR: '$KEYSTORE_NAME' already exists in the current directory."
    echo "Refusing to overwrite an existing release keystore."
    exit 1
fi

echo ""
echo "Generating 4096-bit RSA PKCS12 keystore ($KEYSTORE_NAME)..."
echo "You will be prompted to create a strong Keystore password."
echo "-----------------------------------------------------------------"

keytool -genkeypair -v \
    -keystore "$KEYSTORE_NAME" \
    -alias "$KEY_ALIAS" \
    -keyalg RSA \
    -keysize "$KEY_SIZE" \
    -validity "$VALIDITY_DAYS" \
    -storetype PKCS12 \
    -dname "$DNAME"

echo ""
echo "Keystore generated successfully: $KEYSTORE_NAME"
echo "-----------------------------------------------------------------"
echo "Generating Base64 representation for GitHub Secrets..."

base64 -w 0 "$KEYSTORE_NAME" > "$BASE64_OUTPUT"

echo "Base64 encoded string written to: $BASE64_OUTPUT"
echo ""
echo "-----------------------------------------------------------------"
echo "Certificate Fingerprints (Verification Record):"
echo "-----------------------------------------------------------------"
keytool -list -v -keystore "$KEYSTORE_NAME" -alias "$KEY_ALIAS" | grep -E "(Owner|SHA1:|SHA256:)"

echo ""
echo "================================================================="
echo "   NEXT STEPS — GitHub Secrets Configuration"
echo "================================================================="
echo "1. Go to your GitHub repository -> Settings -> Secrets and variables -> Actions"
echo "2. Add the following Repository Secrets:"
echo "   - RELEASE_KEYSTORE_BASE64   : Content of '$BASE64_OUTPUT'"
echo "   - RELEASE_KEYSTORE_PASSWORD : The password you entered above"
echo "   - RELEASE_KEY_ALIAS         : $KEY_ALIAS"
echo "   - RELEASE_KEY_PASSWORD      : The password you entered above"
echo ""
echo "CRITICAL SECURITY WARNING:"
echo "- Never commit '$KEYSTORE_NAME' or '$BASE64_OUTPUT' to git."
echo "- Back up '$KEYSTORE_NAME' to encrypted, air-gapped offline storage."
echo "================================================================="
