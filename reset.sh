#!/usr/bin/env bash
set -euo pipefail

docker exec -it med-postgres psql -U meduser -d consultationdb \
  -c "TRUNCATE TABLE consultations RESTART IDENTITY CASCADE;"
docker exec -it med-postgres psql -U meduser -d userdb \
  -c "TRUNCATE TABLE users RESTART IDENTITY CASCADE;"

echo "✔ Tables cleared. Run ./seed.sh to repopulate."
