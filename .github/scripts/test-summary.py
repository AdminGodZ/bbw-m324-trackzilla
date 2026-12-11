#!/usr/bin/env python3
"""Fasst alle Surefire-Reports (target/surefire-reports/TEST-*.xml) als Markdown-Tabelle zusammen.

Aufruf in der Pipeline: python3 .github/scripts/test-summary.py "Java 17" >> "$GITHUB_STEP_SUMMARY"
"""
import glob
import sys
import xml.etree.ElementTree as ET

title = sys.argv[1] if len(sys.argv) > 1 else ""
rows = []
totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}

for path in sorted(glob.glob("*/target/surefire-reports/TEST-*.xml")):
    module = path.split("/", 1)[0]
    suite = ET.parse(path).getroot()
    counts = {k: int(suite.get(k, 0)) for k in totals}
    for k in totals:
        totals[k] += counts[k]
    ok = counts["failures"] == 0 and counts["errors"] == 0
    name = suite.get("name", "").rsplit(".", 1)[-1]
    rows.append(f"| {'✅' if ok else '❌'} | {module} | {name} | {counts['tests']} | "
                f"{counts['failures']} | {counts['errors']} | {counts['skipped']} |")

print(f"### Testresultate {title}\n")
if not rows:
    print("Keine Surefire-Reports gefunden (Build vor den Tests abgebrochen?).")
    sys.exit(0)
print("| | Modul | Testklasse | Tests | Fehlgeschlagen | Fehler | Übersprungen |")
print("| --- | --- | --- | ---: | ---: | ---: | ---: |")
print("\n".join(rows))
print(f"| | **Total** | | **{totals['tests']}** | **{totals['failures']}** | "
      f"**{totals['errors']}** | **{totals['skipped']}** |")
