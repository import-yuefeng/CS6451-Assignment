#!/usr/bin/env bash
# Start, stop and check the whole microservice version of Roam with one command.
#
#   bash services/run-all.sh setup-booking   once: check out Snehal's booking service next to this repository
#   bash services/run-all.sh start           start every service in the background (and the frontend), wait until up
#   bash services/run-all.sh status          which ports answer
#   bash services/run-all.sh logs gateway    follow one service's log (Ctrl+C to stop following)
#   bash services/run-all.sh stop            stop everything
#
# Logs and process ids go to services/.run/ (not committed). Each service gets backend/.env copied in if it has none.
# A service whose folder does not exist (fleet, or booking before setup-booking) is skipped; the gateway then answers
# 503 for its paths.

set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
RUN="$ROOT/services/.run"
BOOKING_DIR=${BOOKING_DIR:-"$ROOT/../booking-snehal/services/booking-service"}
BOOKING_FIX="$ROOT/../booking-RemoteConfig-fix.diff"

# name|folder|port, in start order. The gateway goes last only so its log is the last one you see.
SERVICES=(
  "customer|$ROOT/services/customer-service|8081"
  "payment|$ROOT/services/payment-service|8082"
  "pricing|$ROOT/services/pricing-service|8083"
  "fleet|$ROOT/services/fleet-service|8084"
  "booking|$BOOKING_DIR|8085"
  "gateway|$ROOT/services/gateway|8080"
)
FRONTEND_PORT=5173

listening() { lsof -tiTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; }

start() {
  mkdir -p "$RUN"
  if listening 8080 && [ ! -f "$RUN/gateway.pid" ]; then
    echo "Port 8080 is already taken (the monolith?). Stop it first."; exit 1
  fi
  for entry in "${SERVICES[@]}"; do
    IFS='|' read -r name dir port <<<"$entry"
    if [ ! -d "$dir" ]; then
      echo "skip  $name: no folder $dir"; continue
    fi
    if listening "$port"; then
      echo "skip  $name: port $port already in use"; continue
    fi
    [ -f "$dir/.env" ] || cp "$ROOT/backend/.env" "$dir/.env"
    # exec: the background process is Maven itself, with no shell left holding this terminal's output open
    (cd "$dir" && exec nohup ./mvnw -q spring-boot:run) </dev/null >"$RUN/$name.log" 2>&1 &
    echo $! >"$RUN/$name.pid"
    echo "start $name on $port (log: services/.run/$name.log)"
  done
  if [ -d "$ROOT/frontend/node_modules" ] && ! listening $FRONTEND_PORT; then
    (cd "$ROOT/frontend" && exec nohup npm run dev) </dev/null >"$RUN/frontend.log" 2>&1 &
    echo $! >"$RUN/frontend.pid"
    echo "start frontend on $FRONTEND_PORT (log: services/.run/frontend.log)"
  fi

  echo "waiting for the services to come up..."
  for _ in $(seq 1 120); do
    pending=0
    for entry in "${SERVICES[@]}"; do
      IFS='|' read -r name dir port <<<"$entry"
      [ -f "$RUN/$name.pid" ] || continue
      if ! listening "$port"; then
        if grep -q "APPLICATION FAILED TO START\|BUILD FAILURE" "$RUN/$name.log" 2>/dev/null; then
          echo "FAILED $name, see services/.run/$name.log:"; grep -A6 "APPLICATION FAILED\|ERROR" "$RUN/$name.log" | head -12
          rm -f "$RUN/$name.pid"
        else
          pending=1
        fi
      fi
    done
    [ $pending = 0 ] && break
    sleep 1
  done
  status
  echo
  echo "Open http://localhost:$FRONTEND_PORT  (demo password: roam-demo, e.g. jordan@roam.test / ana@roam.test)"
  echo "Check the back end:  bash services/smoke-gateway.sh"
}

stop() {
  for entry in "${SERVICES[@]}"; do
    IFS='|' read -r name dir port <<<"$entry"
    stop_one "$name" "$port"
  done
  stop_one frontend $FRONTEND_PORT
}

# Maven starts the app in a second Java process, so stop by port as well as by the saved process id.
stop_one() {
  local name=$1 port=$2 pids
  pids=$(lsof -tiTCP:"$port" -sTCP:LISTEN 2>/dev/null)
  [ -f "$RUN/$name.pid" ] && pids="$pids $(cat "$RUN/$name.pid")"
  if [ -n "${pids// /}" ]; then
    kill $pids 2>/dev/null
    echo "stop  $name"
  fi
  rm -f "$RUN/$name.pid"
}

status() {
  for entry in "${SERVICES[@]}" "frontend|$ROOT/frontend|$FRONTEND_PORT"; do
    IFS='|' read -r name dir port <<<"$entry"
    if listening "$port"; then printf "  up    %-9s :%s\n" "$name" "$port"
    else printf "  down  %-9s :%s\n" "$name" "$port"; fi
  done
}

logs() {
  local f="$RUN/${1:-gateway}.log"
  [ -f "$f" ] || { echo "No log $f"; exit 1; }
  tail -f "$f"
}

# Snehal's booking service lives on another branch: check it out next to this repository (../booking-snehal) and
# apply the date-format fix to its RemoteConfig unless the branch already has it.
setup_booking() {
  local wt="$ROOT/../booking-snehal"
  git -C "$ROOT" fetch -q origin snehal/part2-booking || exit 1
  if [ -d "$wt" ]; then
    echo "$wt exists; updating it to origin/snehal/part2-booking"
    git -C "$wt" stash -q 2>/dev/null
    git -C "$wt" checkout -q --detach origin/snehal/part2-booking || exit 1
  else
    git -C "$ROOT" worktree add -q --detach "$wt" origin/snehal/part2-booking || exit 1
  fi
  local config="$wt/services/booking-service/src/main/java/org/roam/rental/booking/RemoteConfig.java"
  if grep -q JacksonJsonHttpMessageConverter "$config"; then
    echo "booking already has the date-format fix"
  elif [ -f "$BOOKING_FIX" ]; then
    git -C "$wt" apply "$BOOKING_FIX" && echo "applied the date-format fix ($BOOKING_FIX)"
  else
    echo "WARNING: $BOOKING_FIX not found; reservations will fail with 422 until RemoteConfig is fixed"
  fi
  echo "booking service ready in $wt/services/booking-service"
}

case "${1:-}" in
  start) start ;;
  stop) stop ;;
  restart) stop; sleep 2; start ;;
  status) status ;;
  logs) logs "${2:-gateway}" ;;
  setup-booking) setup_booking ;;
  *) sed -n '2,13p' "$0"; exit 1 ;;
esac
