#!/bin/sh
# Build the frontend and publish it to https://car.tomzhu.org (Caddy on the R4S, files in /srv/car).
# Caddy proxies /api to the Spring Boot app.
set -e
cd "$(dirname "$0")/.."

npm run build

# R4S has no rsync. Unpack into a fresh dir, then swap it in.
tar -C dist -cz . | ssh root@192.168.178.185 sh -c "'rm -rf /srv/car.new && mkdir -p /srv/car.new && tar -xz -C /srv/car.new && rm -rf /srv/car && mv /srv/car.new /srv/car'"
echo "Deployed: https://car.tomzhu.org"
