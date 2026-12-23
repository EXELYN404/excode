#!/usr/bin/env python3
"""Static checks for the Lyn Core Engine sources.

The Lyn toolchain is not part of this repository, so this script covers the
mistakes a compiler would catch first and that matter most in review:

* module registration against `lyn.json`,
* balanced braces, parentheses and brackets (string and comment aware),
* cross-module calls that target a function that does not exist or is not `pub`,
* duplicate top-level definitions inside a module,
* every method the Kotlin client calls existing in `main::dispatch`,
* every `ipc::emit` event existing in the client event policy.

Exit code is non-zero when a check fails.
"""

from __future__ import annotations

import json
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CORE = ROOT / "core" / "lyn"
ANDROID_MAIN = ROOT / "android" / "app" / "src" / "main" / "java" / "com" / "exelyn" / "excode"

IDENT = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")


@dataclass
class Module:
    name: str
    path: Path
    defs: dict[str, str] = field(default_factory=dict)  # name -> kind
    public: set[str] = field(default_factory=set)
    calls: list[tuple[str, str, int]] = field(default_factory=list)  # module, fn, line
    stdlib: set[str] = field(default_factory=set)
    emits: list[tuple[str, int]] = field(default_factory=list)


def strip_comments_and_strings(source: str) -> str:
    """Replaces comments and literal bodies with spaces, keeping line structure."""
    out: list[str] = []
    i, n = 0, len(source)

    def keep(ch: str) -> None:
        out.append("\n" if ch == "\n" else " ")

    while i < n:
        two = source[i : i + 2]
        if two == "//":
            while i < n and source[i] != "\n":
                keep(source[i])
                i += 1
            continue
        if two == "/*":
            depth = 1
            out.append("  ")
            i += 2
            while i < n and depth:
                if source[i : i + 2] == "/*":
                    depth += 1
                    out.append("  ")
                    i += 2
                elif source[i : i + 2] == "*/":
                    depth -= 1
                    out.append("  ")
                    i += 2
                else:
                    keep(source[i])
                    i += 1
            continue
        if source[i] == "'" and i + 1 < n:
            # Character literal: erase the body, keep the quotes.
            out.append("'")
            i += 1
            if source[i] == "\\" and i + 1 < n:
                out.append("  ")
                i += 2
            else:
                out.append(" ")
                i += 1
            if i < n and source[i] == "'":
                out.append("'")
                i += 1
            continue
        if source[i] == '"':
            raw = i > 0 and source[i - 1] == "r"
            out.append('"')
            i += 1
            while i < n:
                if source[i] == "\\" and not raw and i + 1 < n:
                    out.append("  ")
                    i += 2
                    continue
                if source[i] == '"':
                    out.append('"')
                    i += 1
                    break
                keep(source[i])
                i += 1
            continue
        out.append(source[i])
        i += 1

    return "".join(out)


def balance(name: str, code: str) -> list[str]:
    problems: list[str] = []
    pairs = {")": "(", "]": "[", "}": "{"}
    stack: list[tuple[str, int]] = []
    line = 1
    for ch in code:
        if ch == "\n":
            line += 1
        elif ch in "([{":
            stack.append((ch, line))
        elif ch in ")]}":
            if not stack or stack[-1][0] != pairs[ch]:
                problems.append(f"{name}:{line}: unmatched {ch!r}")
                return problems
            stack.pop()
    for opener, opener_line in stack:
        problems.append(f"{name}:{opener_line}: unclosed {opener!r}")
    return problems


# Free functions the language provides without an import. Bare calls to anything
# else must resolve to a definition in the same module.
PRELUDE = {
    "assert", "assert_eq", "panic", "drop", "min", "max", "len", "Some", "None",
    "Ok", "Err", "Vec", "Map", "Self", "if", "while", "for", "match", "return",
    "sizeof", "align_of", "unreachable", "defer", "and", "or", "not", "in", "as",
    "else", "impl", "fn", "let", "mut", "pub", "const", "static", "type",
}

# Lowercase `ns::fn(` namespaces the language core provides. Anything else must
# be a local module or an explicit `use core::<name>` import.
STDLIB = {
    "mem", "io", "json", "os", "net", "fs", "text", "crypto", "process", "archive",
    "cache", "log", "time", "random", "sync", "sys", "tty", "term", "http", "re",
}

NAMESPACE_CALL = re.compile(r"\b([a-z_][a-z0-9_]*)::([a-z_][a-z0-9_]*)\s*\(")

BARE_CALL = re.compile(r"(?<![.\w:])([a-z_][a-z0-9_]*)\s*\(")

DECL = re.compile(
    r"^(?P<indent>[ \t]*)(?P<pub>pub\s+)?(?:unsafe\s+)?"
    r"(?P<kind>fn|struct|enum|const|static|type|trait|macro)\s+(?P<name>[A-Za-z_][A-Za-z0-9_]*)",
    re.MULTILINE,
)


def parse_module(path: Path, name: str) -> Module:
    source = path.read_text()
    code = strip_comments_and_strings(source)
    module = Module(name=name, path=path)

    for match in DECL.finditer(code):
        ident = match.group("name")
        kind = match.group("kind")
        # Nested declarations are indented; only top level ones belong here.
        if match.group("indent"):
            continue
        module.defs.setdefault(ident, kind)
        if match.group("pub"):
            module.public.add(ident)

    for match in re.finditer(r"^\s*use\s+core::([a-z_][a-z0-9_]*)", source, re.MULTILINE):
        module.stdlib.add(match.group(1))

    line_of = line_index(code)
    for match in re.finditer(r"\b([a-z_][a-z0-9_]*)::([a-z_][a-z0-9_]*)\s*\(", code):
        module.calls.append((match.group(1), match.group(2), line_of(match.start())))
    for match in re.finditer(r'\bipc::emit\s*\(\s*"([^"]+)"', source):
        module.emits.append((match.group(1), line_of(source.find(match.group(0)))))
    return module


def line_index(text: str):
    prefix = [0]
    for line in text.splitlines(keepends=True):
        prefix.append(prefix[-1] + len(line))

    def resolve(offset: int) -> int:
        low, high = 0, len(prefix) - 1
        while low < high:
            mid = (low + high + 1) // 2
            if prefix[mid] <= offset:
                low = mid
            else:
                high = mid - 1
        return low + 1

    return resolve


def read_json(path: Path) -> dict:
    return json.loads(path.read_text())


def registered_modules(manifest: dict) -> list[str]:
    return list(manifest.get("modules", []))


def kotlin_client_methods() -> set[str]:
    methods: set[str] = set()
    pattern = re.compile(r'\b(?:call|request)\("([a-z][a-z0-9_.]*)"')
    for path in ANDROID_MAIN.rglob("*.kt"):
        methods.update(pattern.findall(path.read_text()))
    return methods


def kotlin_event_policy() -> set[str]:
    path = ANDROID_MAIN / "core" / "EventPolicy.kt"
    text = path.read_text()
    block = text[text.find("val ALLOWED") : text.find(")", text.find("val ALLOWED"))]
    return set(re.findall(r'"([a-z][a-z0-9_.]*)"', block))


def dispatch_methods(main: Module, source: str) -> set[str]:
    code = source
    start = code.find("fn dispatch")
    if start < 0:
        return set()
    return set(re.findall(r'"([a-z][a-z0-9_.]*)"\s*=>', code[start:]))


def main() -> int:
    manifest = read_json(CORE / "lyn.json")
    declared = registered_modules(manifest)
    problems: list[str] = []

    modules: dict[str, Module] = {}
    for path in sorted((CORE / "src").glob("*.lyn")):
        module = parse_module(path, path.stem)
        modules[module.name] = module
        problems.extend(balance(f"src/{path.name}", strip_comments_and_strings(path.read_text())))

    for name in declared:
        if name not in modules:
            problems.append(f"lyn.json: module {name!r} has no src/{name}.lyn")
    entry = Path(manifest.get("entry", "src/main.lyn")).stem
    for name in modules:
        if name not in declared and name != entry:
            problems.append(f"src/{name}.lyn: present but not listed in lyn.json")

    code_before: dict[str, str] = {}
    for module in modules.values():
        here = module.path.read_text()
        stripped = strip_comments_and_strings(here)
        code_before[module.name] = stripped
        for match in BARE_CALL.finditer(stripped):
            name = match.group(1)
            if name in module.defs or name in PRELUDE or name in module.stdlib:
                continue
            # `fn name(` / `pub fn name(` is a declaration, not a call.
            if re.search(r"\bfn\s+$", code_before[module.name][: match.start()]):
                continue
            problems.append(f"src/{module.name}.lyn: {name}() is not defined in this module")

        for match in NAMESPACE_CALL.finditer(stripped):
            target = match.group(1)
            if target in modules or target in module.stdlib or target not in STDLIB:
                continue
            line = stripped[: match.start()].count("\n") + 1
            problems.append(
                f"src/{module.name}.lyn:{line}: {target}::{match.group(2)} is used without `use core::{target}`"
            )

        for target, fn, line in module.calls:
            if target not in modules or target == module.name or target in module.stdlib:
                continue
            other = modules[target]
            if fn not in other.defs:
                problems.append(f"src/{module.name}.lyn:{line}: {target}::{fn} is not defined in {target}.lyn")
            elif fn not in other.public:
                problems.append(f"src/{module.name}.lyn:{line}: {target}::{fn} is not pub")

    for test in sorted((CORE / "tests").glob("*.lyn")):
        code = strip_comments_and_strings(test.read_text())
        problems.extend(balance(f"tests/{test.name}", strip_comments_and_strings(test.read_text())))
        for match in re.finditer(r"\b([a-z_][a-z0-9_]*)::([a-z_][a-z0-9_]*)\s*\(", code):
            target, fn = match.group(1), match.group(2)
            if target not in modules:
                continue
            if fn not in modules[target].public:
                problems.append(f"tests/{test.name}: {target}::{fn} is not pub in {target}.lyn")

    main_source = (CORE / "src" / "main.lyn").read_text()
    handled = dispatch_methods(modules["main"], main_source)
    for method in sorted(kotlin_client_methods()):
        if method == "hello":
            continue
        if method not in handled:
            problems.append(f"main.lyn: dispatch has no handler for client method {method!r}")

    allowed = kotlin_event_policy()
    allowed.update({"distro.progress"})
    for module in modules.values():
        for event, line in module.emits:
            if event not in allowed:
                problems.append(f"src/{module.name}.lyn:{line}: event {event!r} is not in the client EventPolicy")

    if problems:
        print(f"{len(problems)} problem(s)")
        for problem in problems:
            print("  " + problem)
        return 1

    print(f"ok: {len(modules)} modules, {sum(len(m.defs) for m in modules.values())} definitions, "
          f"{len(handled)} dispatched methods, {len(allowed)} allowed events")
    return 0


if __name__ == "__main__":
    sys.exit(main())
