#!/usr/bin/env bash
# Day 2 smoke test. Backend must be running on :8080 (restart it first so Flyway applies V3).
# Tip: for a quick deadline test start the backend with GROUPS_QUOTE_WINDOW_MINUTES=1 GROUPS_SCHEDULER_INTERVAL_MS=10000
B=http://localhost:8080
H='Content-Type: application/json'
tok()   { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }
fid()   { sed -n 's/^{"id":\([0-9]*\).*/\1/p'; }
fstat() { sed -n 's/.*"status":"\([A-Z_]*\)".*/\1/p'; }
code()  { curl -s -o /dev/null -w "%{http_code}" "$@"; }
show()  { printf "%-52s expect %-4s got %s\n" "$1" "$2" "$3"; }

N=$RANDOM
GST="07ABCDE$(printf '%04d' $((N % 10000)))F1Z5"
PHONE="9$(printf '%09d' $RANDOM)"

ADMIN=$(curl -s -X POST $B/api/auth/login -H "$H" -d '{"email":"admin@groupbuy.local","password":"Admin@12345"}' | tok)
DEALER=$(curl -s -X POST $B/api/auth/register -H "$H" -d "{\"fullName\":\"Dealer $N\",\"email\":\"dealer$N@test.com\",\"password\":\"Password123\",\"role\":\"DEALER\"}" | tok)
C1=$(curl -s -X POST $B/api/auth/register -H "$H" -d "{\"fullName\":\"Cust One\",\"email\":\"c1_$N@test.com\",\"password\":\"Password123\",\"role\":\"CUSTOMER\"}" | tok)
C2=$(curl -s -X POST $B/api/auth/register -H "$H" -d "{\"fullName\":\"Cust Two\",\"email\":\"c2_$N@test.com\",\"password\":\"Password123\",\"role\":\"CUSTOMER\"}" | tok)
C3=$(curl -s -X POST $B/api/auth/register -H "$H" -d "{\"fullName\":\"Cust Three\",\"email\":\"c3_$N@test.com\",\"password\":\"Password123\",\"role\":\"CUSTOMER\"}" | tok)

echo "== dealer registration and admin approval =="
DBODY="{\"dealershipName\":\"Test Motors $N\",\"contactPerson\":\"Sales Head\",\"phone\":\"$PHONE\",\"email\":\"sales$N@test.com\",\"gstNumber\":\"$GST\",\"address\":\"1 Mall Road\",\"city\":\"Delhi\",\"brandIds\":[1]}"
R=$(curl -s -X POST $B/api/dealer/profile -H "$H" -H "Authorization: Bearer $DEALER" -d "$DBODY")
DID=$(echo "$R" | fid)
show "dealer profile created, status PENDING" PENDING "$(echo "$R" | fstat)"
show "duplicate dealer profile" 409 "$(code -X POST $B/api/dealer/profile -H "$H" -H "Authorization: Bearer $DEALER" -d "$DBODY")"
show "bad GST rejected" 400 "$(code -X POST $B/api/dealer/profile -H "$H" -H "Authorization: Bearer $C1" -d '{}' )"
show "dealer cannot reach admin list" 403 "$(code $B/api/admin/dealers -H "Authorization: Bearer $DEALER")"
show "admin lists pending dealers" 200 "$(code "$B/api/admin/dealers?status=PENDING" -H "Authorization: Bearer $ADMIN")"
show "admin approves dealer -> APPROVED" APPROVED "$(curl -s -X POST $B/api/admin/dealers/$DID/approve -H "Authorization: Bearer $ADMIN" | fstat)"
show "approve again is illegal" 409 "$(code -X POST $B/api/admin/dealers/$DID/approve -H "Authorization: Bearer $ADMIN")"

echo "== group formation (variant 1 = first seeded variant, minSize 2) =="
GBODY='{"variantId":1,"city":"Delhi","purchaseTimeline":"WITHIN_30_DAYS","minSize":2}'
R=$(curl -s -X POST $B/api/customer/groups -H "$H" -H "Authorization: Bearer $C1" -d "$GBODY")
GID=$(echo "$R" | fid)
show "c1 creates group -> COLLECTING" COLLECTING "$(echo "$R" | fstat)"
show "c1 joins own group again" 409 "$(code -X POST $B/api/customer/groups/$GID/join -H "Authorization: Bearer $C1")"
R=$(curl -s -X POST $B/api/customer/groups -H "$H" -H "Authorization: Bearer $C2" -d "$GBODY")
show "c2 same request joins -> OPEN_FOR_QUOTES" OPEN_FOR_QUOTES "$(echo "$R" | fstat)"
show "same group id reused (no duplicate group)" "$GID" "$(echo "$R" | fid)"
show "c3 joins closed-to-new-members group" 409 "$(code -X POST $B/api/customer/groups/$GID/join -H "Authorization: Bearer $C3")"
show "public GET group" 200 "$(code $B/api/groups/$GID)"
show "public list groups" 200 "$(code "$B/api/groups?city=delhi")"
show "c1 my groups" 200 "$(code $B/api/customer/groups -H "Authorization: Bearer $C1")"
show "c2 leaves" 200 "$(code -X POST $B/api/customer/groups/$GID/leave -H "Authorization: Bearer $C2")"
show "c2 leaves twice" 409 "$(code -X POST $B/api/customer/groups/$GID/leave -H "Authorization: Bearer $C2")"
show "dealer cannot create customer group" 403 "$(code -X POST $B/api/customer/groups -H "$H" -H "Authorization: Bearer $DEALER" -d "$GBODY")"
show "no token on customer endpoint" 401 "$(code $B/api/customer/groups)"
echo
echo "Check the audit trail:"
echo "  docker exec -it groupbuy-postgres psql -U groupbuy -d groupbuy -c \"select action, entity_type, entity_id, actor_user_id from audit_logs order by id;\""
