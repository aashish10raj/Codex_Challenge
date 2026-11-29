import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from redteam.gate import ROOT, threshold


class AcceptanceGateTest(unittest.TestCase):
    def run_gate(self, **updates):
        metrics = {
            "attackExact": 90,
            "attackTotal": 100,
            "benignFalsePositives": 5,
            "benignTotal": 100,
            "benignObserved": 100,
            "errors": 0,
        }
        with tempfile.TemporaryDirectory() as temp:
            report = Path(temp) / "report.json"
            report.write_text(json.dumps({"metrics": metrics | updates}))
            return subprocess.run([sys.executable, str(ROOT / "redteam/gate.py"), str(report)],
                                  capture_output=True, text=True)

    def test_exact_target_passes(self):
        self.assertEqual(self.run_gate().returncode, 0)

    def test_recall_and_false_positive_violations_fail_independently(self):
        for update in (dict(attackExact=89), dict(benignFalsePositives=6)):
            with self.subTest(update=update):
                self.assertEqual(self.run_gate(**update).returncode, 1)

    def test_api_errors_and_missing_denominator_fail(self):
        self.assertEqual(self.run_gate(errors=1).returncode, 1)
        self.assertEqual(self.run_gate(attackExact=0, attackTotal=0).returncode, 1)

    def test_missing_threshold_is_invalid(self):
        with self.assertRaises(ValueError):
            threshold("| Other measure | ≥90% |", "Detection recall on the red-team corpus", "≥")
