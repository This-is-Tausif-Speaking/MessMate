#!/usr/bin/env python3
"""Append a short lint summary to the GitHub Actions job summary.

Lint is configured with abortOnError = false, so this keeps its findings visible in CI
without failing the build.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

paths = glob.glob("app/build/reports/lint-results-debug.xml")
if not paths:
    print("No lint XML report found.")
    sys.exit(0)

root = ET.parse(paths[0]).getroot()
issues = root.findall("issue")
errors = [i for i in issues if i.get("severity") == "Error"]
warnings = [i for i in issues if i.get("severity") == "Warning"]

lines = [
    "### Lint (debug)",
    "",
    f"- Errors: {len(errors)}",
    f"- Warnings: {len(warnings)}",
    "",
]
for issue in errors[:25]:
    location = issue.find("location")
    where = ""
    if location is not None:
        where = f"{os.path.basename(location.get('file', ''))}:{location.get('line', '')}"
    lines.append(f"- **{issue.get('id')}** {where} - {issue.get('message')}")
if len(errors) > 25:
    lines.append(f"- ... and {len(errors) - 25} more")

summary = os.environ.get("GITHUB_STEP_SUMMARY")
if summary:
    with open(summary, "a", encoding="utf-8") as out:
        out.write("\n".join(lines) + "\n")
else:
    print("\n".join(lines))
