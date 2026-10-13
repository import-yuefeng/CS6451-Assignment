#!/bin/sh
# Build the frontend and publish it to https://car.tomzhu.org (Caddy on the R4S, files in /srv/car).
#
#   sh scripts/deploy.sh live   # talks to the real backend: Caddy proxies /api to the Spring Boot app
#   sh scripts/deploy.sh demo   # mock backend baked in (MSW), no server needed
set -e
cd "$(dirname "$0")/.."

case "$1" in
  live) VITE_USE_MOCKS=false npm run build ;;
  demo) VITE_USE_MOCKS=true npm run build ;;
  *) echo "usage: $0 live|demo" >&2; exit 2 ;;
esac

# R4S has no rsync. Unpack into a fresh dir, then swap it in.
tar -C dist -cz . | ssh root@192.168.178.185 sh -c "'rm -rf /srv/car.new && mkdir -p /srv/car.new && tar -xz -C /srv/car.new && rm -rf /srv/car && mv /srv/car.new /srv/car'"
echo "Deployed ($1): https://car.tomzhu.org"
