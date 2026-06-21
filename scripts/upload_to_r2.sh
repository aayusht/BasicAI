#!/usr/bin/env bash
set -euo pipefail

: "${AWS_ACCESS_KEY_ID:?Set AWS_ACCESS_KEY_ID}"
: "${AWS_SECRET_ACCESS_KEY:?Set AWS_SECRET_ACCESS_KEY}"

ENDPOINT="https://56c53688ec1516c0da8b42b8e215d970.r2.cloudflarestorage.com"
BUCKET="models"

if [[ $# -lt 1 ]]; then
  echo "usage: $0 <file> [file ...]" >&2
  exit 2
fi

for f in "$@"; do
  [[ -f "$f" ]] || { echo "not a file: $f" >&2; exit 1; }
  rclone copy "$f" ":s3:${BUCKET}/" \
    --s3-provider Cloudflare \
    --s3-region auto \
    --s3-endpoint "$ENDPOINT" \
    --s3-access-key-id "$AWS_ACCESS_KEY_ID" \
    --s3-secret-access-key "$AWS_SECRET_ACCESS_KEY" \
    --s3-chunk-size 64M \
    --s3-upload-concurrency 8 \
    --s3-no-check-bucket \
    --progress
done
