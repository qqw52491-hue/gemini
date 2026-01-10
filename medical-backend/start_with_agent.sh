#!/bin/bash

# 1. Kill old process if running
echo "Stopping existing medical-backend..."
pkill -f "medical-backend" || true

# 2. Run with SkyWalking Agent
echo "Starting Medical Backend with SkyWalking Agent..."
java -javaagent:./skywalking-agent/skywalking-agent.jar \
     -Dskywalking.agent.service_name=medical-backend \
     -Dskywalking.collector.backend_service=127.0.0.1:11800 \
     -Dserver.port=8081 \
     -Dskywalking.logging.output=CONSOLE \
     -Dorg.apache.skywalking.apm.dependencies.net.bytebuddy.experimental=true \
     -jar target/backend-0.0.1-SNAPSHOT.jar
