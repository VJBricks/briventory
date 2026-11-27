#!/bin/sh
# Loads the schema of Briventory into a new database: the latest full file (<MAJOR>.<MINOR>.<PATCH>.sql) of
# BRIVENTORY_SCHEMA_DIR (conf/database, mounted on /briventory/database by default), never the patch files, which
# upgrade existing databases and are applied by hand.
#
# Run by the entrypoint of the image postgres (/docker-entrypoint-initdb.d, first start only), which either executes
# or sources it, and by the job test of the CI. psql reaches the database of POSTGRES_DB as POSTGRES_USER; PGHOST and
# PGPASSWORD, when set, give a remote server.
set -e

briventory_schema_dir="${BRIVENTORY_SCHEMA_DIR:-/briventory/database}"
briventory_schema=$(ls "$briventory_schema_dir" \
  | grep -E '^[0-9]+\.[0-9]+\.[0-9]+\.sql$' \
  | sort -t . -k 1,1n -k 2,2n -k 3,3n \
  | tail -n 1)

if [ -z "$briventory_schema" ]; then
  echo "No full schema file in $briventory_schema_dir" >&2
  exit 1
fi

echo "Loading the schema $briventory_schema_dir/$briventory_schema"
psql -v ON_ERROR_STOP=1 -q --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -f "$briventory_schema_dir/$briventory_schema"
