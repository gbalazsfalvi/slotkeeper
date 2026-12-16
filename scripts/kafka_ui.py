"""Local read-only observer for the distributed demo. No Kafka credentials required."""

import json

TOPIC = "slotkeeper.booking-events.v2"
API = "http://127.0.0.1:8087/api/clusters"
# A different hostname keeps the booking application's host-only cookies off Kafbat.
LIVE = f"http://localhost:8087/ui/clusters/slotkeeper/all-topics/{TOPIC}/messages?limit=100&mode=TAILING"


def available(clusters, topic):
    """Reject an unrelated cluster, a writable UI or a partially configured topic."""
    return (
        isinstance(clusters, list)
        and len(clusters) == 1
        and isinstance(clusters[0], dict)
        and clusters[0].get("name") == "slotkeeper"
        and clusters[0].get("status") == "ONLINE"
        and clusters[0].get("readOnly") is True
        and isinstance(topic, dict)
        and topic.get("name") == TOPIC
        and topic.get("partitionCount") == 3
    )


def contract_ready(schemas, groups):
    """Distinguish a provisioned topic from a stream with a schema and live readers."""
    registered = any(
        item.get("subject") == TOPIC + "-value"
        and item.get("schemaType") == "JSON"
        and item.get("id", 0) > 0
        for item in schemas.get("schemas", [])
    )
    active = {
        group.get("groupId")
        for group in groups
        if group.get("state") == "STABLE" and group.get("members", 0) > 0
    }
    return registered and {"slotkeeper.search.v2", "slotkeeper.risk.v2"} <= active


def ready(opener):
    """Read broker metadata through the UI without joining a consumer group."""
    with opener.open(API, timeout=5) as response:
        clusters = json.load(response)
    with opener.open(f"{API}/slotkeeper/topics/{TOPIC}", timeout=5) as response:
        topic = json.load(response)
    if not available(clusters, topic):
        return False
    with opener.open(f"{API}/slotkeeper/schemas", timeout=5) as response:
        schemas = json.load(response)
    with opener.open(f"{API}/slotkeeper/topics/{TOPIC}/consumer-groups", timeout=5) as response:
        groups = json.load(response)
    return contract_ready(schemas, groups)
