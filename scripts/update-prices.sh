#!/usr/bin/env bash
# Fetches the newest prices on the live server now, instead of waiting for the night. Needs `aws login`.
# Instruments checked in the last 20 hours are left out, and EODHD's free plan allows 20 requests a day.
set -euo pipefail
cd "$(dirname "$0")/.."
export AWS_PAGER="" AWS_DEFAULT_REGION=eu-north-1

server=$(terraform -chdir=infra/live output -raw server_id)
id=$(aws ssm send-command --instance-ids "$server" --document-name AWS-RunShellScript \
  --parameters '{"commands":["start=$(date +%s); systemctl start trackit-prices.service; result=$?; journalctl -u trackit-prices --since @$start -o cat | grep -E \"prices$|updated,|unknown|rror|ailed|denied|limit\"; exit $result"]}' \
  --query Command.CommandId --output text)
echo "Fetching prices..."
while :; do
  sleep 3
  status=$(aws ssm get-command-invocation --command-id "$id" --instance-id "$server" --query Status --output text 2> /dev/null || echo Pending)
  case $status in Pending | InProgress | Delayed) ;; *) break ;; esac
done
aws ssm get-command-invocation --command-id "$id" --instance-id "$server" --query StandardOutputContent --output text
[ "$status" = Success ] || { echo "It didn't finish: $status" >&2; exit 1; }
