"""Small dependency-free source hygiene gate; Android lint checks Kotlin semantics."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
errors = []
for file in sorted(root.rglob("*")):
    if not file.is_file() or any(p in {"build", ".gradle", "__pycache__"} for p in file.relative_to(root).parts):
        continue
    if file.name == "local.properties" or file.suffix not in {".kt", ".kts", ".py", ".xml", ".toml"}:
        continue
    text = file.read_text(encoding="utf-8")
    relative = file.relative_to(root)
    if not text.endswith("\n"):
        errors.append(f"{relative}: missing final newline")
    for number, line in enumerate(text.splitlines(), 1):
        if line.rstrip() != line or "\t" in line:
            errors.append(f"{relative}:{number}: trailing whitespace or tab")
print("\n".join(errors) if errors else "PASS UTF-8, newlines and source whitespace")
raise SystemExit(bool(errors))
