"""Run the migrator on the app instance against the managed databases."""

import base64
import json
import os
import subprocess
import sys
import time
import urllib.parse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TERRAFORM = ROOT / "terraform"
TARGETS = {"both", "neo4j", "mongo"}


def mask(value):
    escaped = value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::add-mask::{escaped}", flush=True)


def resource(state, type_, name, module=None):
    for item in state["resources"]:
        if item["type"] == type_ and item["name"] == name and item.get("module") == module:
            return item["instances"][0]["attributes"]
    where = f"{module}." if module else ""
    raise SystemExit(f"Terraform state has no {where}{type_}.{name}")


def environment(state, db_password):
    if not db_password or any(char in db_password for char in "\r\n"):
        raise SystemExit("DB password is missing or contains a newline")
    mysql = resource(state, "aws_db_instance", "this", "module.mysql")
    mongo = resource(state, "aws_docdb_cluster", "mongo")
    neo4j = resource(state, "neo4jaura_instance", "neo4j")
    instance = resource(state, "aws_instance", "app")
    required = {
        "address": mysql.get("address"),
        "endpoint": mongo.get("endpoint"),
        "connection_url": neo4j.get("connection_url"),
        "username": neo4j.get("username"),
        "password": neo4j.get("password"),
        "id": instance.get("id"),
    }
    for key, value in required.items():
        if not isinstance(value, str) or not value or any(char in value for char in "\r\n"):
            raise SystemExit(f"Managed database state is missing {key}")
    if not instance["id"].startswith("i-") or not instance["id"][2:].isalnum():
        raise SystemExit("Unexpected instance id")
    mongo_user = urllib.parse.quote("mandatory", safe="")
    mongo_password = urllib.parse.quote(db_password, safe="")
    values = {
        "SPRING_DATASOURCE_URL": (
            f"jdbc:mysql://{mysql['address']}:3306/mandatory_db"
            "?allowPublicKeyRetrieval=true&allowMultiQueries=false"
        ),
        "SPRING_DATASOURCE_USERNAME": "mandatory",
        "SPRING_DATASOURCE_PASSWORD": db_password,
        "NEO4J_URI": neo4j["connection_url"],
        "NEO4J_USER": neo4j["username"],
        "NEO4J_PASSWORD": neo4j["password"],
        "SPRING_MONGODB_URI": (
            f"mongodb://{mongo_user}:{mongo_password}@{mongo['endpoint']}:27017/mandatory_db"
            "?tls=true&replicaSet=rs0&retryWrites=false"
        ),
    }
    return instance["id"], values


def remote_script(image, target, values):
    if target not in TARGETS:
        raise SystemExit("Target must be both, neo4j, or mongo")
    if not image or any(char in image for char in " \n\r'\"$`"):
        raise SystemExit("Refusing image reference")
    body = "".join(f"{key}={value}\n" for key, value in values.items())
    encoded = base64.b64encode(body.encode()).decode()
    runs = []
    if target in ("mongo", "both"):
        runs.append('echo "Migrating mongo"\ndocker run --rm --env-file /tmp/migrator.env "$IMAGE" mongo || status=1')
    if target in ("neo4j", "both"):
        runs.append('echo "Migrating neo4j"\ndocker run --rm --env-file /tmp/migrator.env "$IMAGE" neo4j || status=1')
    return f"""set -eu
umask 077
trap "rm -f /tmp/migrator.env" EXIT
printf '%s' '{encoded}' | base64 -d > /tmp/migrator.env
IMAGE='{image}'
docker pull "$IMAGE"
status=0
{chr(10).join(runs)}
exit "$status"
"""


def aws(*args):
    completed = subprocess.run(["aws", *args], check=False, capture_output=True, text=True)
    if completed.returncode != 0:
        sys.stderr.write(completed.stderr)
        raise SystemExit(completed.returncode)
    return completed.stdout


def assert_online(instance_id):
    listed = json.loads(aws(
        "ssm", "describe-instance-information",
        "--filters", f"Key=InstanceIds,Values={instance_id}",
        "--output", "json",
    ))
    online = [
        item for item in listed.get("InstanceInformationList", [])
        if item.get("PingStatus") == "Online"
    ]
    if not online:
        raise SystemExit(
            "The app instance is not online in Systems Manager. "
            "Wait until the deploy that attaches the instance profile has finished, "
            "then run this workflow again."
        )


def send(instance_id, script):
    payload = {
        "InstanceIds": [instance_id],
        "DocumentName": "AWS-RunShellScript",
        "TimeoutSeconds": 900,
        "Comment": "mandatory-db migration",
        "Parameters": {"commands": [script]},
    }
    response = json.loads(aws("ssm", "send-command", "--cli-input-json", json.dumps(payload)))
    command_id = response["Command"]["CommandId"]
    print(f"SSM command {command_id}", flush=True)
    for _ in range(180):
        completed = subprocess.run(
            [
                "aws", "ssm", "get-command-invocation",
                "--command-id", command_id,
                "--instance-id", instance_id,
                "--output", "json",
            ],
            check=False,
            capture_output=True,
            text=True,
        )
        if completed.returncode != 0:
            time.sleep(5)
            continue
        invocation = json.loads(completed.stdout)
        if invocation["Status"] in ("Pending", "InProgress", "Delayed"):
            time.sleep(5)
            continue
        sys.stdout.write(invocation.get("StandardOutputContent") or "")
        if invocation["Status"] != "Success":
            sys.stderr.write(invocation.get("StandardErrorContent") or "")
            raise SystemExit(f"Migration command {invocation['Status']}")
        return
    raise SystemExit("Timed out waiting for the migration command")


def migrate(target):
    password = os.environ.get("DB_PASSWORD", "")
    state_raw = subprocess.run(
        ["terraform", "state", "pull"],
        cwd=TERRAFORM,
        check=False,
        capture_output=True,
        text=True,
    )
    if state_raw.returncode != 0:
        sys.stderr.write(state_raw.stderr)
        raise SystemExit(state_raw.returncode)
    instance_id, values = environment(json.loads(state_raw.stdout), password)
    script = remote_script(os.environ["MIGRATOR_IMAGE"], target, values)
    mask(password)
    mask(urllib.parse.quote(password, safe=""))
    mask(values["NEO4J_PASSWORD"])
    mask(values["SPRING_MONGODB_URI"])
    assert_online(instance_id)
    send(instance_id, script)


def self_test():
    state = {
        "resources": [
            {
                "type": "aws_db_instance",
                "name": "this",
                "module": "module.mysql",
                "instances": [{"attributes": {"address": "mysql.example"}}],
            },
            {
                "type": "aws_docdb_cluster",
                "name": "mongo",
                "instances": [{"attributes": {"endpoint": "mongo.example"}}],
            },
            {
                "type": "neo4jaura_instance",
                "name": "neo4j",
                "instances": [{"attributes": {
                    "connection_url": "neo4j+s://example.databases.neo4j.io",
                    "username": "neo4j",
                    "password": "aura secret",
                }}],
            },
            {
                "type": "aws_instance",
                "name": "app",
                "instances": [{"attributes": {"id": "i-abc123"}}],
            },
        ]
    }
    instance_id, values = environment(state, "p@ss word")
    assert instance_id == "i-abc123"
    assert values["SPRING_DATASOURCE_URL"].startswith(
        "jdbc:mysql://mysql.example:3306/mandatory_db?"
    )
    assert values["NEO4J_URI"] == "neo4j+s://example.databases.neo4j.io"
    assert "p%40ss%20word" in values["SPRING_MONGODB_URI"]
    assert "tls=true" in values["SPRING_MONGODB_URI"]
    assert "replicaSet=rs0" in values["SPRING_MONGODB_URI"]
    assert "retryWrites=false" in values["SPRING_MONGODB_URI"]
    assert "/mandatory_db?" in values["SPRING_MONGODB_URI"]
    script = remote_script("emilnorsker/mandatory-migrator:abc", "neo4j", values)
    assert "p@ss word" not in script
    assert "aura secret" not in script
    encoded = script.split("printf '%s' '", 1)[1].split("'", 1)[0]
    decoded = base64.b64decode(encoded)
    assert b"p@ss word" in decoded
    assert b"aura secret" in decoded
    assert script.count("docker run") == 1
    assert remote_script("emilnorsker/mandatory-migrator:abc", "both", values).count("docker run") == 2
    try:
        remote_script("bad image", "neo4j", values)
    except SystemExit:
        pass
    else:
        raise SystemExit("image with a space was accepted")
    try:
        resource(state, "aws_instance", "missing")
    except SystemExit as error:
        if "missing" not in str(error):
            raise
    else:
        raise SystemExit("missing state resource was accepted")
    print("migration command builder ok")


if __name__ == "__main__":
    if len(sys.argv) == 2 and sys.argv[1] == "self-test":
        self_test()
    elif len(sys.argv) == 2 and sys.argv[1] in TARGETS:
        migrate(sys.argv[1])
    else:
        raise SystemExit("Usage: run-managed-migration.py <both|neo4j|mongo|self-test>")
