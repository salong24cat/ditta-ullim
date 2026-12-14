#!/usr/bin/env python3
"""Kotlin local-function declaration-order check.

Kotlin resolves a *local* function (a `fun` declared inside another function body) only from the
line it is declared onwards. A call higher up in the same body fails to compile with
"Unresolved reference: <name>". javac-style checks and tree-sitter parsing both miss this rule,
so it is verified here from the brace structure of each file.

Class/object members are exempt: their declaration order does not matter.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

FUN_DECL = re.compile(
    r"^(?P<indent>[ \t]*)"
    r"(?:(?:private|internal|public|protected|suspend|inline|operator|override|open|tailrec|external|actual|expect|const)\s+)*"
    r"fun\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(?P<name>[A-Za-z_][A-Za-z0-9_]*)\s*\("
)
TYPE_HEAD = re.compile(r"\b(class|interface|object)\b")
TYPE_DECL = re.compile(
    r"^[ \t]*"
    r"(?:(?:private|internal|public|protected|abstract|open|sealed|data|enum|annotation|inline|value|expect|actual|companion|inner|final)\s+)*"
    r"(?:fun\s+)?(class|interface|object)\b",
    re.MULTILINE,
)


def strip_comments_and_strings(text: str) -> str:
    """Blanks comments and string literals while keeping line/column layout."""
    out = []
    i = 0
    n = len(text)
    state = None
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if state is None:
            if ch == "/" and nxt == "/":
                state = "line"
                out.extend("  ")
                i += 2
                continue
            if ch == "/" and nxt == "*":
                state = "block"
                out.extend("  ")
                i += 2
                continue
            if text[i : i + 3] == '"""':
                state = "raw"
                out.extend("   ")
                i += 3
                continue
            if ch == '"':
                state = "string"
                out.append(" ")
                i += 1
                continue
            out.append(ch)
            i += 1
            continue
        if state == "line":
            out.append("\n" if ch == "\n" else " ")
            if ch == "\n":
                state = None
            i += 1
            continue
        if state == "block":
            if ch == "*" and nxt == "/":
                state = None
                out.extend("  ")
                i += 2
                continue
            out.append("\n" if ch == "\n" else " ")
            i += 1
            continue
        if state == "string":
            if ch == "\\":
                out.extend("  ")
                i += 2
                continue
            if ch == '"':
                state = None
            out.append("\n" if ch == "\n" else " ")
            i += 1
            continue
        if state == "raw":
            if text[i : i + 3] == '"""':
                state = None
                out.extend("   ")
                i += 3
                continue
            out.append("\n" if ch == "\n" else " ")
            i += 1
            continue
    return "".join(out)


def type_body_braces(text: str):
    """Offsets of `{` that open a class/interface/object body.

    A type is recognised from the declaration line and matched to the first `{` that follows at
    paren depth 0, so a lambda in a default parameter value (`= {}`) cannot be mistaken for it.
    """
    offsets = set()
    for decl in TYPE_DECL.finditer(text):
        start = decl.end()
        depth = 0
        for offset in range(start, min(len(text), start + 4000)):
            ch = text[offset]
            if ch in "([":
                depth += 1
            elif ch in ")]":
                depth = max(0, depth - 1)
            elif ch == "{" and depth == 0:
                offsets.add(offset)
                break
            elif depth == 0 and ch in ";}":
                break
            elif depth == 0 and ch == "\n":
                rest = text[offset + 1 : offset + 40].lstrip()
                if rest and rest[0] not in ":,{(":
                    break
    return offsets


def build_line_offsets(text: str):
    offsets = [0]
    for index, ch in enumerate(text):
        if ch == "\n":
            offsets.append(index + 1)
    return offsets


def check_file(path: Path):
    raw = path.read_text(encoding="utf-8")
    cleaned = strip_comments_and_strings(raw)
    line_offsets = build_line_offsets(cleaned)
    lines = cleaned.splitlines()

    problems = []
    stack = []  # each entry: (kind, open_offset)
    head = ""
    type_braces = type_body_braces(cleaned)

    for line_index, line in enumerate(lines):
        line_start = line_offsets[line_index]
        decl = FUN_DECL.match(line)
        if decl:
            name = decl.group("name")
            # Local only when the innermost open block is a function/lambda body.
            if stack and stack[-1][0] == "block":
                body_start = stack[-1][1]
                decl_offset = line_start + decl.start()
                before = cleaned[body_start:decl_offset]
                call = re.compile(r"(?<![\w.])" + re.escape(name) + r"\s*(?:<[^>]*>)?\s*\(")
                match = call.search(before)
                if match:
                    call_line = cleaned.count("\n", 0, body_start + match.start()) + 1
                    problems.append(
                        f"{path.relative_to(ROOT)}:{call_line}: '{name}' is called before its local "
                        f"declaration on line {line_index + 1}"
                    )
        for column, ch in enumerate(line):
            if ch == "{":
                kind = "type" if (line_start + column) in type_braces or TYPE_HEAD.search(head) else "block"
                stack.append((kind, line_start + column))
                head = ""
            elif ch == "}":
                if stack:
                    stack.pop()
                head = ""
            else:
                head += ch
        head += "\n"
        if head.count("\n") > 8:  # keep the look-behind window small
            head = head[-400:]
    return problems


def main():
    files = sorted((ROOT / "app/src").rglob("*.kt"))
    failures = 0
    for path in files:
        problems = check_file(path)
        if problems:
            failures += len(problems)
            print(f"FAIL {path.relative_to(ROOT)}")
            for problem in problems:
                print(f"  - {problem}")
    print(f"\nchecked {len(files)} files, {failures} local-function order problem(s)")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
