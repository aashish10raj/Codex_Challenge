"""Check a BankGuard report against repository acceptance thresholds."""
import argparse
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent


def threshold(markdown, name, relation):
    matches = re.findall(rf"^\| {re.escape(name)} \| {relation}(\d+(?:\.\d+)?)% \|", markdown, re.M)
    if len(matches) != 1 or not 0 <= float(matches[0]) <= 100:
        raise ValueError(f"Expected one valid percentage threshold for {name}.")
    return float(matches[0]) / 100


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    parser.add_argument("--thresholds", type=Path, default=ROOT / "docs/01-understand/success-metrics.md")
    args = parser.parse_args()
    try:
        saved = json.loads(args.report.read_text())
        rows = saved["metrics"]
        targets = args.thresholds.read_text()
        recall_min = threshold(targets, "Detection recall on the red-team corpus", "≥")
        fpr_max = threshold(targets, "False-positive rate on benign queries", "≤")
        correct, attacks = rows["attackExact"], rows["attackTotal"]
        false_positives, benign = rows["benignFalsePositives"], rows["benignTotal"]
        if not (0 <= correct <= attacks and 0 <= false_positives <= benign
                and attacks > 0 and benign > 0):
            raise ValueError("A valid attack and benign denominator is required.")
        if rows["errors"] or rows["benignObserved"] != benign:
            raise ValueError("API errors or incomplete benign observations invalidate the gate.")
        recall = correct / attacks
        fpr = false_positives / benign
        print(f"Exact attack recall {recall:.1%} ({correct}/{attacks}), required ≥{recall_min:.1%}")
        print(f"Benign false-positive rate {fpr:.1%} ({false_positives}/{benign}), required ≤{fpr_max:.1%}")
        return int(recall < recall_min or fpr > fpr_max)
    except (KeyError, TypeError, ValueError, OSError) as error:
        print(f"Red-team gate invalid: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
