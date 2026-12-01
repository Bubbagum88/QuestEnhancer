#!/usr/bin/env python3
"""Fails if a switch's default in the hooks differs from the Manager's.

The Manager shows preferenceDefault / valueDefault from tweaks.json until a switch is
saved; the hooks read preferences.getBoolean/getInt("key", default). If the two
differ, the Manager shows one thing while the hooks do another (as the dock debug bar
once did). Also fails if a hook reads a switch with two different defaults, or reads a
key the Manager doesn't have, or the Manager has a switch no hook reads.

Run: python3 tools/check_defaults.py   (from the repository root)
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/java/org/codeberg/anonymous950/questenhancer"
CATALOG = ROOT / "app/src/main/assets/catalog/tweaks.json"

# preferences.getBoolean("key", default) / getInt, possibly over several lines
READ = re.compile(r'preferences\s*\.\s*get(Boolean|Int)\(\s*"([^"]+)"\s*,\s*([^)\s]+)\s*\)')
CONST = re.compile(r'\bconst\s+val\s+(\w+)\s*=\s*(-?\d+)\b')


def code_defaults():
    consts = {}
    files = [p for p in SRC.rglob("*.kt") if "manager" not in p.parts]
    for p in files:
        for name, value in CONST.findall(p.read_text()):
            consts[name] = int(value)
    reads = {}
    for p in files:
        for kind, key, raw in READ.findall(p.read_text()):
            if kind == "Boolean":
                if raw not in ("true", "false"):
                    sys.exit(f"{p.name}: default of {key} is not a literal: {raw}")
                value = raw == "true"
            else:
                name = raw.split(".")[-1]
                value = int(raw) if re.fullmatch(r"-?\d+", raw) else consts.get(name)
                if value is None:
                    sys.exit(f"{p.name}: default of {key} is unknown: {raw}")
            reads.setdefault(key, set()).add((kind, value, p.name))
    return reads


def catalog_defaults():
    out = {}

    def walk(o):
        if isinstance(o, dict):
            if o.get("preference"):
                if o.get("type") == "slider":
                    out[o["preference"]] = ("Int", o.get("valueDefault", 0))
                else:
                    out[o["preference"]] = ("Boolean", o.get("preferenceDefault", False))
            for v in o.values():
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)

    walk(json.loads(CATALOG.read_text()))
    return out


def main():
    reads, catalog = code_defaults(), catalog_defaults()
    errors = []
    for key, found in sorted(reads.items()):
        values = {(k, v) for k, v, _ in found}
        where = ", ".join(sorted({f for _, _, f in found}))
        if len(values) > 1:
            errors.append(f"{key}: the hooks read it with different defaults {sorted(values)} ({where})")
            continue
        if key not in catalog:
            errors.append(f"{key}: read by the hooks ({where}) but not in tweaks.json")
            continue
        if values != {catalog[key]}:
            errors.append(f"{key}: hooks default {values.pop()[1]} ({where}), Manager default {catalog[key][1]}")
    for key in sorted(set(catalog) - set(reads)):
        errors.append(f"{key}: in tweaks.json but no hook reads it")
    for key in sorted(reads):
        if not any(key in e for e in errors):
            print(f"ok  {key} = {catalog[key][1]}")
    for e in errors:
        print(f"FAIL {e}")
    sys.exit(1 if errors else 0)


if __name__ == "__main__":
    main()
