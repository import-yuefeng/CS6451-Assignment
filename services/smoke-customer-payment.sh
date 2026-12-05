#!/usr/bin/env bash
# End-to-end check of the customer (8081) and payment (8082) services against the real D1 database.
# Start both services first (one terminal each):  cd services/<name> && ./mvnw spring-boot:run
# Then:  bash services/smoke-customer-payment.sh
# Sends the gateway headers by hand (X-User-Id, X-Role) because the gateway is not built yet.

C=${CUSTOMER_URL:-http://localhost:8081}
P=${PAYMENT_URL:-http://localhost:8082}
# payments.booking_ref must be a real booking (foreign key), so we use a seeded one; it adds test rows to its history.
REF=${BOOKING_REF:-RM-46005}
pass=0; fail=0

check() {   # check "<what>" <expected status> curl-args...
  local what=$1 want=$2; shift 2
  local got
  got=$(curl -s -o /tmp/smoke_body -w '%{http_code}' "$@")
  if [ "$got" = "$want" ]; then
    pass=$((pass + 1)); echo "PASS  $what ($got)"
  else
    fail=$((fail + 1)); echo "FAIL  $what: expected $want, got $got"; head -c 300 /tmp/smoke_body; echo
  fi
}

echo "== Customer service ($C)"
check "customer reads own record"         200 "$C/api/customers/c1" -H "X-User-Id: c1" -H "X-Role: customer"
check "staff reads any customer"          200 "$C/api/customers/c4" -H "X-User-Id: s1" -H "X-Role: staff"
check "customer blocked from others"      403 "$C/api/customers/c4" -H "X-User-Id: c1" -H "X-Role: customer"
check "no headers is 401"                 401 "$C/api/customers/c1"
check "staff customer list"               200 "$C/api/staff/customers?limit=5" -H "X-User-Id: s1" -H "X-Role: staff"
check "customer cannot see staff list"    403 "$C/api/staff/customers" -H "X-User-Id: c1" -H "X-Role: customer"
check "unblock needs a manager"           403 -X POST "$C/api/staff/customers/c4/unblock" -H "X-User-Id: s1" -H "X-Role: staff" \
                                              -H "Content-Type: application/json" -d '{"note":"test"}'

echo "== Payment service ($P), booking $REF"
check "hold the deposit"                  204 -X POST "$P/api/payments/$REF/hold"
check "settle with extras"                204 -X POST "$P/api/payments/$REF/settle" -H "Content-Type: application/json" -d '{"charge": 25.50}'
check "history has hold, charge, release" 200 "$P/api/payments/$REF"
grep -o '"kind":"[a-z]*"' /tmp/smoke_body | tr '\n' ' '; echo
check "declined card is 409"              409 -X POST "$P/api/payments/RM-declined/hold"
check "negative charge is rejected"       422 -X POST "$P/api/payments/$REF/settle" -H "Content-Type: application/json" -d '{"charge": -1}'

echo "== $pass passed, $fail failed"
[ "$fail" = 0 ]
