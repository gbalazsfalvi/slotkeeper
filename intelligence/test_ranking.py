import unittest

import numpy as np
from ranking import weights, order, metrics, cdf, calendar


class RankingTest(unittest.TestCase):
    def test_constant_columns_favour_rules(self):
        fit = weights(np.zeros((1, 21, 3)), np.ones((1, 21)))
        self.assertEqual(fit["hybrid"], [20, 0, 0])
        self.assertEqual(fit["no_rules"], [0, 20, 0])
        self.assertTrue(all(sum(w) == 20 for w in fit.values()))

    def test_inclusive_cdf_and_neutral_ties(self):
        np.testing.assert_equal(cdf([1, 1, 3], [0, 1, 2, 3]), [0, 2 / 3, 2 / 3, 1])
        np.testing.assert_equal(order([[1, 2, 2, 1]]), [[1, 2, 0, 3]])

    def test_one_member_per_day_and_censored_cost(self):
        y = np.array([[True, False], [True, False]])
        missed = metrics(y, np.array([[1, 0], [1, 0]]), 1)
        self.assertEqual(missed["undetected"], 1)
        self.assertIsNone(missed["reviews_per_hit"])
        found = metrics(y, np.array([[1, 0], [0, 1]]), 1)
        self.assertEqual(found["delay_days"], 1)
        self.assertEqual(found["ndcg"], 0.5)

    def test_every_day_has_exact_prevalence_and_persistent_history(self):
        labels, _ = calendar(7, 10, 4)
        self.assertTrue((labels.sum(axis=1) == 10).all())
        self.assertGreaterEqual((labels[0] & labels[1]).sum(), 5)
