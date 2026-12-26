#!/usr/bin/env bash
# Day 3 smoke test. Backend must be running on :8080 (restart it so Flyway applies V4).
# Needs GNU date (Git Bash or WSL on Windows).
B=http://localhost:8080
H='Content-Type: application/json'
tok()   { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }
fid()   { sed -n 's/^{"id":\([0-9]*\).*/\1/p'; }
fstat() { sed -n 's/.*"status":"\([A-Z_]*\)".*/\1/p'; }
code()  { curl -s -o /dev/null -w "%{http_code}" "$@"; }
show()  { printf "%-58s expect %-10s got %s\n" "$1" "$2" "$3"; }

N=$RANDOM
VALID=$(date -u -d "+30 days" +%Y-%m-%dT%H:%M:%SZ)
SOON=$(date -u -d "+1 day" +%Y-%m-%dT%H:%M:%SZ)
VISIT=$(date -u -d "+7 days" +%Y-%m-%dT%H:%M:%SZ)
reg()   { curl -s -X POST $B/api/auth/register -H "$H" -d "{\"fullName\":\"$1\",\"email\":\"$2\",\"password\":\"Password123\",\"role\":\"$3\"}" | tok; }
dealer_profile() { # token, gst-suffix
  curl -s -X POST $B/api/dealer/profile -H "$H" -H "Authorization: Bearer $1" \
   -d "{\"dealershipName\":\"Motors $2\",\"contactPerson\":\"Sales\",\"phone\":\"9$(printf '%09d' $RANDOM)\",\"email\":\"s$2@test.com\",\"gstNumber\":\"07ABCDE$(printf '%04d' $(( (N + $2) % 10000 )))F1Z5\",\"address\":\"1 Mall Road\",\"city\":\"Delhi\",\"brandIds\":[1]}" | fid; }
quote_body() { # discount amount, ex-showroom, validUntil
  echo "{\"validUntil\":\"$3\",\"items\":[{\"itemType\":\"EX_SHOWROOM\",\"label\":\"Ex-showroom\",\"amount\":$2},{\"itemType\":\"REGISTRATION\",\"label\":\"RTO\",\"amount\":110000},{\"itemType\":\"INSURANCE\",\"label\":\"Comprehensive\",\"amount\":55000},{\"itemType\":\"ACCESSORY\",\"label\":\"Mats\",\"amount\":15000},{\"itemType\":\"DEALER_DISCOUNT\",\"label\":\"Group discount\",\"amount\":$1}]}"; }

ADMIN=$(curl -s -X POST $B/api/auth/login -H "$H" -d '{"email":"admin@groupbuy.local","password":"Admin@12345"}' | tok)
D1=$(reg "Dealer A" "da$N@test.com" DEALER); D2=$(reg "Dealer B" "db$N@test.com" DEALER)
C1=$(reg "Cust One" "c1_$N@test.com" CUSTOMER); C2=$(reg "Cust Two" "c2_$N@test.com" CUSTOMER); C3=$(reg "Cust Three" "c3_$N@test.com" CUSTOMER)

echo "== setup: two approved Delhi/Hyundai dealers, one OPEN_FOR_QUOTES group =="
DID1=$(dealer_profile $D1 1); DID2=$(dealer_profile $D2 2)
curl -s -o /dev/null -X POST $B/api/admin/dealers/$DID1/approve -H "Authorization: Bearer $ADMIN"
curl -s -o /dev/null -X POST $B/api/admin/dealers/$DID2/approve -H "Authorization: Bearer $ADMIN"
GB="{\"variantId\":1,\"city\":\"Delhi\",\"purchaseTimeline\":\"FLEXIBLE\",\"minSize\":2}"
GID=$(curl -s -X POST $B/api/customer/groups -H "$H" -H "Authorization: Bearer $C1" -d "$GB" | fid)
GST=$(curl -s -X POST $B/api/customer/groups -H "$H" -H "Authorization: Bearer $C2" -d "$GB" | fstat)
show "group is open for quotes" OPEN_FOR_QUOTES "$GST"

echo "== dealer side =="
show "dealer A sees the opportunity" 200 "$(code $B/api/dealer/opportunities -H "Authorization: Bearer $D1")"
show "customer cannot use dealer endpoints" 403 "$(code $B/api/dealer/opportunities -H "Authorization: Bearer $C1")"
R=$(curl -s -X POST $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D1" -d "$(quote_body 40000 1100000 $VALID)")
show "dealer A submits quote (total 1,240,000)" SUBMITTED "$(echo "$R" | fstat)"
show "dealer A submits twice" 409 "$(code -X POST $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D1" -d "$(quote_body 40000 1100000 $VALID)")"
show "inflated ex-showroom price rejected" 400 "$(code -X POST $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D2" -d "$(quote_body 40000 1500000 $VALID)")"
show "offer valid for too short a time rejected" 400 "$(code -X POST $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D2" -d "$(quote_body 40000 1100000 $SOON)")"
show "dealer B submits lower quote (total 1,210,000)" 201 "$(code -X POST $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D2" -d "$(quote_body 70000 1100000 $VALID)")"
show "dealer A revision 1" REVISED "$(curl -s -X PUT $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D1" -d "$(quote_body 45000 1100000 $VALID)" | fstat)"
show "dealer A revision 2" 200 "$(code -X PUT $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D1" -d "$(quote_body 50000 1100000 $VALID)")"
show "dealer A revision 3 hits the limit" 409 "$(code -X PUT $B/api/dealer/groups/$GID/quotation -H "$H" -H "Authorization: Bearer $D1" -d "$(quote_body 55000 1100000 $VALID)")"

echo "== customer comparison =="
CMP=$(curl -s $B/api/customer/groups/$GID/quotations -H "Authorization: Bearer $C1")
show "comparison best total (dealer B)" 1210000.00 "$(echo "$CMP" | sed -n 's/.*"bestTotal":\([0-9.]*\).*/\1/p')"
show "offer count" 2 "$(echo "$CMP" | sed -n 's/.*"offerCount":\([0-9]*\).*/\1/p')"
QID=$(echo "$CMP" | sed -n 's/.*"offers":\[{"rank":1,"quotationId":\([0-9]*\).*/\1/p')
show "non-member cannot see offers" 403 "$(code $B/api/customer/groups/$GID/quotations -H "Authorization: Bearer $C3")"
show "admin sees all quotations" 200 "$(code $B/api/admin/groups/$GID/quotations -H "Authorization: Bearer $ADMIN")"

echo "== visit requests =="
AB="{\"quotationId\":$QID,\"scheduledAt\":\"$VISIT\",\"testDrive\":true,\"shareContact\":true}"
R=$(curl -s -X POST $B/api/customer/appointments -H "$H" -H "Authorization: Bearer $C1" -d "$AB")
AID=$(echo "$R" | fid)
show "c1 requests a visit" REQUESTED "$(echo "$R" | fstat)"
show "c1 duplicate visit request" 409 "$(code -X POST $B/api/customer/appointments -H "$H" -H "Authorization: Bearer $C1" -d "$AB")"
show "non-member cannot book" 403 "$(code -X POST $B/api/customer/appointments -H "$H" -H "Authorization: Bearer $C3" -d "$AB")"
R2=$(curl -s -X POST $B/api/customer/appointments -H "$H" -H "Authorization: Bearer $C2" -d "{\"quotationId\":$QID,\"scheduledAt\":\"$VISIT\",\"testDrive\":false,\"shareContact\":false}")
AID2=$(echo "$R2" | fid)
DL=$(curl -s $B/api/dealer/appointments -H "Authorization: Bearer $D2")
show "dealer sees shared contact name" yes "$(echo "$DL" | grep -q 'Cust One' && echo yes || echo no)"
show "dealer does NOT see unshared contact" yes "$(echo "$DL" | grep -q 'Cust Two' && echo no || echo yes)"
show "dealer B confirms c1's visit" CONFIRMED "$(curl -s -X POST $B/api/dealer/appointments/$AID/confirm -H "Authorization: Bearer $D2" | fstat)"
show "dealer A cannot touch dealer B's visit" 404 "$(code -X POST $B/api/dealer/appointments/$AID/confirm -H "Authorization: Bearer $D1")"
show "c2 cancels own visit" CANCELLED "$(curl -s -X POST $B/api/customer/appointments/$AID2/cancel -H "Authorization: Bearer $C2" | fstat)"

echo "== withdraw =="
show "dealer A withdraws" WITHDRAWN "$(curl -s -X DELETE $B/api/dealer/groups/$GID/quotation -H "Authorization: Bearer $D1" | fstat)"
show "offer count drops to 1" 1 "$(curl -s $B/api/customer/groups/$GID/quotations -H "Authorization: Bearer $C1" | sed -n 's/.*"offerCount":\([0-9]*\).*/\1/p')"
echo
echo "Audit trail:"
echo "  docker exec -it groupbuy-postgres psql -U groupbuy -d groupbuy -c \"select action, entity_type, entity_id from audit_logs order by id desc limit 20;\""
