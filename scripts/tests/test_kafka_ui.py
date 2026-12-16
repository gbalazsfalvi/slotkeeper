"""Check readiness against the Kafbat response without starting Docker."""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import kafka_ui


class KafkaUiTest(unittest.TestCase):
    def setUp(self):
        self.cluster = {"name": "slotkeeper", "status": "ONLINE", "readOnly": True}
        self.topic = {"name": "slotkeeper.booking-events.v2", "partitionCount": 3}

    def test_requires_both_stable_readers_and_the_registered_json_subject(self):
        schemas = {
            "schemas": [{"subject": kafka_ui.TOPIC + "-value", "schemaType": "JSON", "id": 1}]
        }
        groups = [
            {"groupId": "slotkeeper." + name + ".v2", "state": "STABLE", "members": 2}
            for name in ("search", "risk")
        ]
        self.assertTrue(kafka_ui.contract_ready(schemas, groups))
        self.assertFalse(kafka_ui.contract_ready({"schemas": []}, groups))
        self.assertFalse(
            kafka_ui.contract_ready(
                {"schemas": [dict(schemas["schemas"][0], schemaType="AVRO")]}, groups
            )
        )
        self.assertFalse(kafka_ui.contract_ready(schemas, groups[:1]))
        self.assertFalse(kafka_ui.contract_ready(schemas, [groups[0], dict(groups[1], members=0)]))
        self.assertFalse(
            kafka_ui.contract_ready(schemas, [groups[0], dict(groups[1], state="EMPTY")])
        )

    def test_requires_an_owned_read_only_cluster(self):
        for clusters in (
            [],
            [self.cluster, self.cluster],
            [dict(self.cluster, readOnly=False)],
            [dict(self.cluster, name="another")],
            [dict(self.cluster, status="offline")],
        ):
            self.assertFalse(kafka_ui.available(clusters, self.topic))

    def test_requires_all_three_partitions_of_the_analytics_topic(self):
        self.assertTrue(kafka_ui.available([self.cluster], self.topic))
        for changed in ({"partitionCount": 2}, {"name": "other"}):
            self.assertFalse(kafka_ui.available([self.cluster], self.topic | changed))
