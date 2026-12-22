#!/usr/bin/env bash
# Gives everything of one user to another, on your own machine: for example the first test user's data to your login.
#   scripts/give-data.sh <from user id> <to user id>
# Stop the services first. Copies of the databases are saved before anything changes.
# PREFIX is for trying it on other containers than the ones from docker-compose.yml.
set -euo pipefail

uuid='^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
from=${1:-}; to=${2:-}
if [[ ! $from =~ $uuid || ! $to =~ $uuid || $from == "$to" ]]; then
  echo "Usage: scripts/give-data.sh <from user id> <to user id>" >&2
  exit 1
fi

databases=("investment investmentdb" "bank-account bankaccountdb" "social socialdb")
container() { echo "${PREFIX:-trackit}-$1-postgres"; }
backup=${BACKUP:-$HOME/trackit-backups/$(date +%Y-%m-%d_%H-%M-%S)}
umask 077
mkdir -p "$backup"

for each in "${databases[@]}"; do
  read -r service database <<<"$each"
  docker exec "$(container "$service")" pg_dump -U trackit -Fc "$database" > "$backup/$database.dump"
done
echo "Copies are in $backup"

for each in "${databases[@]}"; do
  read -r service database <<<"$each"
  echo "$service:"
  # Every column with an id is looked through, so that a new table is covered by itself. Foreign keys are checked
  # by nobody meanwhile, because a profile and what refers to it change one after another. One database is one
  # transaction: it changes completely or not at all.
  docker exec -i "$(container "$service")" psql -q -v ON_ERROR_STOP=1 -U trackit -d "$database" <<SQL 2>&1 | sed 's/^NOTICE: */  /'
BEGIN;
SET LOCAL session_replication_role = replica;
DO \$\$
DECLARE place record; changed bigint; taken bigint;
BEGIN
  FOR place IN
    SELECT c.table_name, c.column_name FROM information_schema.columns c
    JOIN information_schema.tables t USING (table_schema, table_name)
    WHERE c.table_schema = 'public' AND c.data_type = 'uuid' AND t.table_type = 'BASE TABLE'
    ORDER BY 1, 2
  LOOP
    EXECUTE format('SELECT count(*) FROM %I WHERE %I = \$1', place.table_name, place.column_name) INTO taken USING '$to'::uuid;
    IF taken > 0 THEN
      RAISE EXCEPTION 'The other user already has data in %. Nothing was changed here.', place.table_name;
    END IF;
    EXECUTE format('UPDATE %I SET %I = \$1 WHERE %I = \$2', place.table_name, place.column_name, place.column_name)
      USING '$to'::uuid, '$from'::uuid;
    GET DIAGNOSTICS changed = ROW_COUNT;
    IF changed > 0 THEN RAISE NOTICE '%.%: %', place.table_name, place.column_name, changed; END IF;
  END LOOP;
END \$\$;
COMMIT;
SQL
done
echo "Done. Analytics has only copies: call POST /api/analytics/sync as the new user."
