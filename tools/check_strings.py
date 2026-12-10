#!/usr/bin/env python3
"""Check Android string resources against the default locale."""

from collections import Counter
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET


RES = Path(__file__).resolve().parents[1] / "app/src/main/res"
# CLDR cardinal categories for the locales used by this app. Quantity selection
# is done by Android; this table only checks the available translations.
QUANTITIES = {
    "values": "one other",
    "values-ar": "zero one two few many other",
    "values-de": "one other",
    "values-es": "one many other",
    "values-fil": "one other",
    "values-fr": "one many other",
    "values-hi": "one other",
    "values-in": "other",
    "values-ja": "other",
    "values-ko": "other",
    "values-pt-rBR": "one many other",
    "values-zh-rCN": "other",
    "values-zh-rTW": "other",
}
# Match Java Formatter tokens, including argument index, flags, width and
# precision. Keep each token verbatim; translations may reorder arguments.
FORMAT = re.compile(r"%(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?(?:[tT][a-zA-Z]|[a-zA-Z%])")


def placeholders(element):
    return Counter(FORMAT.findall("".join(element.itertext())))


def load(path):
    root = ET.parse(path).getroot()
    if root.tag != "resources":
        raise ValueError("expected a <resources> root")
    entries = {}
    for entry in root:
        name = entry.get("name")
        if not name or name in entries:
            raise ValueError(f"missing or duplicate resource name: {name!r}")
        if entry.tag == "string":
            slots = {None: placeholders(entry)}
        elif entry.tag == "plurals":
            slots = {}
            for item in entry:
                quantity = item.get("quantity")
                if item.tag != "item" or not quantity or quantity in slots:
                    raise ValueError(f"{name}: invalid or duplicate plural quantity {quantity!r}")
                slots[quantity] = placeholders(item)
            required = set(QUANTITIES[path.parent.name].split())
            if slots.keys() != required:
                missing = sorted(required - slots.keys())
                extra = sorted(slots.keys() - required)
                raise ValueError(f"{name}: plural quantities missing {missing}, extra {extra}")
        else:
            raise ValueError(f"{name}: unexpected resource type {entry.tag!r}")
        entries[name] = (entry.tag, slots)
    return entries


def compare(base, localized):
    for name in sorted(base.keys() - localized.keys()):
        yield f"missing key: {name}"
    for name in sorted(localized.keys() - base.keys()):
        yield f"extra key: {name}"
    for name in sorted(base.keys() & localized.keys()):
        kind, expected = base[name]
        actual_kind, actual = localized[name]
        if kind != actual_kind:
            yield f"{name}: expected {kind}, got {actual_kind}"
            continue
        for slot, tokens in actual.items():
            # Match the default item with this quantity when it exists;
            # English has no zero/two/few/many, so use its 'other' for those.
            reference = expected[slot] if slot in expected else expected["other"]
            if tokens != reference:
                label = name if slot is None else f"{name}[{slot}]"
                yield f"{label}: expected {dict(reference)}, got {dict(tokens)}"


def main():
    default = RES / "values/strings.xml"
    expected = {RES / qualifier / "strings.xml" for qualifier in QUANTITIES}
    actual = set(RES.glob("values*/strings.xml"))
    failed = False
    for path in sorted(expected - actual):
        print(f"FAIL {path.relative_to(RES)}: file missing")
        failed = True
    try:
        base = load(default)
    except (ET.ParseError, ValueError, OSError) as exc:
        print(f"FAIL values/strings.xml: {exc}")
        return 1
    passed = 0
    for path in sorted(actual, key=lambda path: (path != default, path)):
        label = path.relative_to(RES)
        if path.parent.name not in QUANTITIES:
            print(f"FAIL {label}: no cardinal plural rules configured")
            failed = True
            continue
        try:
            entries = base if path == default else load(path)
        except (ET.ParseError, ValueError, OSError) as exc:
            print(f"FAIL {label}: {exc}")
            failed = True
            continue
        issues = list(compare(base, entries))
        if issues:
            failed = True
            for issue in issues:
                print(f"FAIL {label}: {issue}")
        else:
            passed += 1
            plural_count = sum(kind == "plurals" for kind, _ in entries.values())
            print(f"OK {label} ({len(entries)} keys, {plural_count} plurals)")
    print(f"{passed}/{len(expected | actual)} files passed (XML, keys, plural quantities, placeholders).")
    return int(failed)


if __name__ == "__main__":
    sys.exit(main())
