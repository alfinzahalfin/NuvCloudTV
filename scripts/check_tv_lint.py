"""Report inherited lint errors separately from errors on changed lines."""
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

base, report = sys.argv[1:]
if base == "0" * 40:
    base = "HEAD^"
patch = subprocess.check_output(
    ["git", "diff", "--no-renames", "--unified=0", base, "HEAD", "--", "app"],
    text=True, errors="replace",
)
changes = {}
for line in patch.splitlines():
    if line.startswith("+++ b/"):
        ranges = changes.setdefault(line[6:], [])
    elif line.startswith("@@ "):
        start, count = re.search(r"\+(\d+)(?:,(\d+))? @@", line).groups()
        ranges.append(range(int(start), int(start) + int(count or 1)))

errors = new = 0
for issue in ET.parse(report).iter("issue"):
    if issue.get("severity") not in ("Error", "Fatal"):
        continue
    errors += 1
    for location in issue.findall("location"):
        path = Path(location.attrib["file"])
        if path.is_absolute():
            path = path.relative_to(Path.cwd())
        elif path.parts[0] != "app":
            path = Path("app") / path
        number = int(location.get("line", "0"))
        spans = changes.get(path.as_posix(), [])
        if spans and (not number or any(number in span for span in spans)):
            new += 1
            print(f"{path}:{number} {issue.get('id')} {issue.get('message')}")
            break
print(f"Lint errors on changed lines: {new} of {errors} total")
sys.exit(int(new != 0))
