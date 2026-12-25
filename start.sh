#!/bin/bash
set -e

# 1. Chạy Spring Boot backend ở cổng 8080 (chạy nền)
java -jar /app/app.jar --server.port=8080 &

# 2. Chờ cho tới khi cổng 8080 thực sự sẵn sàng (tối đa ~90 giây)
echo "Waiting for Spring Boot on 127.0.0.1:8080..."
for i in $(seq 1 90); do
  if (echo > /dev/tcp/127.0.0.1/8080) 2>/dev/null; then
    echo "Spring Boot is UP!"
    break
  fi
  sleep 1
done

# 3. Chạy ProxyServer ở cổng do Render cấp ($PORT)
export PROXY_PORT="${PORT:-10000}"
export BACKENDS="127.0.0.1:8080"

exec java -cp /app/classes com.chatnest.proxy.ProxyServer