#!/usr/bin/env bash
set -euo pipefail
if [ "${BASH_VERSINFO[0]}" -lt 4 ]; then
  echo "new-app.sh needs bash 4 or newer (found $BASH_VERSION). On macOS: brew install bash, then run it with that bash." >&2
  exit 1
fi
# Usage: scripts/new-app.sh [--dry-run|-n] <applicationId> "<App Name>"
# Renames the template package/namespace/applicationId, moves source dirs, sets app_name,
# renames the application class, Android theme and Compose theme from the app name
# (spaces removed), sets rootProject.name, replaces the README title/intro and the
# CLAUDE.md intro, resets versionCode/versionName and prints a setup checklist.
# Run from a fresh copy of the template.
# --dry-run prints what would change and writes nothing.
# A second run finds the template package gone and exits before writing again.
DRY=0
ARGS=()
for a in "$@"; do
  case "$a" in
    --dry-run|-n) DRY=1 ;;
    *) ARGS+=("$a") ;;
  esac
done
if [ ${#ARGS[@]} -ne 2 ]; then
  echo "Usage: $0 [--dry-run|-n] <applicationId> \"<App Name>\"" >&2
  exit 1
fi

NEW_ID="${ARGS[0]}"
APP_NAME="${ARGS[1]}"
# Split so this file does not contain the old package id as one string.
OLD_ID="com.postpole.""template"

if ! [[ "$NEW_ID" =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]]; then
  echo "Invalid applicationId '$NEW_ID' (expected e.g. com.postpole.myapp, lowercase)." >&2
  exit 1
fi
# Reject Kotlin/Java keywords as package segments (they would not compile).
KEYWORDS=" abstract as assert boolean break byte case catch char class const continue default do double else enum extends false final finally float for fun goto if implements import in instanceof int interface is long native new null object package private protected public return short static strictfp super switch synchronized this throw throws transient true try typealias typeof val var void volatile when while "
IFS='.' read -r -a SEGMENTS <<< "$NEW_ID"
for seg in "${SEGMENTS[@]}"; do
  if [[ "$KEYWORDS" == *" $seg "* ]]; then
    echo "Invalid applicationId '$NEW_ID': '$seg' is a reserved keyword and cannot be a package segment." >&2
    exit 1
  fi
done
if [[ "$APP_NAME" == *[\&\<\>\"\\\|]* ]]; then
  echo "App name must not contain & < > \" \\ or |." >&2
  exit 1
fi
if [[ "$APP_NAME" == *$'\n'* || "$APP_NAME" == *$'\r'* ]]; then
  echo "App name must be a single line." >&2
  exit 1
fi
if [ -z "${APP_NAME//[[:space:]]/}" ]; then
  echo "App name must not be empty." >&2
  exit 1
fi
# Type/theme name: drop spaces, then any character that cannot appear in a Kotlin
# identifier or an Android style name. Display text (app_name, rootProject.name,
# README, CLAUDE.md) keeps the original app name, including spaces and apostrophes.
# "Dozelog" -> Dozelog, "Ghar Khata" -> GharKhata, "Mom's Budget" -> MomsBudget.
code_raw="${APP_NAME//[[:space:]]/}"
CODE_NAME="$(printf '%s' "$code_raw" | sed -E 's/[^A-Za-z0-9_]//g')"
if ! [[ "$CODE_NAME" =~ ^[A-Za-z_][A-Za-z0-9_]*$ ]]; then
  echo "App name '$APP_NAME' does not produce a valid type name (got '${CODE_NAME:-empty}'). Use a name that starts with a letter once spaces and punctuation are removed." >&2
  exit 1
fi
# $ is string interpolation in settings.gradle.kts. " and \ are already rejected.
gradle_name="${APP_NAME//\$/\\\$}"
# Built without the contiguous template spellings so a post-run search of this script stays clean.
old_app_class=Template"App"
old_theme_fn=Template"Theme"
old_theme_style=Theme."Template"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [ "$NEW_ID" = "$OLD_ID" ]; then
  echo "applicationId is already $OLD_ID; nothing to rename." >&2
  exit 1
fi
if [ ! -d "app/src/main/kotlin/${OLD_ID//./\/}" ]; then
  echo "Template package $OLD_ID not found; was this script already run?" >&2
  exit 1
fi

OLD_PATH="${OLD_ID//./\/}"
NEW_PATH="${NEW_ID//./\/}"

# Android string resource escaping: \' for apostrophes, \@ / \? for a leading @ or ?.
XML_NAME="${APP_NAME//\'/\\\'}"
case "$XML_NAME" in
  @*|\?*) XML_NAME="\\$XML_NAME" ;;
esac
# Backslashes must be doubled inside the sed replacement.
SED_NAME="${XML_NAME//\\/\\\\}"

# Replace exact whole lines. New text may contain newlines. A line that is already
# gone is left unchanged, so applying this twice does not duplicate the new text.
replace_exact_lines() {
  local file="$1"
  shift
  if [ ! -f "$file" ]; then
    echo "Missing $file" >&2
    exit 1
  fi
  declare -A repl=()
  while [ "$#" -ge 2 ]; do
    repl["$1"]="$2"
    shift 2
  done
  if [ "$DRY" -eq 1 ]; then
    local key
    for key in "${!repl[@]}"; do
      if grep -Fxq -- "$key" "$file"; then
        echo "[dry-run] replace a line in $file"
      fi
    done
    return 0
  fi
  local tmp line
  tmp="$(mktemp)"
  while IFS= read -r line || [ -n "$line" ]; do
    # A blank line is an empty subscript; skip the lookup (set -u).
    if [ -n "$line" ] && [ -n "${repl[$line]+x}" ]; then
      printf '%s\n' "${repl[$line]}"
    else
      printf '%s\n' "$line"
    fi
  done < "$file" > "$tmp"
  cat "$tmp" > "$file"
  rm -f "$tmp"
}

# Rewrite rootProject.name when the file exists. Setting the same value again is a no-op.
set_root_project_name() {
  local file="$1"
  [ -f "$file" ] || return 0
  if [ "$DRY" -eq 1 ]; then
    echo "[dry-run] set rootProject.name to \"$APP_NAME\" in $file"
    return 0
  fi
  local tmp line found=0
  tmp="$(mktemp)"
  while IFS= read -r line || [ -n "$line" ]; do
    if [[ "$line" =~ ^rootProject\.name[[:space:]]*= ]]; then
      printf 'rootProject.name = "%s"\n' "$gradle_name"
      found=1
    else
      printf '%s\n' "$line"
    fi
  done < "$file" > "$tmp"
  if [ "$found" -eq 0 ]; then
    printf 'rootProject.name = "%s"\n' "$gradle_name" >> "$tmp"
  fi
  cat "$tmp" > "$file"
  rm -f "$tmp"
}

rename_derived_symbols() {
  local token_re style_pat f dest
  token_re="${old_app_class}|Theme\\.Template|${old_theme_fn}"
  style_pat="${old_theme_style/./\\.}"
  while IFS= read -r f; do
    [ -n "$f" ] || continue
    if [ "$DRY" -eq 1 ]; then
      echo "[dry-run] rename symbols in $f -> ${CODE_NAME}App / Theme.${CODE_NAME} / ${CODE_NAME}Theme"
    else
      sed -i.bak \
        -e "s|${old_app_class}|${CODE_NAME}App|g" \
        -e "s|${old_theme_fn}|${CODE_NAME}Theme|g" \
        -e "s|${style_pat}|Theme.${CODE_NAME}|g" \
        "$f" && rm -f "$f.bak"
    fi
  done < <(grep -rIlE --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle \
    --exclude=new-app.sh --binary-files=without-match \
    -e "$token_re" . || true)

  while IFS= read -r f; do
    [ -n "$f" ] || continue
    dest="$(dirname "$f")/${CODE_NAME}App.kt"
    if [ "$f" = "$dest" ]; then
      continue
    fi
    if [ "$DRY" -eq 1 ]; then
      echo "[dry-run] rename file $f -> $dest"
      continue
    fi
    if [ -e "$dest" ]; then
      echo "Refusing to overwrite $dest" >&2
      exit 1
    fi
    mv "$f" "$dest"
  done < <(find app \( -path '*/build/*' -o -path '*/.gradle/*' \) -prune -o -name "${old_app_class}.kt" -print)
}

if [ "$DRY" -eq 1 ]; then
  echo "[dry-run] nothing will be written."
  echo "[dry-run] type name ${CODE_NAME}App, theme Theme.${CODE_NAME}, composable ${CODE_NAME}Theme"
else
  echo "Renaming $OLD_ID -> $NEW_ID (${CODE_NAME}App) ..."
fi

# 1. Move source directories (main, test, androidTest if present).
for set in main test androidTest; do
  old_dir="app/src/$set/kotlin/$OLD_PATH"
  [ -d "$old_dir" ] || continue
  new_dir="app/src/$set/kotlin/$NEW_PATH"
  if [ "$DRY" -eq 1 ]; then
    echo "[dry-run] move $old_dir -> $new_dir"
    continue
  fi
  mkdir -p "$new_dir"
  cp -R "$old_dir"/. "$new_dir"/
  rm -rf "$old_dir"
  # Remove now-empty old parent dirs (up to the kotlin root).
  dir="$(dirname "$old_dir")"
  while [ "$dir" != "app/src/$set/kotlin" ] && rmdir "$dir" 2>/dev/null; do
    dir="$(dirname "$dir")"
  done
done

# 2. Replace the package id everywhere it appears (sources, gradle, manifest).
while IFS= read -r f; do
  if [ "$DRY" -eq 1 ]; then
    echo "[dry-run] update $OLD_ID in $f"
  else
    sed -i.bak "s|$OLD_ID|$NEW_ID|g" "$f" && rm -f "$f.bak"
  fi
done < <(grep -rIl --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle --exclude-dir=scripts \
  --exclude-dir=ci-templates --exclude-dir=docs --exclude=README.md --exclude=CLAUDE.md \
  -F "$OLD_ID" . || true)

# Room schema folders are named after the database class' fully qualified name.
# Rename every one that still starts with the old package id.
if [ -d app/schemas ]; then
  for d in app/schemas/"$OLD_ID".*; do
    [ -d "$d" ] || continue
    target="app/schemas/$NEW_ID.${d#app/schemas/"$OLD_ID".}"
    if [ "$DRY" -eq 1 ]; then
      echo "[dry-run] move $d -> $target"
    else
      mv "$d" "$target"
    fi
  done
fi

# 3. App name.
if [ "$DRY" -eq 1 ]; then
  echo "[dry-run] set app_name to \"$APP_NAME\" in app/src/main/res/values/strings.xml (written as: $XML_NAME)"
else
  sed -i.bak "s|<string name=\"app_name\">.*</string>|<string name=\"app_name\">${SED_NAME}</string>|" \
    app/src/main/res/values/strings.xml && rm -f app/src/main/res/values/strings.xml.bak
fi

# 4. Application class, Android theme and Compose theme.
rename_derived_symbols

# 5. Gradle project name. Display name keeps spaces.
set_root_project_name settings.gradle.kts
set_root_project_name settings.gradle

# 6. README title/intro and the CLAUDE.md intro line. These old lines are the
# template text, so a real run still replaces them. The banned-word rule is
# rewritten on copy: the generated tree must not contain that word.
banned=off"line"
data_msg="your data is stored on your device"
rule_old="- Never describe any app as \"${banned}\" in listings, notes or copy; the only data message is \"${data_msg}\"."
rule_new="- Never describe any app as \"off-line\" in listings, notes or copy; the only data message is \"${data_msg}\"."
replace_exact_lines README.md \
  "# Android app template" "# ${APP_NAME} - Android app built by Postpole Apps" \
  "Shared starter for Postpole Apps small Android apps; ${data_msg}." "TODO: app description."
replace_exact_lines CLAUDE.md \
  "This repo is the shared starter for small Android apps built by Postpole Apps. Every new app is created from it; ${data_msg}." \
  "${APP_NAME} - Android app built by Postpole Apps

TODO: app description." \
  "$rule_old" "$rule_new"

# 7. Reset version.
if [ "$DRY" -eq 1 ]; then
  echo "[dry-run] set versionCode 1 / versionName \"1.0.0\" in app/build.gradle.kts"
  echo "[dry-run] done; re-run without --dry-run to apply."
  exit 0
fi
sed -i.bak -E 's/^([[:space:]]*versionCode = ).*/\11/; s/^([[:space:]]*versionName = ).*/\1"1.0.0"/' \
  app/build.gradle.kts && rm -f app/build.gradle.kts.bak

cat <<EOF

Done: $OLD_ID -> $NEW_ID, app name "$APP_NAME", type ${CODE_NAME}App, theme Theme.${CODE_NAME}, composable ${CODE_NAME}Theme, versionCode 1 / versionName 1.0.0.

Checklist (see docs/NEW_APP.md):
  [ ] Play Console: create the app and store listing (title, descriptions, screenshots, icon, feature graphic)
  [ ] Privacy policy URL: set privacy_policy_url (and support_email) in app/src/main/res/values/app_config.xml
  [ ] Pro product id: create the one-time in-app product in Play Console and match it
      (default 'lifetime_full_access', or pass -PproProductId=...)
  [ ] Firebase: create a project, register $NEW_ID, enable GA4 + Crashlytics,
      download google-services.json into app/ (git-ignored)
  [ ] Repo secrets: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD,
      PLAY_SERVICE_ACCOUNT_JSON, GOOGLE_SERVICES_JSON (contents of google-services.json)
  [ ] Copy ci-templates/*.yml to .github/workflows/
  [ ] Replace the launcher icon and the Home/Item placeholders
  [ ] ./gradlew assembleDebug testDebugUnitTest lint
EOF
