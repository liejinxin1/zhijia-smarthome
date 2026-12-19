#!/usr/bin/env bash
# 端到端烟雾测试：OTP → 登录 → 家庭 → 替身 → 发现 → 绑定 → MQTT 读 state
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ -f .env ]; then set -a; source .env; set +a; else set -a; source .env.example; set +a; fi

HTTP_PORT="${HTTP_PORT:-18080}"
MQTT_PORT="${MQTT_PORT:-1884}"
ADMIN_TOKEN="${ADMIN_TOKEN:-dev-admin-change-me}"
BASE="http://127.0.0.1:${HTTP_PORT}/v1"
PHONE="1390000$(date +%S)$(shuf -i 10-99 -n 1)"

# 从统一响应 {code,message,data} 取出 data
json_data() {
  python3 -c "
import json,sys
o=json.load(sys.stdin)
if 'code' in o:
    assert o['code']==0, o
    d=o.get('data')
    print(json.dumps(d if d is not None else {}))
else:
    print(json.dumps(o))
"
}

echo "== health =="
curl -sf "$BASE/health" | tee /tmp/smoke-health.json

echo "== send OTP =="
SEND=$(curl -sf -X POST "$BASE/auth/otp/send" -H 'Content-Type: application/json' \
  -d "{\"channel\":\"sms\",\"destination\":\"$PHONE\",\"purpose\":\"login\",\"locale\":\"zh-CN\"}")
echo "$SEND" | tee /tmp/smoke-send.json
CHALLENGE=$(echo "$SEND" | json_data | python3 -c "import json,sys; print(json.load(sys.stdin)['challenge_id'])")

echo "== read OTP from compose logs =="
sleep 1
API_LOGS=$(docker compose logs api 2>/dev/null) \
  || API_LOGS=$(sudo docker compose logs api 2>/dev/null) \
  || API_LOGS=$(sudo -E docker compose logs api 2>/dev/null) \
  || API_LOGS=""
CODE=$(echo "$API_LOGS" | grep -oP "code=\K[0-9]{6}" | tail -1)
if [ -z "$CODE" ]; then
  echo "FAIL: 未在 api 日志找到 OTP" >&2
  exit 1
fi
echo "OTP=$CODE (from logs)"

echo "== verify =="
VERIFY=$(curl -sf -X POST "$BASE/auth/otp/verify" -H 'Content-Type: application/json' \
  -d "{\"challenge_id\":\"$CHALLENGE\",\"code\":\"$CODE\",\"purpose\":\"login\",\"device_name\":\"smoke-cli\"}")
echo "$VERIFY" | tee /tmp/smoke-verify.json
TOKEN=$(echo "$VERIFY" | json_data | python3 -c "import json,sys; print(json.load(sys.stdin)['access_token'])")

echo "== create home =="
HOME=$(curl -sf -X POST "$BASE/homes" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"烟雾测试家"}')
HOME_ID=$(echo "$HOME" | json_data | python3 -c "import json,sys; print(json.load(sys.stdin)['id'])")
echo "HOME_ID=$HOME_ID"

echo "== register & start standin =="
REG=$(curl -sf -X POST "http://127.0.0.1:${HTTP_PORT}/_admin/standins/register" \
  -H "X-Admin-Token: $ADMIN_TOKEN" -H 'Content-Type: application/json' \
  -d '{"template":"light","name":"烟雾灯"}')
DEV_ID=$(python3 -c "import json,sys; print(json.load(sys.stdin)['standin']['id'])" <<<"$REG")
curl -sf -X POST "http://127.0.0.1:${HTTP_PORT}/_admin/standins/${DEV_ID}/start" \
  -H "X-Admin-Token: $ADMIN_TOKEN" >/tmp/smoke-start.json

echo "== discoverable =="
# home_id 放在查询参数里，路径不再带家庭编号
DISC=$(curl -sf "$BASE/devices:discoverable?home_id=${HOME_ID}" -H "Authorization: Bearer $TOKEN")
echo "$DISC" | json_data | python3 -c "import json,sys; d=json.load(sys.stdin); assert any(x['id']=='$DEV_ID' for x in d['devices']), d"

echo "== commissioning =="
# home_id 放在 JSON Body 里
SESS=$(curl -sf -X POST "$BASE/commissioning/sessions" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"home_id\":\"$HOME_ID\",\"channel\":\"softap\"}")
SID=$(echo "$SESS" | json_data | python3 -c "import json,sys; print(json.load(sys.stdin)['session_id'])")
CT=$(echo "$SESS" | json_data | python3 -c "import json,sys; print(json.load(sys.stdin)['commissioning_token'])")
curl -sf -X POST "$BASE/devices:commissioned" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"home_id\":\"$HOME_ID\",\"session_id\":\"$SID\",\"commissioning_token\":\"$CT\",\"channel\":\"softap\",\"adapter\":\"lab\",\"client_device_temp_id\":\"$DEV_ID\"}" \
  | tee /tmp/smoke-commissioned.json | json_data >/dev/null

echo "== MQTT cmd/state round-trip =="
mosquitto_pub -h 127.0.0.1 -p "$MQTT_PORT" -t "home/${HOME_ID}/device/${DEV_ID}/cmd" \
  -m '{"action":"on"}' -q 1
sleep 2
STATE=$(timeout 8 mosquitto_sub -h 127.0.0.1 -p "$MQTT_PORT" -t "home/${HOME_ID}/device/${DEV_ID}/state" -C 1 -W 5 || true)
echo "STATE=$STATE"
python3 -c "import json,sys; s=json.loads('''$STATE'''); assert s.get('on') is True, s"

echo "== PASS smoke_test =="