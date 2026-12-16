"""Check readiness against the Kafbat response without starting Docker."""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import kafka_ui


class KafkaUiTest(unittest.TestCase):
    def setUp(self):
        self.cluster = {"name": "slotkeeper", "status": "ONLINE", "readOnly": True}
        self.topic = {"name": "slotkeeper.booking-analytics.v1", "partitionCount": 3}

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
