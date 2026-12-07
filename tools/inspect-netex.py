#!/usr/bin/env python3
"""Inspect a gzip-compressed NeTEx XML snapshot without loading it all in memory."""
from __future__ import annotations

import collections
import gzip
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def local_name(tag: str) -> str:
    return tag.rsplit("}", 1)[-1]


def inspect(operator: str, archive: Path) -> int:
    counts: collections.Counter[str] = collections.Counter()
    root_tag: str | None = None
    root_attributes: dict[str, str] = {}
    samples: list[tuple[str, str]] = []

    with gzip.open(archive, "rb") as stream:
        for event, elem in ET.iterparse(stream, events=("start", "end")):
            if event == "start" and root_tag is None:
                root_tag = local_name(elem.tag)
                root_attributes = dict(elem.attrib)
                continue
            if event == "end":
                name = local_name(elem.tag)
                counts[name] += 1
                if name in {"StopPlace", "Quay", "Line", "ServiceJourney", "Operator"}:
                    identifier = elem.attrib.get("id")
                    if identifier and len(samples) < 20:
                        samples.append((name, identifier))
                elem.clear()

    print(f"operator={operator}")
    print(f"archive={archive.name}")
    print(f"xml_root={root_tag}")
    print(f"root_attributes={root_attributes}")
    print("element_counts=" + ", ".join(
        f"{name}:{count}" for name, count in counts.most_common(40)
    ))
    print("sample_identifiers=" + repr(samples))
    if root_tag is None:
        print("ERROR: XML document is empty", file=sys.stderr)
        return 1
    if root_tag not in {"PublicationDelivery", "CompositeFrame", "NeTEx"}:
        print(f"WARNING: unexpected NeTEx root element: {root_tag}", file=sys.stderr)
    return 0


def main() -> int:
    if len(sys.argv) != 3:
        print("Usage: inspect-netex.py <ATB|TEB> <snapshot.xml.gz>", file=sys.stderr)
        return 2
    archive = Path(sys.argv[2])
    if not archive.is_file():
        print(f"ERROR: archive not found: {archive}", file=sys.stderr)
        return 2
    try:
        return inspect(sys.argv[1], archive)
    except (OSError, EOFError, ET.ParseError) as exc:
        print(f"ERROR: cannot inspect {archive}: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
