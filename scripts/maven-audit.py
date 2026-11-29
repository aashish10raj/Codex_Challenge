"""Query OSV with Maven dependency:list coordinates and flag unreviewed matches."""
import json
from pathlib import Path
import subprocess
import sys

# Security review SEC-06 documents why these unused Spring MVC features are accepted temporarily.
ACCEPTED = {
    ("org.springframework:spring-webmvc", "6.2.19", "GHSA-j9f9-w8pj-32f8"),
    ("org.springframework:spring-webmvc", "6.2.19", "GHSA-pc63-qcmh-9cmg"),
}


def main():
    coordinates = set()
    for line in Path(sys.argv[1]).read_text().splitlines():
        fields = line.strip().split(" -- ", 1)[0].split(":")
        if len(fields) >= 5 and fields[-1] in {"compile", "runtime", "test", "provided", "system"}:
            coordinates.add((":".join(fields[:2]), fields[-2]))
    if not coordinates:
        sys.exit("Maven dependency inventory was empty.")
    packages = sorted(coordinates)
    query = {"queries": [{"package": {"ecosystem": "Maven", "name": name}, "version": version}
                         for name, version in packages]}
    response = subprocess.check_output([
        "curl", "--fail", "--silent", "--show-error", "--retry", "2", "--max-time", "45",
        "-H", "Content-Type: application/json", "--data-binary", "@-", "https://api.osv.dev/v1/querybatch",
    ], input=json.dumps(query).encode())
    results = json.loads(response)["results"]
    if len(results) != len(packages):
        sys.exit("OSV returned an incomplete response.")
    print(f"Checked {len(packages)} resolved Maven coordinates.")
    unreviewed = 0
    for (name, version), result in zip(packages, results):
        for advisory in result.get("vulns", []):
            key = name, version, advisory["id"]
            if key in ACCEPTED:
                print("Documented exception", *key)
            else:
                print("Unreviewed advisory", *key)
                unreviewed += 1
    return int(bool(unreviewed))


if __name__ == "__main__":
    sys.exit(main())
