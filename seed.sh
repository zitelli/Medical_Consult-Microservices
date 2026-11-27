#!/usr/bin/env bash
set -euo pipefail

USER_API=http://localhost:8081
CONSULT_API=http://localhost:8082

echo "→ Creating users (skips duplicates by email)…"
CODE=$(curl -s -o /tmp/seed_users.json -w '%{http_code}' \
  -X POST "$USER_API/api/seed/users" \
  -H 'Content-Type: application/json' \
  -d @- <<'JSON'
{"users":[
 {"name":"Dr. Ana Silva","email":"ana.silva@clinic.com","role":"DOCTOR"},
 {"name":"Dr. Bruno Lima","email":"bruno.lima@clinic.com","role":"DOCTOR"},
 {"name":"Dr. Carla Souza","email":"carla.souza@clinic.com","role":"DOCTOR"},
 {"name":"João Costa","email":"joao@mail.com","role":"PATIENT"},
 {"name":"Maria Oliveira","email":"maria@mail.com","role":"PATIENT"},
 {"name":"Pedro Santos","email":"pedro@mail.com","role":"PATIENT"},
 {"name":"Luiza Ferreira","email":"luiza@mail.com","role":"PATIENT"},
 {"name":"Rafael Almeida","email":"rafael@mail.com","role":"PATIENT"}
]}
JSON
)
if [ "$CODE" != "201" ] && [ "$CODE" != "200" ]; then
  echo "✗ User seed failed (HTTP $CODE):"
  cat /tmp/seed_users.json | python3 -m json.tool 2>/dev/null || cat /tmp/seed_users.json
  exit 1
fi
echo "  HTTP $CODE"

echo "→ Resolving user IDs by email…"
uid() {
  curl -s "$USER_API/api/users" | python3 -c "
import sys, json
email = '$1'
for u in json.load(sys.stdin):
    if u['email'] == email:
        print(u['id']); break
"
}

DOC1=$(uid ana.silva@clinic.com)
DOC2=$(uid bruno.lima@clinic.com)
DOC3=$(uid carla.souza@clinic.com)
PAT1=$(uid joao@mail.com)
PAT2=$(uid maria@mail.com)
PAT3=$(uid pedro@mail.com)
PAT4=$(uid luiza@mail.com)
PAT5=$(uid rafael@mail.com)

echo "  doctors : $DOC1 $DOC2 $DOC3"
echo "  patients: $PAT1 $PAT2 $PAT3 $PAT4 $PAT5"

if [ -z "${DOC1:-}" ] || [ -z "${PAT1:-}" ]; then
  echo "✗ Could not resolve IDs. Is user-service running on 8081?" >&2
  exit 1
fi

echo "→ Creating consultations…"
CODE=$(curl -s -o /tmp/seed_consult.json -w '%{http_code}' \
  -X POST "$CONSULT_API/api/seed/consultations" \
  -H 'Content-Type: application/json' \
  -d @- <<JSON
{"consultations":[
 {"patientId":$PAT1,"doctorId":$DOC1,"scheduledAt":"2026-12-01T09:00:00","reason":"Checkup anual"},
 {"patientId":$PAT2,"doctorId":$DOC1,"scheduledAt":"2026-12-01T10:30:00","reason":"Dor de cabeça"},
 {"patientId":$PAT3,"doctorId":$DOC2,"scheduledAt":"2026-12-02T14:00:00","reason":"Alergia"},
 {"patientId":$PAT4,"doctorId":$DOC2,"scheduledAt":"2026-12-03T08:15:00","reason":"Febre"},
 {"patientId":$PAT5,"doctorId":$DOC3,"scheduledAt":"2026-12-04T16:45:00","reason":"Exame de rotina"},
 {"patientId":$PAT1,"doctorId":$DOC3,"scheduledAt":"2026-12-05T11:00:00","reason":"Retorno"},
 {"patientId":$PAT2,"doctorId":$DOC2,"scheduledAt":"2026-12-06T13:30:00","reason":"Pressão alta"},
 {"patientId":$PAT3,"doctorId":$DOC1,"scheduledAt":"2026-12-07T15:00:00","reason":"Dor nas costas"}
]}
JSON
)
if [ "$CODE" != "201" ] && [ "$CODE" != "200" ]; then
  echo "✗ Consultation seed failed (HTTP $CODE):"
  cat /tmp/seed_consult.json | python3 -m json.tool 2>/dev/null || cat /tmp/seed_consult.json
  exit 1
fi
echo "  HTTP $CODE"

echo "→ Varying statuses…"
IDS=$(curl -s "$CONSULT_API/api/consultations" | python3 -c "
import sys, json
rows = sorted(json.load(sys.stdin), key=lambda r: r['id'], reverse=True)[:8]
print(' '.join(str(r['id']) for r in rows[::-1]))
")
i=0
for id in $IDS; do
  case $i in
    0|1) st=COMPLETED ;;
    2|4) st=IN_PROGRESS ;;
    3)   st=CANCELLED ;;
    *)   st=SCHEDULED ;;
  esac
  curl -s -X PATCH "$CONSULT_API/api/consultations/$id/status/$st" >/dev/null
  i=$((i+1))
done

echo "✔ Done. $i consultations updated. Refresh http://localhost:5173"