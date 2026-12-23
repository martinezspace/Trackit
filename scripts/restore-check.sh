#!/usr/bin/env bash
# Tries whether the newest backup from the live server can really be used: puts it into an empty database on this
# computer, counts what's in it, and removes it again. Needs `aws login` and Docker.
set -euo pipefail
cd "$(dirname "$0")/.."
export AWS_PAGER="" AWS_DEFAULT_REGION=eu-north-1

bucket=$(terraform -chdir=infra/live output -json buckets | jq -r .backups)
newest=$(aws s3api list-objects-v2 --bucket "$bucket" --query 'Contents[].Key' --output text | tr '\t' '\n' | cut -d/ -f1 | sort -u | tail -1)
echo "Newest backup: $newest (UTC)"

umask 077
folder=$(mktemp -d)
container=trackit-restore-check
trap 'docker rm -fv $container > /dev/null 2>&1 || true; rm -rf "$folder"' EXIT
aws s3 cp --only-show-errors --recursive "s3://$bucket/$newest" "$folder"
docker run -d --name $container -e POSTGRES_USER=trackit -e POSTGRES_PASSWORD=only-for-a-minute postgres:16-alpine > /dev/null
# Over the network, because the first start answers on the socket before it's done
until docker exec $container pg_isready -q -h 127.0.0.1 -U trackit; do sleep 1; done

for database in investmentdb:transactions bankaccountdb:transactions socialdb:profiles; do
  name=${database%%:*}
  table=${database##*:}
  docker exec $container createdb -U trackit "$name"
  docker exec -i $container pg_restore -U trackit -d "$name" --exit-on-error < "$folder/$name.dump"
  echo "$name: $(docker exec $container psql -U trackit -d "$name" -Atc "SELECT count(*) FROM $table") $table"
done
echo "The backup works"
