#!/usr/bin/env bash
# Puts what's committed online: scripts/deploy.sh
# Needs `aws login`, Docker, Node and `terraform apply` done once in infra/live. Going back to an earlier version:
#   scripts/deploy.sh <version>    (one of the last few, the web app stays as it is)
set -euo pipefail
cd "$(dirname "$0")/.."
export AWS_PAGER="" AWS_DEFAULT_REGION=eu-north-1

services=(investment-service bank-account-service social-service price-worker)
infra=$(terraform -chdir=infra/live output -json)
value() { jq -r ".$1" <<<"$infra"; }
images=$(value images.value)
address=$(value address.value)
server=$(value server_id.value)
bucket() { value "buckets.value.$1"; }

# Makes a secret the first time and never changes it
secret() {
  aws ssm get-parameter --name "/trackit/live/$1" > /dev/null 2>&1 && return
  aws ssm put-parameter --name "/trackit/live/$1" --type SecureString --value "$2" > /dev/null
  echo "Made $1"
}

on_server() {
  local id status
  id=$(aws ssm send-command --instance-ids "$server" --document-name AWS-RunShellScript \
    --parameters "$(jq -n --arg command "$1" '{commands: [$command], executionTimeout: ["900"]}')" \
    --query Command.CommandId --output text)
  while :; do
    sleep 5
    status=$(aws ssm get-command-invocation --command-id "$id" --instance-id "$server" --query Status --output text 2> /dev/null || echo Pending)
    case $status in Pending | InProgress | Delayed) ;; *) break ;; esac
  done
  aws ssm get-command-invocation --command-id "$id" --instance-id "$server" --query '[StandardOutputContent,StandardErrorContent]' --output text
  [ "$status" = Success ]
}

if [ $# -gt 0 ]; then
  version=$1
else
  if [ -n "$(git status --porcelain)" ] && [ -z "${ALLOW_UNCOMMITTED:-}" ]; then
    echo "Commit your changes first, so that it's known what runs online" >&2
    exit 1
  fi
  version=$(git rev-parse --short=10 HEAD)${ALLOW_UNCOMMITTED:+-$(date +%H%M%S)}

  secret DB_PASSWORD "$(openssl rand -hex 24)"
  secret INTERNAL_KEY "$(openssl rand -hex 32)"
  eodhd=$(sed -n 's/^EODHD_API_KEY=//p' .env 2> /dev/null | tr -d "\"'")
  [ -z "$eodhd" ] || secret EODHD_API_KEY "$eodhd"

  # Connecting banks, once .env names the application registered at Enable Banking for the live address. It isn't the
  # one used on this computer. These two follow .env, so that another application can take its place.
  bank_app=$(sed -n 's/^LIVE_ENABLE_BANKING_APP_ID=//p' .env 2> /dev/null | tr -d "\"'")
  bank_key=$(sed -n 's/^LIVE_ENABLE_BANKING_KEY_PATH=//p' .env 2> /dev/null | tr -d "\"'")
  if [ -n "$bank_app" ]; then
    # Only the key's own characters, in one line, because a parameter holds at most 4 KB. From a file, so that it's
    # never among the running programs' arguments.
    key_file=$(mktemp)
    grep -v -- ----- "$bank_key" | tr -d '\r\n' > "$key_file"
    aws ssm put-parameter --overwrite --name /trackit/live/ENABLE_BANKING_KEY --type SecureString --value "file://$key_file" > /dev/null
    rm -f "$key_file"
    aws ssm put-parameter --overwrite --name /trackit/live/ENABLE_BANKING_APP_ID --type SecureString --value "$bank_app" > /dev/null
    secret ENABLE_BANKING_SESSION_KEY "$(openssl rand -base64 32)"
  fi

  aws ecr get-login-password | docker login --username AWS --password-stdin "${images%%/*}" > /dev/null 2>&1
  for service in "${services[@]}"; do
    echo "Building $service"
    docker buildx build -q --platform linux/arm64 --provenance=false --build-arg SERVICE="$service" \
      -t "$images/$service:$version" . > /dev/null
    docker push -q "$images/$service:$version" > /dev/null
  done

  settings=$(mktemp)
  trap 'rm -f "$settings"' EXIT
  cat > "$settings" <<SETTINGS
IMAGES=$images
ADDRESS=$address
LOGIN_ISSUER=$(value login_issuer.value)
LOGIN_CLIENT_ID=$(value login_client_id.value)
UPLOADS_BUCKET=$(bucket uploads)
BACKUPS_BUCKET=$(bucket backups)
SETTINGS
  aws s3 cp --only-show-errors --recursive infra/live/server "s3://$(bucket deploy)/$version"
  aws s3 cp --only-show-errors "$settings" "s3://$(bucket deploy)/$version/settings.env"
fi

echo "Starting $version on the server"
on_server "aws s3 cp --only-show-errors --region eu-north-1 s3://$(bucket deploy)/$version/update.sh /opt/trackit/update.sh && bash /opt/trackit/update.sh $version $(bucket deploy)"

if [ $# -eq 0 ]; then
  echo "Building the web app"
  # Into another folder, so that it doesn't mix with one built for this computer
  (cd web && npm ci --silent && npx tsc -b && VITE_LOGIN_ISSUER=$(value login_issuer.value) VITE_LOGIN_CLIENT_ID=$(value login_client_id.value) \
    npx vite build --outDir dist-live --emptyOutDir > /dev/null)
  # New files first and index.html last, so that nobody gets a page whose files aren't there yet. Old ones stay for
  # those who still have the app open.
  aws s3 cp --only-show-errors --recursive web/dist-live/assets "s3://$(bucket web)/assets" --cache-control "public,max-age=31536000,immutable"
  aws s3 cp --only-show-errors --recursive web/dist-live "s3://$(bucket web)" --exclude "assets/*" --cache-control "no-cache"
  aws cloudfront create-invalidation --distribution-id "$(value distribution_id.value)" --paths /index.html /theme.js /favicon.svg > /dev/null
fi
echo "Online: $address"
