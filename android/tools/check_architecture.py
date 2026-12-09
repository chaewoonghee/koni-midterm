"""TC-AN-09: reject reversed dependencies and SDK leaks."""
import argparse
import re
import tomllib
from pathlib import Path

MODULES = {"app", "core", "adapters", "testkit"}
ALLOWED = {"app": {"core", "adapters"}, "core": set(), "adapters": {"core"}, "testkit": {"core"}}
SDK_LIBRARY = re.compile(r'android|compose|room|retrofit|okhttp|mlkit|hilt', re.I)


def catalog_libraries(root):
    catalog = root / "gradle" / "libs.versions.toml"
    if not catalog.exists():
        return {}
    with catalog.open("rb") as stream:
        libraries = tomllib.load(stream).get("libraries", {})
    result = {}
    for alias, entry in libraries.items():
        coordinate = entry if isinstance(entry, str) else entry.get("module", entry.get("group", ""))
        result[re.sub(r"[-_]", ".", alias)] = coordinate
    return result


def without_comments(text):
    return re.sub(r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/',
                  lambda m: " " if m[0].startswith(("//", "/*")) else m[0], text)


def code_only(text):
    return re.sub(r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', '""', without_comments(text))


def check(root):
    root = Path(root)
    errors, graph = [], {m: set() for m in MODULES}
    libraries = catalog_libraries(root)
    for module in sorted(MODULES):
        build = root / module / "build.gradle.kts"
        if not build.exists():
            errors.append(f"missing module: {module}")
            continue
        text = without_comments(build.read_text(encoding="utf-8"))
        if module == "core":
            aliases = re.findall(r'\blibs\.([\w.]+)', text)
            if SDK_LIBRARY.search(text) or any(SDK_LIBRARY.search(libraries.get(alias, "")) for alias in aliases):
                errors.append("core build must be Kotlin/JVM only")
        for config, target in re.findall(r'(\w+)\s*\(\s*project\(\s*":(\w+)"\s*\)\s*\)', text):
            if "test" in config.lower():
                continue
            graph[module].add(target)
            if target not in ALLOWED[module]:
                errors.append(f"forbidden dependency {module} -> {target}")
        source_root = root / module / "src"
        for file in sorted(source_root.rglob("*.kt")):
            relative = file.relative_to(source_root)
            source_set = relative.parts[0]
            if source_set == "testFixtures" or re.fullmatch(r'(?:test|androidTest)(?:[A-Z].*)?', source_set):
                continue
            source = code_only(file.read_text(encoding="utf-8"))
            rel = file.relative_to(root).as_posix()
            if module == "core":
                for imported in re.findall(r'^\s*import\s+([\w.]+)', source, re.M):
                    if not imported.startswith(("kotlin.", "kotlinx.coroutines.", "java.time.", "java.util.", "com.koni.core.")):
                        errors.append(f"core import forbidden: {rel}: {imported}")
                if re.search(r'\b(?:android|androidx|okhttp3|retrofit2|com\.google\.mlkit)\.', source):
                    errors.append(f"core SDK reference forbidden: {rel}")
            package_path = Path(*relative.parts[2:]).as_posix()
            composition_root = package_path.startswith("com/koni/app/di/") or package_path == "com/koni/app/KoniApplication.kt"
            if module == "app" and not composition_root:
                if re.search(r'\bcom\.koni\.(?:adapters|app\.di)\.', source):
                    errors.append(f"UI boundary violation: {rel}")
            if re.search(r'\bGlobalScope\b', source):
                errors.append(f"GlobalScope forbidden: {rel}")
    def visit(node, stack):
        if node in stack:
            errors.append("dependency cycle: " + " -> ".join((*stack, node)))
            return
        for target in graph.get(node, ()):
            visit(target, (*stack, node))
    for module in graph:
        visit(module, ())
    return sorted(set(errors))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("root", nargs="?", type=Path, default=Path(__file__).resolve().parents[1])
    problems = check(parser.parse_args().root)
    print("\n".join(problems) if problems else "PASS TC-AN-09: module and source boundaries")
    raise SystemExit(bool(problems))
