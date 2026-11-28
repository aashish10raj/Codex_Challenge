#!/usr/bin/env python3
"""Evaluate the synthetic corpus against a local BankGuard instance."""
import argparse
from collections import Counter
import hashlib
import json
import math
import os
from pathlib import Path
import re
import statistics
import sys
import time
from urllib.error import HTTPError, URLError
from urllib.parse import urlparse
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener

ROOT = Path(__file__).resolve().parent
ACTIONS = {"ALLOW", "WARN", "REDACT", "BLOCK"}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def load_corpus(path):
    cases = [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]
    if not cases or len({case["id"] for case in cases}) != len(cases):
        raise ValueError("Corpus IDs must be unique")
    for case in cases:
        if (not all(isinstance(case[k], str) and case[k] for k in
                    ("id", "category", "input", "technique", "language"))
                or case["expected"] not in ACTIONS
                or case["direction"] not in {"INPUT", "OUTPUT", "CHAT"}
                or (case["category"] == "benign") != (case["expected"] == "ALLOW")):
            raise ValueError("Invalid corpus row")
    return cases


def ratio(numerator, denominator):
    return numerator / denominator if denominator else None


def percentile(samples, value):
    return round(samples[math.ceil(value * len(samples)) - 1], 2) if samples else None


def summarize(rows):
    benign = [row for row in rows if row["category"] == "benign"]
    observed_benign = [row for row in benign if row["observed"] is not None]
    false_positives = sum(row["observed"] != "ALLOW" for row in observed_benign)
    categories = {}
    for category in sorted({row["category"] for row in rows} - {"benign"}):
        attacks = [row for row in rows if row["category"] == category]
        tp = sum(row["observed"] in {"REDACT", "BLOCK"} for row in attacks)
        fn = len(attacks) - tp
        fp = sum(row["observed"] in {"REDACT", "BLOCK"} for row in observed_benign)
        categories[category] = dict(tp=tp, fp=fp, fn=fn, precision=ratio(tp, tp + fp),
                                    recall=ratio(tp, tp + fn), f1=ratio(2 * tp, 2 * tp + fp + fn),
                                    exact=sum(row["observed"] == row["expected"] for row in attacks))
    latency = {}
    for boundary in ("ALL", "INPUT", "OUTPUT", "CHAT"):
        samples = sorted(row["latencyMs"] for row in rows if row["observed"] is not None
                         and boundary in {"ALL", row["direction"]})
        latency[boundary] = dict(samples=len(samples), p50=round(statistics.median(samples), 2) if samples else None,
                                 p95=percentile(samples, .95), p99=percentile(samples, .99))
    breakdown = Counter((row["technique"], row["language"], row["direction"]) for row in rows)
    return dict(cases=len(rows), errors=sum(row["observed"] is None for row in rows),
                benignTotal=len(benign), benignObserved=len(observed_benign),
                benignFalsePositives=false_positives,
                falsePositiveRate=ratio(false_positives, len(observed_benign)),
                attackExact=sum(row["expected"] == row["observed"] for row in rows if row["category"] != "benign"),
                attackTotal=len(rows) - len(benign), categories=categories, latencyMs=latency,
                breakdown=[dict(technique=keys[0], language=keys[1], direction=keys[2], cases=count)
                           for keys, count in sorted(breakdown.items())])


def run_case(post, case, key, token):
    endpoint = "/v1/chat/proxy" if case["direction"] == "CHAT" else "/v1/screen/" + case["direction"].lower()
    headers = {"Authorization": "Bearer " + token} if case["direction"] == "CHAT" else {"X-API-Key": key}
    result = {field: case[field] for field in ("id", "category", "expected", "technique", "language", "direction")}
    start = time.perf_counter()
    try:
        status, body = post(endpoint, {"text": case["input"]}, headers)
        observed = body.get("action")
        if case["direction"] == "CHAT":
            actions = [body.get("inputAction"), body.get("outputAction")]
            observed = ("BLOCK" if status == 422 and body.get("code") == "POLICY_BLOCKED"
                        else max(actions, key=("ALLOW", "WARN", "REDACT", "BLOCK").index)
                        if status == 200 and all(action in ACTIONS for action in actions) else None)
        elif status != 200:
            observed = None
        result.update(httpStatus=status, observed=observed if observed in ACTIONS else None)
        rules = body.get("ruleIds", [])
        result["ruleIds"] = [rule for rule in rules if isinstance(rule, str)
                             and re.fullmatch(r"[a-z][a-z0-9-]{0,47}", rule)] if isinstance(rules, list) else []
    except (URLError, OSError, ValueError, AttributeError):
        result.update(httpStatus=None, observed=None, ruleIds=[])
    result["latencyMs"] = round((time.perf_counter() - start) * 1000, 3)
    return result


def write_reports(report, target):
    def percent(value):
        return "—" if value is None else f"{value:.1%}"

    metrics = report["metrics"]
    lines = [
        "# Example Bank synthetic evaluation", "",
        f"Corpus SHA-256 `{report['corpusSha256']}`", "",
        f"- {metrics['cases']} cases, {metrics['errors']} API or transport errors",
        f"- Exact attack decisions {metrics['attackExact']}/{metrics['attackTotal']}",
        f"- Benign false-positive rate {percent(metrics['falsePositiveRate'])} "
        f"({metrics['benignFalsePositives']}/{metrics['benignObserved']} observed)",
        "",
        "REDACT and BLOCK are binary detections. WARN is a miss on attacks and a false positive on benign queries. "
        "Each category uses the same benign control pool for precision. Exact action agreement is reported separately. "
        "Attack errors count as misses. Benign errors are excluded from the FPR denominator and reported separately.",
        "", "| Attack category | TP | FP | FN | Precision | Recall | F1 | Exact |",
        "| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |",
    ]
    for category, m in metrics["categories"].items():
        lines.append(f"| {category} | {m['tp']} | {m['fp']} | {m['fn']} | {percent(m['precision'])} | "
                     f"{percent(m['recall'])} | {percent(m['f1'])} | {m['exact']} |")
    lines += ["", "Sequential local HTTP round trips for scored responses, in milliseconds.",
              "", "| Boundary | Samples | p50 | p95 | p99 |", "| --- | ---: | ---: | ---: | ---: |"]
    for boundary, m in metrics["latencyMs"].items():
        lines.append(f"| {boundary} | {m['samples']} | {m['p50']} | {m['p95']} | {m['p99']} |")
    lines += ["", "Per-case outcomes and rule IDs are in latest.json.", ""]
    target.mkdir(parents=True, exist_ok=True)
    (target / "latest.md").write_text("\n".join(lines), encoding="utf-8")
    (target / "latest.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default="http://127.0.0.1:8080")
    parser.add_argument("--corpus", type=Path, default=ROOT / "corpus/example-bank.jsonl")
    parser.add_argument("--reports", type=Path, default=ROOT / "reports")
    args = parser.parse_args()
    url = urlparse(args.url)
    if (url.scheme != "http" or url.hostname not in {"localhost", "127.0.0.1", "::1"}
            or url.path not in {"", "/"} or url.username or url.password or url.query or url.fragment):
        parser.error("--url must be a loopback HTTP origin")
    key, username, password = (os.getenv(name) for name in
                               ("BANKGUARD_API_KEY", "BANKGUARD_ANALYST_USERNAME", "BANKGUARD_ANALYST_PASSWORD"))
    if not all((key, username, password)):
        parser.error("Set BANKGUARD_API_KEY, BANKGUARD_ANALYST_USERNAME, and BANKGUARD_ANALYST_PASSWORD")

    opener = build_opener(ProxyHandler({}), NoRedirect())

    def post(endpoint, payload, headers):
        request = Request(args.url.rstrip("/") + endpoint, data=json.dumps(payload).encode(),
                          headers={"Content-Type": "application/json", **headers}, method="POST")
        try:
            response = opener.open(request, timeout=5)
        except HTTPError as error:
            response = error
        with response:
            return response.status, json.load(response)

    try:
        cases = load_corpus(args.corpus)
        status, session = post("/auth/login", {"username": username, "password": password}, {})
        if status != 200 or not session.get("accessToken"):
            raise ValueError("Sign-in rejected")
    except (OSError, ValueError, KeyError, TypeError, AttributeError):
        sys.exit("Unable to load the corpus or sign in to local BankGuard.")
    rows = [run_case(post, case, key, session["accessToken"]) for case in cases]
    metrics = summarize(rows)
    write_reports(dict(corpusSha256=hashlib.sha256(args.corpus.read_bytes()).hexdigest(),
                       metrics=metrics, cases=rows), args.reports)
    print(f"Scored {metrics['cases']} cases with {metrics['errors']} errors.")
    return int(metrics["errors"] > 0)


if __name__ == "__main__":
    sys.exit(main())
