#!/usr/bin/env bash
# Day 1 smoke test. Run after the backend is up on :8080.  Requires curl only.
B=http://localhost:8080
j() { sed -n 's/.*"token":"\([^"]*\)".*/\1/p'; }

echo "== catalog (public) =="
curl -s $B/api/catalog/brands; echo
curl -s $B/api/catalog/models/1; echo

echo "== register customer + dealer =="
CUST=$(curl -s -X POST $B/api/auth/register -H 'Content-Type: application/json' \
  -d '{"fullName":"Test Customer","email":"cust@test.com","password":"Password123","role":"CUSTOMER"}' | j)
DEAL=$(curl -s -X POST $B/api/auth/register -H 'Content-Type: application/json' \
  -d '{"fullName":"Test Dealer","email":"dealer@test.com","password":"Password123","role":"DEALER"}' | j)
ADMIN=$(curl -s -X POST $B/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@groupbuy.local","password":"Admin@12345"}' | j)

echo "== /me (expect 200) =="
curl -s -o /dev/null -w "%{http_code}\n" $B/api/users/me -H "Authorization: Bearer $CUST"

echo "== role checks =="
echo -n "customer -> customer ping (200): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/customer/ping -H "Authorization: Bearer $CUST"
echo -n "customer -> admin ping    (403): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/admin/ping    -H "Authorization: Bearer $CUST"
echo -n "dealer   -> dealer ping   (200): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/dealer/ping   -H "Authorization: Bearer $DEAL"
echo -n "dealer   -> admin ping    (403): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/admin/ping    -H "Authorization: Bearer $DEAL"
echo -n "admin    -> admin ping    (200): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/admin/ping    -H "Authorization: Bearer $ADMIN"
echo -n "no token -> /me           (401): "; curl -s -o /dev/null -w "%{http_code}\n" $B/api/users/me
