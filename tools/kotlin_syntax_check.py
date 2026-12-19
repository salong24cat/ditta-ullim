#!/usr/bin/env python3
"""Static Kotlin syntax validation using tree-sitter (Kotlin grammar)."""
import sys
from pathlib import Path

from tree_sitter import Parser
from tree_sitter_language_pack import get_language

parser = Parser(get_language("kotlin"))


def walk_errors(node, out, depth=0):
    if node.type == "ERROR" or node.is_missing:
        out.append(node)
        return
    for child in node.children:
        walk_errors(child, out, depth + 1)


def check(path: Path):
    source = path.read_bytes()
    tree = parser.parse(source)
    root = tree.root_node
    if not root.has_error:
        return []
    errors = []
    walk_errors(root, errors)
    lines = source.split(b"\n")
    report = []
    for node in errors[:12]:
        start = node.start_point[0]
        end = node.end_point[0]
        snippet = b"\n".join(lines[start : min(end + 1, start + 4)]).decode("utf-8", "replace")
        report.append(f"  line {start + 1}-{end + 1} [{node.type}]: {snippet[:300]}")
    return report


def main(paths):
    failed = 0
    for raw in paths:
        path = Path(raw)
        errors = check(path)
        if errors:
            failed += 1
            print(f"FAIL {path}")
            for line in errors:
                print(line)
        else:
            print(f"OK   {path}")
    print(f"\n{len(paths) - failed}/{len(paths)} files parsed cleanly")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
