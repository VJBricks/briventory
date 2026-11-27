#!/bin/sh
# Starts Briventory in its container (docker/Dockerfile).
#
# On the first start, it writes the production configuration: the application configuration, with a secret key of
# its own (BRIVENTORY_SECRET_KEY when given, a random one otherwise) and the proxies of the container network. A
# configuration mounted on /app/production.conf is kept as it is.

CONF_FILE="/app/production.conf"

if [ ! -f "$CONF_FILE" ] || [ ! -s "$CONF_FILE" ]; then
  SECRET_KEY="${BRIVENTORY_SECRET_KEY:-$(head -c 64 /dev/urandom | base64 | tr -d '\n')}"
  cat > "$CONF_FILE" <<EOF
include "application"

play.http.secret.key="$SECRET_KEY"

play.http.forwarded.trustedProxies = ["::1", "127.0.0.1", "$(hostname -i | awk '{ print $1 }')/16"]
EOF
fi

# exec: the JVM replaces this shell as PID 1, so that it receives the SIGTERM of "docker stop" and runs the stop hooks
# of the application. The PID file is useless in a container, and would prevent a restart if it were left behind.
exec /app/bin/briventory -Dconfig.file="$CONF_FILE" -Dpidfile.path=/dev/null -Djava.awt.headless=true
