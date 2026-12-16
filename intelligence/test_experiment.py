"""Protocol invariants independent of observed performance."""
import random
import unittest
import numpy as np
from experiment import episode, threshold, snapshots, SCENARIOS

class ProtocolTest(unittest.TestCase):
    def test_ties_do_not_blow_the_budget(self):
        x = np.array([0]*98+[1]*2)
        self.assertFalse((x >= threshold(x)).any())

    def test_hold_policy_and_bridge(self):
        episodes = [episode(random.Random(i), name) for name in SCENARIOS for i in range(25)]
        for stream in episodes:
            holds = [int(x.split(',')[0]) for x in stream.split() if 'HOLD_CREATED' in x]
            self.assertTrue(all(b-a > 600 for a,b in zip(holds,holds[3:])))
        result = snapshots(episodes)
        self.assertEqual(result.shape, (len(episodes),6,14))
        self.assertTrue(np.all(result[:,:,1]+result[:,:,2] <= result[:,:,0]))

if __name__ == "__main__":
    unittest.main()
