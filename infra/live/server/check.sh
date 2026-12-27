#!/bin/bash
# Runs every 5 minutes and tells AWS whether TrackIt works: 1 when something is fine, 0 when it isn't.
# infra/live/alerts.tf emails about it, also when this stops reporting. Prints only what's wrong.
set -uo pipefail
cd /opt/trackit
. ./.env

# The way a browser gets here, through CloudFront. 401 means a service runs and wants a login.
site() {
  local path
  [ "$(answer /)" = 200 ] || return 1
  for path in investments/api/investment-accounts banking/api/bank-accounts social/api/profile; do
    [ "$(answer "/api/$path")" = 401 ] || return 1
  done
}
answer() { curl -s -m 15 -o /dev/null -w '%{http_code}' "$ADDRESS$1"; }

# Both run once a day and leave a file here when they worked
backup() { recent backup; }
prices() { recent prices; }
recent() { [ -n "$(find "done/$1" -mmin -1560 2> /dev/null)" ]; }

# Banks are asked every 6 hours. A consent that ended isn't counted, because only its owner can renew it.
banks() {
  local late
  late=$(docker compose exec -T postgres psql -U trackit -d bankaccountdb -Atc "select count(*) from bank_connections
    where status in ('ACTIVE', 'ERROR')
      and coalesce(last_synced_at, created_at) < (now() at time zone 'utc') - interval '26 hours'") && [ "$late" = 0 ]
}

disk() {
  local used
  for used in $(df --output=pcent / /data | tail -n +2 | tr -d ' %'); do
    [ "$used" -lt 85 ] || return 1
  done
}

data=()
for name in Site Backup Prices Banks Disk; do
  if ${name,,}; then value=1; else value=0; echo "$name isn't fine"; fi
  data+=("MetricName=$name,Value=$value")
done
aws cloudwatch put-metric-data --region eu-north-1 --namespace TrackIt --metric-data "${data[@]}"
