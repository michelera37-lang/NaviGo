#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <operator> <gz-file>" >&2
  exit 2
fi

operator="$1"
archive="$2"

python3 - "$operator" "$archive" <<'PY'
import collections
import gzip
import sys
import xml.etree.ElementTree as ET

operator, archive = sys.argv[1:3]
counts = collections.Counter()
root_tag = None
root_attributes = {}
sample_ids = []

with gzip.open(archive, "rb") as stream:
    # iterparse keeps memory usage bounded for large NeTEx documents.
    for event, elem in ET.iterparse(stream, events=("start", "end")):
        if event == "start" and root_tag is None:
            root_tag = elem.tag
            root_attributes = dict(elem.attrib)
        if event == "end":
            local = elem.tag.rsplit("}", 1)[-1]
            counts[local] += 1
            if local in {"StopPlace", "Quay", "Line", "ServiceJourney", "Operator"}:
                identifier = elem.attrib.get("id")
                if identifier and len(sample_ids) < 12:
                    sample_ids.append((local, identifier))
            elem.clear()

print(f"operator={operator}")
print(f"xml_root={root_tag}")
print(f"root_attributes={root_attributes}")
print("element_counts=" + ", ".join(f"{k}:{v}" for k, v in counts.most_common(30)))
print("sample_identifiers=" + repr(sample_ids))

required = {"StopPlace", "Line"}
missing = sorted(required - counts.keys())
if missing:
    print("WARNING: expected NeTEx element names not found: " + ", ".join(missing))
PY
