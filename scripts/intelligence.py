"""Shared post-validation driver for the Slotkeeper PowerShell and Bash launchers."""
import concurrent.futures
import hashlib
import http.cookiejar
import json
import os
from pathlib import Path
import re
import statistics
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone

ROOT = Path(__file__).resolve().parents[1]
os.chdir(ROOT)
ENV_FILE = ROOT / ".local/runtime/compose.env"
LOCAL = ROOT / ".local/intelligence-runs"
LOCAL.mkdir(exist_ok=True)
CONFIG = dict(line.split("=", 1) for line in ENV_FILE.read_text().splitlines() if "=" in line)
OWNER = CONFIG["SLOTKEEPER_OWNER_ID"]
PROJECT = CONFIG["SLOTKEEPER_PROJECT_NAME"] + "-intelligence"
MODE = sys.argv[1]
VERIFY = MODE in ("intelligence-verify","intelligence-measure")
if VERIFY:
    PROJECT += "-" + uuid.uuid4().hex[:8]
PORT = 4197 if VERIFY else 4196
KIBANA = 5620 if VERIFY else 5619
BASE = f"http://127.0.0.1:{PORT}"
IMAGE = "slotkeeper-forest-local:" + OWNER
ENV = dict(os.environ, **CONFIG)
ENV.update(SLOTKEEPER_APP2_PORT="4198", SLOTKEEPER_HTTP_PORT=str(PORT), SLOTKEEPER_DATABASE_PORT="55430" if VERIFY else "55429",
           INTELLIGENCE_KIBANA=str(KIBANA), INTELLIGENCE_ON="true", INTELLIGENCE_CAPTURE="on")
COMPOSE = ["docker", "compose", "--project-name", PROJECT, "--env-file", str(ENV_FILE),
           "-f", "compose.yaml", "-f", "compose.intelligence.yaml", "--profile", "analytics"]


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def command(*args, capture=False, data=None, env=None, timeout=600):
    result = subprocess.run(args, stdout=subprocess.PIPE if capture else None,
                            input=data, check=True, timeout=timeout, env=env)
    if capture:
        return result.stdout.decode().strip()


def compose(*args, **kwargs):
    return command(*COMPOSE, *args, env=ENV, **kwargs)


def ownership():
    endpoint = command("docker", "context", "inspect", "--format", "{{.Endpoints.docker.Host}}", capture=True)
    for value in (endpoint, os.environ.get("DOCKER_HOST", endpoint)):
        require(re.fullmatch(r"unix:///.*|npipe:/{2,4}\./pipe/[\w.-]+", value), "Local Docker Desktop required")
    require("Docker Desktop" in command("docker", "info", "--format", "{{.OperatingSystem}}", capture=True),
            "Use Docker Desktop")
    for kind, flags in [("container", ["-a"]), ("network", []), ("volume", [])]:
        ids = command("docker", kind, "ls", *flags, "-q", "--filter",
                      "label=com.docker.compose.project="+PROJECT, capture=True)
        for ref in ids.split():
            details = json.loads(command("docker", kind, "inspect", ref, capture=True))[0]
            labels = (details["Config"] if kind == "container" else details).get("Labels") or {}
            require(labels.get("io.slotkeeper.owner") == OWNER, "Foreign resource in project")


def sql(query):
    return compose("exec", "-T", "database", "psql", "-XAtq", "-v", "ON_ERROR_STOP=1",
                   "-U", "slotkeeper_owner", "-d", "slotkeeper", capture=True,
                   data=("SET search_path=slotkeeper;\n"+query+"\n").encode())


def wait_for(predicate, name, timeout=150):
    deadline = time.monotonic()+timeout
    while time.monotonic() < deadline:
        try:
            if predicate():
                return
        except (urllib.error.URLError, TimeoutError, ConnectionError):
            pass
        time.sleep(2)
    raise RuntimeError("Timed out waiting for "+name)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def opener():
    return urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect(),
                                      urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))


def instance():
    with opener().open(BASE+"/api/instance", timeout=5) as response:
        marker = json.load(response)
    require(marker.get("instanceId") == CONFIG["SLOTKEEPER_APP_INSTANCE_ID"]
            and marker.get("project") == "Slotkeeper" and marker.get("mode") == "LOCAL",
            "Wrong instance")
    return True


def dashboard():
    boundary = uuid.uuid4().hex
    body = (('--'+boundary+'\r\nContent-Disposition: form-data; name="file"; filename="ops.ndjson"\r\n'
             'Content-Type: application/ndjson\r\n\r\n').encode()
            + Path("intelligence/operations.ndjson").read_bytes()+f"\r\n--{boundary}--\r\n".encode())
    request = urllib.request.Request(f"http://127.0.0.1:{KIBANA}/api/saved_objects/_import?overwrite=true",
                                     body, {"kbn-xsrf": "true", "Content-Type": "multipart/form-data; boundary="+boundary})
    with opener().open(request, timeout=15) as response:
        result = json.load(response)
    require(result.get("success") and result["successCount"] == 8, "Incomplete dashboard import")
    return True


def ready():
    return sql("""SELECT count(*)>=160 AND count(*)=count(indexed) AND count(*)=count(assessed)
        AND (SELECT count(*)>=21 AND count(*)=count(forest) FROM analytics_assessments)
        FROM analytics_events;""") == "t"


def start():
    compose("up", "--detach", "--build", "--wait", "--wait-timeout", "240",
            "app", "elasticsearch", "forest", "kibana")
    wait_for(instance, "owned application")
    sql(Path("intelligence/seed.sql").read_text())
    wait_for(ready, "Kafka, search and all model results")
    wait_for(dashboard, "Kibana import")
    print("Local synthetic demo:", BASE, "/ morgan > Activity > Intelligence")
    print(f"Local operator: http://127.0.0.1:{KIBANA}/app/dashboards#/view/slotkeeper-operations")


def benchmark():
    command("docker", "build", "-t", IMAGE, "-f", "intelligence/Dockerfile", ".")
    run = ["docker", "run", "--rm", "--network", "none", "--memory=1400m", IMAGE]
    command(*run, "test")
    output = command(*run, "benchmark", capture=True, timeout=1800)
    from intelligence_report import build
    report = json.loads(output)
    target = save("benchmark", report)
    require(report.get("status") == "COMPLETE", "Incomplete benchmark")
    compare_prediction_evidence(report)
    build(target.with_suffix(".html"), {"Irregular gaps": report})


def compare_prediction_evidence(report):
    """Check predictive reproducibility independently of host-dependent timing measurements."""
    reference = json.loads((ROOT / "docs/intelligence/irregular.json").read_text(encoding="utf-8"))
    fields = ("version", "cutoffs", "cohorts", "mean_ci95")
    for field in fields:
        require(report.get(field) == reference[field], "Predictive reproduction mismatch in "+field)
    print("Matched all 10 cohorts, calibrated thresholds and bootstrap intervals.")


def save(kind, report):
    path = LOCAL / (kind+"-"+str(time.time_ns())+".json")
    path.write_text(json.dumps(report, indent=2, allow_nan=False)+"\n", encoding="utf-8")
    print(path, hashlib.sha256(path.read_bytes()).hexdigest())
    return path


class Session:
    def __init__(self, user):
        self.base = BASE
        self.http = opener()
        self.token = self.request("/csrf")
        self.request("/session", {"username": user, "password": "Slotkeeper-Local-Only!"}, form=True)
        self.token = self.request("/csrf")
        self.spaces = {w["name"]: w["id"] for w in self.request("/workspaces")["items"]}

    def request(self, path, body=None, expected=200, key=None, form=False):
        headers, payload = {}, None
        if body is not None:
            headers[self.token["headerName"]] = self.token["token"]
            headers["Content-Type"] = "application/x-www-form-urlencoded" if form else "application/json"
            payload = (urllib.parse.urlencode(body) if form else json.dumps(body)).encode()
            if key:
                headers["Idempotency-Key"] = key
        request = urllib.request.Request(self.base+"/api"+path, payload, headers)
        try:
            response = self.http.open(request, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            require(response.status == expected, f"Expected {expected}, observed {response.status} for {path.split('?')[0]}")
            return json.load(response)


def change_mode(enabled):
    ENV.update(INTELLIGENCE_ON="true" if enabled else "false",
               INTELLIGENCE_CAPTURE="on" if enabled else "off")
    compose("up", "--detach", "--no-deps", "--wait", "--wait-timeout", "150", "app")
    wait_for(instance, "application mode change")


def recovery():
    # Address only the explicitly owned single-node Elasticsearch in this rehearsal.
    def elastic(*args):
        return json.loads(compose("exec", "-T", "elasticsearch", "curl", "-fsS", *args, capture=True))
    names = list(elastic("localhost:9200/_alias/booking-events"))
    require(len(names) == 1 and re.fullmatch("booking-events-v1-[0-9a-f-]{36}", names[0]),
            "Unexpected search index")
    retained = int(sql("SELECT count(*) FROM analytics_events"))
    elastic("-X", "DELETE", "localhost:9200/"+names[0])
    def rebuilt():
        try:
            return elastic("localhost:9200/booking-events/_count")["count"] == retained
        except subprocess.CalledProcessError:
            return False
    wait_for(rebuilt, "index rebuild")
    return retained


def exercise(report, distributed=False):
    admin, member, dual = Session("morgan"), Session("alex"), Session("jordan")
    harbor = "/workspaces/"+admin.spaces["Harbor Works"]
    studio = "/workspaces/"+dual.spaces["Studio North"]
    for endpoint in ["/analytics", "/investigations", "/events"]:
        member.request(harbor+endpoint, expected=403)
        dual.request(harbor+endpoint, expected=403)
        admin.request(studio+endpoint, expected=404)
    require(not dual.request(studio+"/events")["items"], "Cross-workspace search result")
    require(not dual.request(studio+"/investigations")["items"], "Cross-workspace case")
    report["scoping"] = "PASS"
    wait_for(lambda: bool(admin.request(harbor+"/events")["items"]), "search refresh")
    cases = admin.request(harbor+"/investigations")["items"]
    require(cases and all(c["forest"] and c["evidence"]["rules"] > 90 for c in cases), "Incomplete scores")
    case = cases[0]
    suffix = "/investigations/"+case["id"]+"/decisions"
    start_review = dict(version=0, action="START")
    dual.request(studio+suffix, start_review, 404)
    member.request(harbor+suffix, start_review, 403)
    # Independent sessions contend for one version.
    peers = [admin, Session("morgan")]
    def race(actor):
        try:
            actor.request(harbor+suffix, start_review)
            return 200
        except RuntimeError as err:
            if "observed 409 " in str(err):
                return 409
            raise
    with concurrent.futures.ThreadPoolExecutor(2) as pool:
        require(sorted(pool.map(race, peers)) == [200, 409], "Decision race")
    admin.request(harbor+suffix, dict(version=1, action="INCONCLUSIVE"))
    admin.request(harbor+suffix, start_review, 409)
    report["review_race"] = "PASS"
    sql("UPDATE analytics_events SET received=NULL, indexed=NULL, assessed=NULL, due=now();")
    wait_for(ready, "duplicate replay")
    require(sql("SELECT count(*) FROM analytics_reviews") == "2" and
            sql("SELECT count(*) FROM analytics_assessments WHERE state='CLOSED'") == "1", "Lost audit")
    report["replay"] = "PASS"
    room = member.request(harbor+"/rooms")["items"][0]["id"]
    day = (datetime.now(timezone.utc)+timedelta(days=2)).date().isoformat()
    slots = member.request(harbor+f"/availability?roomId={room}&date={day}")["slots"]
    free = [slot["startAt"] for slot in slots if slot["availability"] == "AVAILABLE"]
    body, key = {"roomId": room, "startAt": free[0]}, str(uuid.uuid4())
    def cancel(actor, hold):
        actor.request(harbor+"/reservations/"+hold["id"]+"/cancel", {})
    # Three separate dependency failures, each with a fresh signed write.
    for i, dependency in enumerate(["kafka", "elasticsearch", "forest"]):
        compose("stop", dependency)
        try:
            intent = dict(body, startAt=free[i])
            hold = member.request(harbor+"/holds", intent, 201, key if i == 0 else str(uuid.uuid4()))
            if i == 0:
                conflict = dual.request(harbor+"/holds", intent, 409, str(uuid.uuid4()))
                require(conflict["code"] == "SLOT_UNAVAILABLE", "Missing controlled rejection")
            cancel(member, hold)
            report[dependency+"_outage"] = "PASS"
        finally:
            compose("start", dependency)
    wait_for(lambda: int(sql("SELECT count(*) FROM analytics_events WHERE kind='SLOT_UNAVAILABLE'")) >= 1,
             "closed rejection bucket")
    wait_for(ready, "consumer catch-up")
    require(int(sql("SELECT count(*) FROM analytics_events a JOIN booking_events b ON b.id=a.id")) == 6,
            "Missing business events")
    if distributed:
        response=member.request(harbor+"/holds",body,200,key)
        require(response["replayed"],"Signed receipt replay failed")
        require(sql("SELECT count(*) FROM booking_events")=="6","Duplicate mutation")
        report["signed_receipts"]="PASS"
        return
    report["recovery_documents"] = recovery()
    # Sequential diagnostic, never used as a replacement for the existing PQC performance gates.
    def sample():
        actor = Session("alex")
        samples = []
        for i in range(24):
            before = time.perf_counter_ns()
            response = actor.request(harbor+"/holds", body, 200, key)
            elapsed = (time.perf_counter_ns()-before)/1e6
            require(response["replayed"], "Duplicate hold accepted")
            if i >= 4:
                samples.append(round(elapsed, 3))
        return {"samples_ms": samples, "median_ms": statistics.median(samples),
                "p95_ms": sorted(samples)[18]}
    for enabled in (False, True):
        change_mode(enabled)
        actor = Session("morgan")
        require(actor.request(harbor+"/analytics")["enabled"] == enabled, "Wrong application profile")
        report["receipt_on" if enabled else "receipt_off"] = sample()
    require(sql("SELECT count(*) FROM booking_events") == "6", "Receipt replay wrote transitions")
    report["signed_receipts"] = "PASS"
    env = dict(os.environ, SLOTKEEPER_BASE_URL=BASE)
    command("npm.cmd" if os.name == "nt" else "npm", "--prefix", "web", "run", "test:intelligence", env=env)
    report["browser"] = "PASS"


def measure_writes(report):
    """Balanced crossover with fresh, disposable members. The normal issuer budget stays enabled."""
    require(VERIFY and MODE == "intelligence-measure", "Fresh measurement project required")
    base2 = "http://127.0.0.1:4198"
    compose("--profile", "rehearsal", "up", "--detach", "--no-deps", "--wait",
            "--wait-timeout", "180", "app2")
    with opener().open(base2+"/api/instance", timeout=5) as response:
        marker = json.load(response)
    require(marker.get("instanceId") == CONFIG["SLOTKEEPER_APP2_INSTANCE_ID"]
            and marker.get("mode") == "LOCAL", "Wrong second receiver")
    # Use the public demo fixture exclusively inside this fresh isolated database.
    sql("""
      WITH synthetic AS (
        INSERT INTO users(id,username,display_name,password_hash)
        SELECT gen_random_uuid(),'experiment-'||n,'Synthetic member '||n,password_hash
        FROM users CROSS JOIN generate_series(1,18) n WHERE username='alex' RETURNING id
      )
      INSERT INTO workspace_memberships(workspace_id,user_id,role)
      SELECT w.id,s.id,'MEMBER' FROM workspaces w CROSS JOIN synthetic s WHERE w.name='Harbor Works';
    """)
    report.update(warmup_pairs=2, pairs=[])
    for i in range(1, 19):
        member = Session("experiment-"+str(i))
        scope = "/workspaces/"+member.spaces["Harbor Works"]
        room = member.request(scope+"/rooms")["items"][0]["id"]
        day = (datetime.now(timezone.utc)+timedelta(days=2)).date().isoformat()
        slots = member.request(scope+f"/availability?roomId={room}&date={day}")["slots"]
        slot = next(slot for slot in slots if slot["availability"] == "AVAILABLE")
        body = {"roomId": room, "startAt": slot["startAt"]}
        observations = {"first": "off" if i % 2 else "on"}
        for label in (["off", "on"] if i % 2 else ["on", "off"]):
            member.base = BASE if label == "on" else base2
            key = str(uuid.uuid4())
            before = time.perf_counter_ns()
            response = member.request(scope+"/holds", body, 201, key)
            observations[label] = round((time.perf_counter_ns()-before)/1e6, 3)
            require(not response["replayed"], "Fresh write reported replay")
            member.request(scope+"/reservations/"+response["id"]+"/cancel", {})
        if i > 2:
            report["pairs"].append(observations)
    require(sql("SELECT count(*) FROM booking_events") == "72", "Incomplete paired writes")
    require(sql("SELECT count(*) FROM analytics_events a JOIN booking_events b ON b.id=a.id") == "36",
            "Wrong number of opt-in writes")
    wait_for(ready, "post-measurement catch-up")
    pairs = report["pairs"]
    report["median_ms"] = {key: statistics.median(row[key] for row in pairs) for key in ["on", "off"]}
    report["paired_median_delta_ms"] = round(statistics.median(row["on"]-row["off"] for row in pairs), 3)
    report["slower_pairs"] = sum(row["on"] > row["off"] for row in pairs)
    report["unit"] = "milliseconds"
    report["scope"] = "paired sequential signed writes on separate receiver JVMs, shared host"


def main():
    ownership()
    if MODE == "intelligence-benchmark":
        benchmark()
    elif MODE == "intelligence-down":
        compose("down")
    elif MODE == "intelligence-demo":
        start()
    elif VERIFY:
        report = {"status": "INCOMPLETE"}
        try:
            start()
            if MODE == "intelligence-measure":
                measure_writes(report)
            else:
                exercise(report)
            report["status"] = "PASS"
        except Exception as error:
            report["status"] = "FAIL" if isinstance(error, RuntimeError) else "ERROR"
            report["failure"] = str(error) if isinstance(error, RuntimeError) else type(error).__name__
            raise
        finally:
            save("pairs" if MODE=="intelligence-measure" else "rehearsal", report)
            ownership()
            compose("--profile", "rehearsal", "down")
    else:
        raise SystemExit("Use the Slotkeeper launcher.")


if __name__ == "__main__":
    main()
