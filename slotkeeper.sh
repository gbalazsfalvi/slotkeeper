#!/usr/bin/env bash
# Local owned-resource launcher. The Windows branch shares the PowerShell lock and behavior.
set -euo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ACTION="${1:-up}"
if (($#)); then shift; fi
REQUESTED_HTTP_PORT=4190; REQUESTED_DATABASE_PORT=55419
EXPLICIT_HTTP_PORT=false; EXPLICIT_DATABASE_PORT=false
PS_PORT_ARGUMENTS=()
while (($#)); do
  case "$1" in
    --port) REQUESTED_HTTP_PORT="${2:?Missing HTTP port}"; EXPLICIT_HTTP_PORT=true; PS_PORT_ARGUMENTS+=(-Port "$2"); shift 2 ;;
    --database-port) REQUESTED_DATABASE_PORT="${2:?Missing database port}"; EXPLICIT_DATABASE_PORT=true; PS_PORT_ARGUMENTS+=(-DatabasePort "$2"); shift 2 ;;
    *) echo 'Unknown local launcher argument.' >&2; exit 2 ;;
  esac
done
[[ "$REQUESTED_HTTP_PORT" =~ ^[0-9]{4,5}$ && "$REQUESTED_DATABASE_PORT" =~ ^[0-9]{4,5}$ ]] || { echo 'Invalid loopback port.' >&2; exit 2; }
case "$ACTION" in up|verify|rehearse|down|status) ;; *) echo 'Use up, verify, rehearse, down or status.' >&2; exit 2 ;; esac
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) exec pwsh -NoProfile -File "$ROOT/slotkeeper.ps1" "$ACTION" "${PS_PORT_ARGUMENTS[@]}" ;;
esac
cd "$ROOT"
RUNTIME="$ROOT/.local/runtime"
ENVIRONMENT="$RUNTIME/compose.env"
mkdir -p "$RUNTIME"
chmod 700 "$RUNTIME"
command -v flock >/dev/null || { echo 'The local Linux launcher requires flock.' >&2; exit 2; }
exec 9>"$RUNTIME/launcher.lock"
flock --nonblock 9 || { echo 'Another launcher is active for this checkout.' >&2; exit 2; }

assert_local_docker() {
  docker info --format '{{.ServerVersion}}'
  local context endpoint
  context="$(docker context inspect --format '{{json .Endpoints.docker.Host}}')"
  endpoint="$(python3 -c 'import json,sys; print(json.load(sys.stdin))' <<<"$context")"
  for endpoint in "$endpoint" "${DOCKER_HOST:-$endpoint}"; do
    if [[ ! "$endpoint" =~ ^unix:/// && ! "$endpoint" =~ ^npipe:/{2,4}\./pipe/[a-zA-Z0-9._-]+$ && ! "$endpoint" =~ ^tcp://(localhost|127\.0\.0\.1|\[::1\]):[0-9]+$ ]]; then
      echo 'Only a local Docker endpoint is accepted.' >&2; exit 2
    fi
  done
}

toolchains() {
  java -version 2>&1 | grep -Eq 'version "21[."]' || { echo 'Select a Java 21 JDK in JAVA_HOME/PATH.' >&2; exit 2; }
  node --version | grep -Eq '^v24\.' || { echo 'Node 24 is required.' >&2; exit 2; }
  printf '%s  %s\n' '423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9' 'gradle/wrapper/gradle-wrapper.jar' | sha256sum --check --status
}

configuration() {
  python3 - "$ROOT" "$ENVIRONMENT" "$REQUESTED_HTTP_PORT" "$REQUESTED_DATABASE_PORT" "$EXPLICIT_HTTP_PORT" "$EXPLICIT_DATABASE_PORT" <<'PYCONFIG'
import hashlib,os,re,secrets,sys,uuid
from pathlib import Path
root,filename,http,db,explicit_http,explicit_db=sys.argv[1:]
path=Path(filename)
old={"SLOTKEEPER_PROJECT_NAME","SLOTKEEPER_OWNER_ID","SLOTKEEPER_OWNER_PASSWORD","SLOTKEEPER_MIGRATION_PASSWORD","SLOTKEEPER_APP_PASSWORD","SLOTKEEPER_APP_INSTANCE_ID","SLOTKEEPER_APP2_INSTANCE_ID","SLOTKEEPER_TRAINING_INSTANCE_ID"}
new={"SLOTKEEPER_ISSUER_PASSWORD","SLOTKEEPER_TLS_PASSWORD","SLOTKEEPER_HTTP_PORT","SLOTKEEPER_APP2_PORT","SLOTKEEPER_TRAINING_PORT","SLOTKEEPER_DATABASE_PORT","SLOTKEEPER_RECEIVER1_PIN","SLOTKEEPER_RECEIVER2_PIN","SLOTKEEPER_HEALTH_PIN"}
values={}
if path.exists():
 for line in path.read_text(encoding="utf-8").splitlines():
  match=re.fullmatch(r"(SLOTKEEPER_[A-Z0-9_]+)=([a-zA-Z0-9-]+)",line)
  if not match or match[1] not in old|new or match[1] in values:sys.exit("Invalid private local configuration.")
  values[match[1]]=match[2]
 if not old<=values.keys():sys.exit("Incomplete private local configuration.")
else:
 values={"SLOTKEEPER_PROJECT_NAME":"slotkeeper-"+hashlib.sha256(root.lower().encode()).hexdigest()[:8],"SLOTKEEPER_OWNER_ID":str(uuid.uuid4())}
 for name in ("OWNER","MIGRATION","APP"):values[f"SLOTKEEPER_{name}_PASSWORD"]=secrets.token_hex(32)
 for name in ("APP","APP2","TRAINING"):values[f"SLOTKEEPER_{name}_INSTANCE_ID"]=str(uuid.uuid4())
for name in ("ISSUER","TLS"):values.setdefault(f"SLOTKEEPER_{name}_PASSWORD",secrets.token_hex(32))
for key,value in {"SLOTKEEPER_HTTP_PORT":http,"SLOTKEEPER_APP2_PORT":str(int(http)+2),"SLOTKEEPER_TRAINING_PORT":str(int(http)+3),"SLOTKEEPER_DATABASE_PORT":db,"SLOTKEEPER_RECEIVER1_PIN":"0"*64,"SLOTKEEPER_RECEIVER2_PIN":"0"*64,"SLOTKEEPER_HEALTH_PIN":"0"*64}.items():values.setdefault(key,value)
ports=[values[k] for k in ("SLOTKEEPER_HTTP_PORT","SLOTKEEPER_APP2_PORT","SLOTKEEPER_TRAINING_PORT","SLOTKEEPER_DATABASE_PORT")]
if any(not p.isdigit() or not 1024<=int(p)<=65535 for p in ports) or len(set(ports))!=4:sys.exit("Invalid stored loopback ports.")
if (explicit_http=="true" and values["SLOTKEEPER_HTTP_PORT"]!=http) or (explicit_db=="true" and values["SLOTKEEPER_DATABASE_PORT"]!=db):sys.exit("Requested ports differ from the stored owned runtime.")
if path.exists() and not path.with_suffix(".env.pre-pqc").exists():
 path.with_suffix(".env.pre-pqc").write_bytes(path.read_bytes());os.chmod(path.with_suffix(".env.pre-pqc"),0o600)
temporary=path.with_suffix(".env.tmp")
with temporary.open("w",encoding="utf-8") as stream:
 for key,value in sorted(values.items()):stream.write(f"{key}={value}\n")
os.chmod(temporary,0o600);os.replace(temporary,path)
PYCONFIG
  local key value
  # Remove inherited interpolation values before reading only this checkout's validated file.
  for key in SLOTKEEPER_PROJECT_NAME SLOTKEEPER_OWNER_ID SLOTKEEPER_OWNER_PASSWORD SLOTKEEPER_MIGRATION_PASSWORD SLOTKEEPER_APP_PASSWORD SLOTKEEPER_APP_INSTANCE_ID SLOTKEEPER_APP2_INSTANCE_ID SLOTKEEPER_TRAINING_INSTANCE_ID SLOTKEEPER_ISSUER_PASSWORD SLOTKEEPER_TLS_PASSWORD SLOTKEEPER_HTTP_PORT SLOTKEEPER_APP2_PORT SLOTKEEPER_TRAINING_PORT SLOTKEEPER_DATABASE_PORT SLOTKEEPER_RECEIVER1_PIN SLOTKEEPER_RECEIVER2_PIN SLOTKEEPER_HEALTH_PIN; do unset "$key"; done
  while IFS='=' read -r key value; do declare -g "$key=$value"; export -n "$key"; done <"$ENVIRONMENT"
}

ensure_material() {
  local material="$RUNTIME/pqc-material" pins
  pins="$(SLOTKEEPER_BOOTSTRAP_STORE_PASSWORD="$SLOTKEEPER_TLS_PASSWORD" admission-protocol/build/install/admission-protocol/bin/admission-protocol "$material" SLOTKEEPER_BOOTSTRAP_STORE_PASSWORD)"
  python3 scripts/assert_pqc_material.py "$material"
  python3 - "$ENVIRONMENT" "$material" "$pins" <<'PYPINS'
from pathlib import Path
import os,re,sys
filename,material,output=sys.argv[1:]
pins={}
for line in output.splitlines():
 match=re.fullmatch(r"(issuer|receiver1|receiver2|health)=([0-9a-f]{64})",line)
 if not match or match[1] in pins:sys.exit("Invalid bootstrap public identities.")
 pins[match[1]]=match[2]
if len(pins)!=4:sys.exit("Incomplete bootstrap identities.")
path=Path(filename);values=dict(line.split("=",1) for line in path.read_text().splitlines())
for key,name in (("SLOTKEEPER_RECEIVER1_PIN","receiver1"),("SLOTKEEPER_RECEIVER2_PIN","receiver2"),("SLOTKEEPER_HEALTH_PIN","health")):
 if values[key]!="0"*64 and values[key]!=pins[name]:sys.exit("Service identity changed; use a stopped and drained trust cutover.")
 values[key]=pins[name]
for file in Path(material).rglob("*"):
 if file.is_file():os.chmod(file,0o444)
for folder in (Path(material),*(p for p in Path(material).rglob("*") if p.is_dir())):os.chmod(folder,0o700)
temporary=path.with_suffix(".env.tmp")
with temporary.open("w",encoding="utf-8") as stream:
 for key,value in sorted(values.items()):stream.write(f"{key}={value}\n")
os.chmod(temporary,0o600);os.replace(temporary,path)
PYPINS
  configuration
}

compose() (
  # Only this CLI child receives interpolation secrets; builds and tests do not inherit them.
  export SLOTKEEPER_PROJECT_NAME SLOTKEEPER_OWNER_ID SLOTKEEPER_OWNER_PASSWORD SLOTKEEPER_MIGRATION_PASSWORD SLOTKEEPER_APP_PASSWORD SLOTKEEPER_APP_INSTANCE_ID SLOTKEEPER_APP2_INSTANCE_ID SLOTKEEPER_TRAINING_INSTANCE_ID SLOTKEEPER_ISSUER_PASSWORD SLOTKEEPER_TLS_PASSWORD SLOTKEEPER_HTTP_PORT SLOTKEEPER_APP2_PORT SLOTKEEPER_TRAINING_PORT SLOTKEEPER_DATABASE_PORT SLOTKEEPER_RECEIVER1_PIN SLOTKEEPER_RECEIVER2_PIN SLOTKEEPER_HEALTH_PIN
  docker compose --project-name "$SLOTKEEPER_PROJECT_NAME" --env-file "$ENVIRONMENT" --project-directory "$ROOT" --file "$ROOT/compose.yaml" "$@"
)

assert_owned() {
  local identity owner identities
  identities="$(docker ps --all --quiet --filter "label=com.docker.compose.project=$SLOTKEEPER_PROJECT_NAME")" || return 2
  while IFS= read -r identity; do
    [[ -n "$identity" ]] || continue
    owner="$(docker inspect --format '{{index .Config.Labels "io.slotkeeper.owner"}}' "$identity")"
    [[ "$owner" == "$SLOTKEEPER_OWNER_ID" ]] || { echo 'Foreign container ownership; refusing mutation.' >&2; return 2; }
  done <<<"$identities"
  identities="$(docker volume ls --quiet --filter "label=com.docker.compose.project=$SLOTKEEPER_PROJECT_NAME")" || return 2
  while IFS= read -r identity; do
    [[ -n "$identity" ]] || continue
    owner="$(docker volume inspect --format '{{index .Labels "io.slotkeeper.owner"}}' "$identity")"
    [[ "$owner" == "$SLOTKEEPER_OWNER_ID" ]] || { echo 'Foreign volume ownership; refusing reuse.' >&2; return 2; }
  done <<<"$identities"
  identities="$(docker network ls --quiet --filter "label=com.docker.compose.project=$SLOTKEEPER_PROJECT_NAME")" || return 2
  while IFS= read -r identity; do
    [[ -n "$identity" ]] || continue
    owner="$(docker network inspect --format '{{index .Labels "io.slotkeeper.owner"}}' "$identity")"
    [[ "$owner" == "$SLOTKEEPER_OWNER_ID" ]] || { echo 'Foreign network ownership; refusing reuse.' >&2; return 2; }
  done <<<"$identities"
  local names expected
  names="$(docker volume ls --format '{{.Name}}')" || return 2
  expected="${SLOTKEEPER_PROJECT_NAME}_database"
  if grep -Fxq -- "$expected" <<<"$names"; then
    owner="$(docker volume inspect --format '{{index .Labels "io.slotkeeper.owner"}}' "$expected")" || return 2
    [[ "$owner" == "$SLOTKEEPER_OWNER_ID" ]] || { echo 'Expected volume ownership mismatch.' >&2; return 2; }
  fi
  names="$(docker network ls --format '{{.Name}}')" || return 2
  for expected in "${SLOTKEEPER_PROJECT_NAME}_private" "${SLOTKEEPER_PROJECT_NAME}_teaching"; do
    if grep -Fxq -- "$expected" <<<"$names"; then
      owner="$(docker network inspect --format '{{index .Labels "io.slotkeeper.owner"}}' "$expected")" || return 2
      [[ "$owner" == "$SLOTKEEPER_OWNER_ID" ]] || { echo 'Expected network ownership mismatch.' >&2; return 2; }
    fi
  done
}

wait_instance() {
  python3 - "$1" "$2" "${3:-Slotkeeper}" <<'PY'
import json,sys,time,urllib.request
port,expected,project=sys.argv[1:];deadline=time.monotonic()+120
while time.monotonic()<deadline:
 try:
  with urllib.request.urlopen(f"http://127.0.0.1:{int(port)}/api/instance",timeout=3) as response:marker=json.load(response)
  if marker.get("instanceId")!=expected or marker.get("project")!=project:raise SystemExit("Foreign local instance marker.")
  break
 except (OSError,ValueError):time.sleep(.5)
else:raise SystemExit("Owned local instance did not become ready.")
PY
}

build_product() { ./gradlew --console=plain --no-daemon --no-parallel --max-workers=1 --dependency-verification=strict :application:bootJar :issuer:bootJar :admission-protocol:installDist :verification:installDist :training-target:installDist; }

verify_product() {
  local changes revision
  changes="$(git status --porcelain --untracked-files=normal)" || { echo 'Cannot inspect the source tree.' >&2; exit 2; }
  if [[ "$ACTION" == rehearse && -n "$changes" ]]; then
    echo 'Commit the intended source changes before a revision-matched rehearsal.' >&2; exit 2
  fi
  revision="$(git rev-parse HEAD)" || { echo 'A local Git revision is required.' >&2; exit 2; }
  export SLOTKEEPER_REVISION="$revision"
  export SLOTKEEPER_CONTENTION_OUTPUT="$RUNTIME/database-contention.json"
  ./gradlew --console=plain --no-daemon --no-parallel --max-workers=1 --dependency-verification=strict clean verify :application:bootJar :issuer:bootJar :admission-protocol:installDist :verification:installDist :training-target:installDist
  [[ -f "$SLOTKEEPER_CONTENTION_OUTPUT" ]] || { echo 'No independent-process contention evidence was produced.' >&2; exit 1; }
  (cd web && npm run format:check)
  changes="$(git status --porcelain --untracked-files=normal)" || { echo 'Cannot inspect the verified source tree.' >&2; exit 2; }
  if [[ "$ACTION" == rehearse && -n "$changes" ]]; then
    echo 'Verification changed the source tree; commit the reviewed changes and rerun.' >&2; exit 2
  fi
}

assert_local_docker
if [[ ( "$ACTION" == status || "$ACTION" == down ) && ! -f "$ENVIRONMENT" ]]; then
  echo 'No private runtime configuration exists; existing resources are preserved.'; exit 0
fi
if [[ "$ACTION" == verify ]]; then toolchains; verify_product; echo 'Locked local verification passed.'; exit 0; fi
configuration
assert_owned
compose config --quiet
case "$ACTION" in
  up)
    toolchains; build_product; ensure_material
    compose --profile rehearsal stop app app2 issuer
    compose up --detach --build --wait --wait-timeout 150 app
    wait_instance "$SLOTKEEPER_HTTP_PORT" "$SLOTKEEPER_APP_INSTANCE_ID"
    echo "Slotkeeper is ready: http://127.0.0.1:$SLOTKEEPER_HTTP_PORT"
    ;;
  rehearse)
    toolchains; verify_product; ensure_material
    cleanup_secondary() {
      local primary_status=$? cleanup_status=0
      trap - EXIT
      if assert_owned; then compose --profile rehearsal stop app2 training || cleanup_status=$?; else cleanup_status=$?; fi
      if ((primary_status!=0)); then exit "$primary_status"; fi
      exit "$cleanup_status"
    }
    trap cleanup_secondary EXIT
    compose --profile rehearsal stop app app2 issuer
    compose --profile rehearsal up --detach --build --wait --wait-timeout 150 app app2 training
    wait_instance "$SLOTKEEPER_HTTP_PORT" "$SLOTKEEPER_APP_INSTANCE_ID"
    wait_instance "$SLOTKEEPER_APP2_PORT" "$SLOTKEEPER_APP2_INSTANCE_ID"
    wait_instance "$SLOTKEEPER_TRAINING_PORT" "$SLOTKEEPER_TRAINING_INSTANCE_ID" 'Slotkeeper Teaching Target'
    output="$ROOT/artifacts/rehearsal/$(date -u +%Y%m%dT%H%M%SZ)"
    SLOTKEEPER_PROBE_DB_PASSWORD="$SLOTKEEPER_APP_PASSWORD" \
      verification/build/install/verification/bin/verification \
      --app http://127.0.0.1:4190 --app-instance "$SLOTKEEPER_APP_INSTANCE_ID" \
      --app2 http://127.0.0.1:4192 --app2-instance "$SLOTKEEPER_APP2_INSTANCE_ID" \
      --training http://127.0.0.1:4193 --training-instance "$SLOTKEEPER_TRAINING_INSTANCE_ID" \
      --output "$output" --revision "$SLOTKEEPER_REVISION" \
      --contention-evidence "$SLOTKEEPER_CONTENTION_OUTPUT" \
      --database-url 'jdbc:postgresql://127.0.0.1:55419/slotkeeper?currentSchema=slotkeeper'
    echo "Observed rehearsal evidence: $output"
    ;;
  down) compose --profile rehearsal down; echo 'Owned containers stopped; the local database volume is retained.' ;;
  status) compose --profile rehearsal ps --all ;;
esac
