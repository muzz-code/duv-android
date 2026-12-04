#!/usr/bin/env bash
# Makes the local DUV backend reachable for testers anywhere, and keeps it that way.
#
#   scripts/remote-backend.sh
#
# 1. Starts the backend (MySQL profile) if nothing answers on port 8080.
# 2. Opens a Cloudflare quick tunnel to it and writes the tunnel's address to the gist that debug builds read
#    (duvServerConfigUrl in ~/.gradle/gradle.properties), so installed test builds follow it without a new build.
# 3. Watches the tunnel: if Cloudflare drops it (it does after sleep or network changes), opens a new one and
#    updates the gist again. Keeps the Mac awake while running. Ctrl+C stops the tunnel (the backend keeps running).
#
# Needs: cloudflared (brew install cloudflared), gh signed in to the gist's owner, MySQL running.
set -euo pipefail

BACKEND_DIR="${DUV_BACKEND_DIR:-$HOME/IdeaProjects/duv-backend}"
PORT=8080
LOG_DIR="${TMPDIR:-/tmp}/duv-remote-backend"
mkdir -p "$LOG_DIR"

config_url=$(grep -E '^duvServerConfigUrl=' "$HOME/.gradle/gradle.properties" | cut -d= -f2- || true)
gist_id=$(sed -E 's#.*gist.githubusercontent.com/[^/]+/([0-9a-f]+)/.*#\1#' <<<"$config_url")
gist_file=$(basename "$config_url")
if [[ -z "$config_url" || "$gist_id" == "$config_url" ]]; then
  echo "duvServerConfigUrl is missing or not a raw gist URL in ~/.gradle/gradle.properties" >&2
  exit 1
fi

backend_up() { curl -s --max-time 3 "http://localhost:$PORT/actuator/health" | grep -q '"UP"'; }

if ! backend_up; then
  echo "Starting the backend from $BACKEND_DIR (log: $LOG_DIR/backend.log)…"
  (cd "$BACKEND_DIR" && SPRING_PROFILES_ACTIVE=mysql nohup ./mvnw -q spring-boot:run >"$LOG_DIR/backend.log" 2>&1 &)
  for _ in $(seq 1 120); do backend_up && break; sleep 2; done
  backend_up || { echo "The backend did not start; see $LOG_DIR/backend.log" >&2; exit 1; }
fi
echo "Backend is up on port $PORT."

# Keep the Mac from sleeping while this script runs (sleep is what usually kills the tunnel).
caffeinate -i -w $$ &

tunnel_pid=""
cleanup() { [[ -n "$tunnel_pid" ]] && kill "$tunnel_pid" 2>/dev/null || true; }
trap cleanup EXIT

# Writes the tunnel's address to the gist. Returns non-zero (instead of stopping the script) when GitHub can't be
# reached, e.g. while the Mac's network is down; the watch loop below tries again every minute.
published=""
publish() {
  local url="$1" tmp
  tmp=$(mktemp -d)
  printf '{\n  "apiBaseUrl": "%s/"\n}\n' "$url" >"$tmp/$gist_file"
  if gh gist edit "$gist_id" -f "$gist_file" "$tmp/$gist_file" >/dev/null 2>"$tmp/error"; then
    published="$url"
    echo "$(date '+%H:%M') Testers now reach the backend at $url (gist updated)."
  else
    echo "$(date '+%H:%M') Couldn't update the gist yet ($(head -c 200 "$tmp/error")); trying again in a minute." >&2
  fi
  rm -rf "$tmp"
}

# A quick tunnel is healthy while its address answers. Checked through Cloudflare's DNS, since this Mac's own DNS
# can take minutes to see a brand-new hostname.
tunnel_up() {
  local host="${1#https://}" ip
  ip=$(dig +short "$host" @1.1.1.1 | head -1)
  [[ -n "$ip" ]] && curl -s --max-time 10 --resolve "$host:443:$ip" "$1/actuator/health" | grep -q '"UP"'
}

while true; do
  log="$LOG_DIR/tunnel-$(date +%s).log"
  cloudflared tunnel --no-autoupdate --url "http://localhost:$PORT" >"$log" 2>&1 &
  tunnel_pid=$!
  url=""
  for _ in $(seq 1 60); do
    # Not api.trycloudflare.com: that's Cloudflare's own service, named in cloudflared's error messages.
    url=$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$log" | grep -v '^https://api\.' | head -1 || true)
    [[ -n "$url" ]] && break
    sleep 1
  done
  if [[ -z "$url" ]]; then
    echo "No tunnel address yet; retrying (log: $log)" >&2
    kill "$tunnel_pid" 2>/dev/null || true
    sleep 10
    continue
  fi
  for _ in $(seq 1 30); do tunnel_up "$url" && break; sleep 2; done
  publish "$url" || true

  # Watch it; three failed checks in a row (about 3 minutes) means Cloudflare has dropped it.
  failures=0
  while kill -0 "$tunnel_pid" 2>/dev/null && (( failures < 3 )); do
    sleep 60
    if tunnel_up "$url"; then failures=0; else failures=$((failures + 1)); fi
    [[ "$published" == "$url" ]] || publish "$url" || true
  done
  echo "$(date '+%H:%M') The tunnel stopped working; opening a new one…"
  kill "$tunnel_pid" 2>/dev/null || true
  wait "$tunnel_pid" 2>/dev/null || true
done
