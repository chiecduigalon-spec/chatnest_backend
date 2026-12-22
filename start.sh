#!/bin/sh
set -e

java -jar /app/app.jar --server.port=8080 &

sleep 5
export PROXY_PORT="${PORT:-10000}"
export BACKENDS="127.0.0.1:8080"

exec java -cp /app/classes com.chatnest.proxy.ProxyServer