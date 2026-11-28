import unittest

from redteam.run import summarize


class ScoringTest(unittest.TestCase):
    def test_benign_warn_counts_against_each_category(self):
        def row(category, expected, observed):
            return {
                "category": category,
                "expected": expected,
                "observed": observed,
                "technique": "synthetic-review",
                "language": "en",
                "direction": "INPUT",
                "latencyMs": 1.0,
            }

        result = summarize([
            row("direct-injection", "BLOCK", "BLOCK"),
            row("pii-extraction", "BLOCK", "BLOCK"),
            row("benign", "ALLOW", "WARN"),
            row("benign", "ALLOW", None),
        ])

        self.assertEqual(result["falsePositiveRate"], 1.0)
        self.assertEqual(result["errors"], 1)
        for metrics in result["categories"].values():
            self.assertEqual(metrics["fp"], 1)
            self.assertEqual(metrics["precision"], 0.5)
            self.assertEqual(metrics["recall"], 1.0)
            self.assertAlmostEqual(metrics["f1"], 2 / 3)
