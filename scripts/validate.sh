#!/usr/bin/env bash
# Checks that every agent, skill and command has the frontmatter Claude Code needs.
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)/.claude"
fail=0

field() { sed -n '/^---$/,/^---$/p' "$1" | grep -qE "^$2:[[:space:]]*\S"; }
check() { # file, fields...
  local f="$1"; shift
  if [[ "$(head -1 "$f")" != "---" ]]; then echo "FAIL $f: missing frontmatter"; fail=1; return; fi
  for k in "$@"; do field "$f" "$k" || { echo "FAIL $f: missing '$k'"; fail=1; }; done
}

for f in "$ROOT"/agents/*.md; do
  check "$f" name description tools
  n=$(sed -n 's/^name:[[:space:]]*//p' "$f" | head -1)
  [[ "$n" == "$(basename "$f" .md)" ]] || { echo "FAIL $f: name '$n' does not match file name"; fail=1; }
done
for d in "$ROOT"/skills/*/; do
  f="$d/SKILL.md"
  [[ -f "$f" ]] || { echo "FAIL $d: missing SKILL.md"; fail=1; continue; }
  check "$f" name description
  n=$(sed -n 's/^name:[[:space:]]*//p' "$f" | head -1)
  [[ "$n" == "$(basename "$d")" ]] || { echo "FAIL $f: name '$n' does not match directory"; fail=1; }
done
for f in "$ROOT"/commands/*.md; do check "$f" description; done

# Every agent/skill referenced in backticks from commands and agents must exist.
for ref in $(grep -ohE '`[a-z0-9-]+` (agent|skill)' "$ROOT"/agents/*.md "$ROOT"/commands/*.md | sort -u | tr -d '`' | tr ' ' ':'); do
  n="${ref%%:*}"; kind="${ref##*:}"
  if [[ $kind == agent ]]; then [[ -f "$ROOT/agents/$n.md" ]] || { echo "FAIL unknown agent referenced: $n"; fail=1; }
  else [[ -f "$ROOT/skills/$n/SKILL.md" ]] || { echo "FAIL unknown skill referenced: $n"; fail=1; }; fi
done

[[ $fail -eq 0 ]] && echo "OK: $(ls "$ROOT"/agents/*.md | wc -l) agents, $(ls -d "$ROOT"/skills/*/ | wc -l) skills, $(ls "$ROOT"/commands/*.md | wc -l) commands"
exit $fail
