#!/bin/bash
# A copy of every database in S3, kept for 30 days. scripts/restore-check.sh tries whether they can be used.
set -euo pipefail
cd /opt/trackit
. ./.env
umask 077
folder=$(mktemp -d)
trap 'rm -rf "$folder"' EXIT
name=$(date -u +%Y-%m-%d_%H-%M)
for database in investmentdb bankaccountdb socialdb; do
  docker compose exec -T postgres pg_dump -U trackit -Fc "$database" > "$folder/$database.dump"
  aws s3 cp --only-show-errors --region eu-north-1 "$folder/$database.dump" "s3://$BACKUPS_BUCKET/$name/$database.dump"
done
mkdir -p done && touch done/backup # check.sh looks at it
echo "Saved $name"
