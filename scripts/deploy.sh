#!/usr/bin/env bash
# Puts a commit online. GitHub runs it for every version tag (.github/workflows/release.yml), which is the usual way.
# By hand, when GitHub can't: scripts/deploy.sh [commit or tag], with `aws login`, Docker, JDK 21 and Node.
# The server's secrets come from scripts/live-secrets.sh, and what this reads first from `terraform apply` in infra/live.
set -euo pipefail
cd "$(dirname "$0")/.."
export AWS_PAGER="" AWS_DEFAULT_REGION=eu-north-1

if [ $# -eq 0 ] && [ -n "$(git status --porcelain)" ]; then
  echo "Commit your changes first, so that it's known what runs online" >&2
  exit 1
fi
commit=$(git rev-parse --verify "${1:-HEAD}^{commit}")
version=${commit:0:10}

settings=$(aws ssm get-parameter --name /trackit/release/live --query Parameter.Value --output text)
setting() { jq -er ".$1" <<<"$settings"; }
images=$(setting images)
server=$(setting server)
deploy=$(setting buckets.deploy)
web=$(setting buckets.web)
issuer=$(setting login_issuer)
client=$(setting login_client_id)

# Built from a copy of the commit, so that nothing else gets in and programs running from this folder aren't disturbed
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git archive "$commit" | tar -x -C "$work"

echo "Building the web app"
(
  cd "$work/web"
  npm ci --silent --no-audit --no-fund
  npx tsc -b
  VITE_LOGIN_ISSUER=$issuer VITE_LOGIN_CLIENT_ID=$client npx vite build --logLevel warn
)

# A version's images never change, so those already there are used again
missing=()
for service in investment-service bank-account-service social-service price-worker; do
  aws ecr describe-images --repository-name "${images#*/}/$service" --image-ids "imageTag=$version" > /dev/null 2>&1 || missing+=("$service")
done
if [ ${#missing[@]} -gt 0 ]; then
  echo "Building ${missing[*]}"
  (cd "$work" && ./mvnw -B -q -pl "$(IFS=,; echo "${missing[*]}")" -am package -DskipTests)
  aws ecr get-login-password | docker login --username AWS --password-stdin "${images%%/*}" > /dev/null 2>&1
  for service in "${missing[@]}"; do
    # Takes the place of the Dockerfile's own build stage, which would download every dependency again
    mkdir -p "$work/jars/app/$service/target"
    cp "$work/$service/target/$service"-*.jar "$work/jars/app/$service/target/"
    docker buildx build -q --platform linux/arm64 --provenance=false --build-arg SERVICE="$service" \
      --build-context build="$work/jars" -t "$images/$service:$version" "$work" > /dev/null
    docker push -q "$images/$service:$version" > /dev/null
  done
fi

cat > "$work/settings.env" <<SETTINGS
IMAGES=$images
ADDRESS=$(setting address)
LOGIN_ISSUER=$issuer
LOGIN_CLIENT_ID=$client
UPLOADS_BUCKET=$(setting buckets.uploads)
BACKUPS_BUCKET=$(setting buckets.backups)
SETTINGS
aws s3 cp --only-show-errors --recursive "$work/infra/live/server" "s3://$deploy/$version"
aws s3 cp --only-show-errors "$work/settings.env" "s3://$deploy/$version/settings.env"

echo "Starting $version on the server"
command=$(cat <<SERVER
old=\$(sed -n 's/^VERSION=//p' /opt/trackit/.env 2> /dev/null)
start() {
  aws s3 cp --only-show-errors --region eu-north-1 "s3://$deploy/\$1/update.sh" /opt/trackit/update.sh \
    && bash /opt/trackit/update.sh "\$1" $deploy
}
start $version && exit 0
[ -n "\$old" ] && [ "\$old" != $version ] || exit 1
echo "$version didn't start, so the server goes back to \$old"
start "\$old"
exit 1
SERVER
)
id=$(aws ssm send-command --instance-ids "$server" --document-name AWS-RunShellScript \
  --parameters "$(jq -n --arg command "$command" '{commands: [$command], executionTimeout: ["1500"]}')" \
  --query Command.CommandId --output text)
answer() { aws ssm get-command-invocation --command-id "$id" --instance-id "$server" --query "$1" --output text; }
while :; do
  sleep 5
  status=$(answer Status 2> /dev/null || echo Pending)
  case $status in Pending | InProgress | Delayed) ;; *) break ;; esac
done
answer StandardOutputContent
if [ "$status" != Success ]; then
  answer StandardErrorContent >&2
  echo "$version isn't online: $status. The web app wasn't changed." >&2
  exit 1
fi

# New files first and index.html last, so that nobody gets a page whose files aren't there yet. Old ones stay for
# those who still have the app open.
aws s3 cp --only-show-errors --recursive "$work/web/dist/assets" "s3://$web/assets" --cache-control "public,max-age=31536000,immutable"
aws s3 cp --only-show-errors --recursive "$work/web/dist" "s3://$web" --exclude "assets/*" --exclude index.html --cache-control "no-cache"
aws s3 cp --only-show-errors "$work/web/dist/index.html" "s3://$web/index.html" --cache-control "no-cache"
aws cloudfront create-invalidation --distribution-id "$(setting distribution)" --paths /index.html /theme.js /favicon.svg > /dev/null
echo "Online: $(setting address)"
