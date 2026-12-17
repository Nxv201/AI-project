#!/usr/bin/env bash
# Droid-Team installer: copies agents, skills and slash commands into a Claude Code config directory.
#
# Usage:
#   bash install.sh                          # global install into ~/.claude
#   bash install.sh --project <path>         # install into <path>/.claude (commit it to share with your team)
#   bash install.sh --project <path> --with-git-hooks   # also install the git pre-commit hook
#   bash install.sh --uninstall [--project <path>]      # remove files this installer added
set -euo pipefail

REPO="$(cd "$(dirname "$0")" && pwd)"
SRC="$REPO/.claude"
TARGET="$HOME/.claude"
PROJECT=""
WITH_HOOKS=0
UNINSTALL=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --project) PROJECT="${2:?--project needs a path}"; TARGET="$(cd "$PROJECT" && pwd)/.claude"; shift 2 ;;
    --with-git-hooks) WITH_HOOKS=1; shift ;;
    --uninstall) UNINSTALL=1; shift ;;
    -h|--help) sed -n '2,9p' "$0"; exit 0 ;;
    *) echo "Unknown option: $1" >&2; exit 1 ;;
  esac
done

MANIFEST="$TARGET/.droid-team-manifest"

if [[ $UNINSTALL -eq 1 ]]; then
  if [[ ! -f "$MANIFEST" ]]; then echo "Nothing to uninstall in $TARGET"; exit 0; fi
  while IFS= read -r rel; do
    rm -rf "${TARGET:?}/$rel"
  done < "$MANIFEST"
  rm -f "$MANIFEST"
  echo "Removed Droid-Team from $TARGET"
  exit 0
fi

[[ -d "$SRC/agents" && -d "$SRC/skills" && -d "$SRC/commands" ]] || { echo "Run from the Droid-Team repo (missing .claude/)" >&2; exit 1; }

mkdir -p "$TARGET/agents" "$TARGET/skills" "$TARGET/commands"
: > "$MANIFEST.tmp"

copy() { # $1 = path relative to .claude
  local rel="$1"
  if [[ -e "$TARGET/$rel" ]] && ! grep -qxF "$rel" "$MANIFEST" 2>/dev/null; then
    echo "  skip $rel (exists and was not installed by Droid-Team)"
    return
  fi
  rm -rf "${TARGET:?}/$rel"
  cp -R "$SRC/$rel" "$TARGET/$rel"
  echo "$rel" >> "$MANIFEST.tmp"
}

echo "Installing Droid-Team into $TARGET"
for f in "$SRC"/agents/*.md;   do copy "agents/$(basename "$f")"; done
for d in "$SRC"/skills/*/;     do copy "skills/$(basename "$d")"; done
for f in "$SRC"/commands/*.md; do copy "commands/$(basename "$f")"; done
mv "$MANIFEST.tmp" "$MANIFEST"

if [[ $WITH_HOOKS -eq 1 ]]; then
  [[ -n "$PROJECT" ]] || { echo "--with-git-hooks needs --project" >&2; exit 1; }
  HOOKS_DIR="$(git -C "$PROJECT" rev-parse --git-path hooks)"
  [[ "$HOOKS_DIR" = /* ]] || HOOKS_DIR="$PROJECT/$HOOKS_DIR"
  if [[ -e "$HOOKS_DIR/pre-commit" ]]; then
    echo "  skip git pre-commit hook (one already exists at $HOOKS_DIR/pre-commit)"
  else
    install -m 755 "$REPO/hooks/pre-commit" "$HOOKS_DIR/pre-commit"
    echo "  installed git pre-commit hook"
  fi
fi

echo "Done: $(grep -c '^agents/' "$MANIFEST") agents, $(grep -c '^skills/' "$MANIFEST") skills, $(grep -c '^commands/' "$MANIFEST") commands."
echo "Try: /droid-new-feature <feature>  |  /droid-bug-fix <bug>  |  /droid-project-setup audit"
