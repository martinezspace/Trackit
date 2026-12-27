#!/usr/bin/env bash
# Puts the live server's secrets into Parameter Store. Needed once, and again after changing EODHD_API_KEY or
# LIVE_ENABLE_BANKING_* in .env. The server reads them at the next release. Needs `aws login`.
set -euo pipefail
cd "$(dirname "$0")/.."
export AWS_PAGER="" AWS_DEFAULT_REGION=eu-north-1

from_env() { sed -n "s/^$1=//p" .env 2> /dev/null | tr -d "\"'"; }
# From a file, so that a secret is never among the running programs' arguments
put() {
  local file
  file=$(mktemp)
  printf %s "$2" > "$file"
  aws ssm put-parameter --overwrite --name "/trackit/live/$1" --type SecureString --value "file://$file" > /dev/null
  rm -f "$file"
  echo "Saved $1"
}
# Made up the first time and never changed: the database and stored bank sessions depend on them
make_once() {
  aws ssm get-parameters-by-path --path /trackit/live --query 'Parameters[].Name' --output text | grep -qw "/trackit/live/$1" || put "$1" "$2"
}

make_once DB_PASSWORD "$(openssl rand -hex 24)"
make_once INTERNAL_KEY "$(openssl rand -hex 32)"
make_once ENABLE_BANKING_SESSION_KEY "$(openssl rand -base64 32)"

eodhd=$(from_env EODHD_API_KEY)
[ -z "$eodhd" ] || put EODHD_API_KEY "$eodhd"

# The application registered at Enable Banking for the live address, not the one used on this computer
bank_app=$(from_env LIVE_ENABLE_BANKING_APP_ID)
if [ -n "$bank_app" ]; then
  # Only the key's own characters, in one line, because a parameter holds at most 4 KB
  put ENABLE_BANKING_KEY "$(grep -v -- ----- "$(from_env LIVE_ENABLE_BANKING_KEY_PATH)" | tr -d '\r\n')"
  put ENABLE_BANKING_APP_ID "$bank_app"
fi
