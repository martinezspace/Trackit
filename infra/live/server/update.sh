#!/bin/bash
# Starts a version on the server. scripts/deploy.sh sends it here: update.sh <version> <deploy bucket>
set -euo pipefail
version=$1
bucket=$2
cd /opt/trackit
export AWS_DEFAULT_REGION=eu-north-1

for file in compose.yml Caddyfile databases.sql backup.sh check.sh trackit-backup.service trackit-backup.timer \
  trackit-prices.service trackit-prices.timer trackit-check.service trackit-check.timer settings.env; do
  aws s3 cp --only-show-errors "s3://$bucket/$version/$file" "$file"
done
chmod 755 backup.sh check.sh
# When the nightly jobs last worked. The first time they count from now.
mkdir -p done
for job in backup prices; do [ -e "done/$job" ] || touch "done/$job"; done

# Secrets are written only here, readable only by root
umask 077
{
  cat settings.env
  echo "VERSION=$version"
  aws ssm get-parameters-by-path --path /trackit/live --with-decryption \
    --query 'Parameters[].[Name,Value]' --output text | sed 's#^/trackit/live/##; s#\t#=#'
} > .env.new
# The bank key goes into a file of its own, which only the services' user can read
mkdir -p keys
sed -n 's/^ENABLE_BANKING_KEY=//p' .env.new > keys/enable-banking.key
chown -R 10001 keys
chmod 500 keys
chmod 400 keys/enable-banking.key
sed -i '/^ENABLE_BANKING_KEY=/d' .env.new
mv .env.new .env
. ./.env

aws ecr get-login-password | docker login --username AWS --password-stdin "${IMAGES%%/*}" > /dev/null 2>&1
docker compose --profile prices pull -q
docker compose up -d --remove-orphans
# The proxy reads its file only when it starts
docker compose restart proxy

# 401 means it runs and wants a login
for service in investments/api/investment-accounts banking/api/bank-accounts social/api/profile; do
  for try in $(seq 90); do
    [ "$(curl -s -o /dev/null -w '%{http_code}' "http://localhost/api/$service")" = 401 ] && break
    [ "$try" = 90 ] && { echo "$service doesn't answer"; docker compose ps; exit 1; }
    sleep 2
  done
  echo "$service answers"
done

cp trackit-*.service trackit-*.timer /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now trackit-backup.timer trackit-prices.timer trackit-check.timer
# Only TrackIt's earlier versions. "docker image prune -a" would also take the price worker, which runs only at night,
# when the login for fetching it again has expired.
docker images --format '{{.Repository}}:{{.Tag}}' | grep "^$IMAGES/" | grep -v ":$version\$" | xargs -r docker rmi > /dev/null 2>&1 || true
docker image prune -f > /dev/null
echo "Version $version runs"
