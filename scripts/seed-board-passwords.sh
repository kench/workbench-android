#!/usr/bin/env bash
# Seeds Workbench with Helios boards' console passwords from their provisioning records, over ADB,
# so they needn't be typed on the phone. For example:
#   scripts/seed-board-passwords.sh pocket=~/helios-provisioning/provisioned/t-01m8aq...
#   scripts/seed-board-passwords.sh -s ZY22KJGCL5 pocket=provisioned/t-a backpack=provisioned/t-b
#
# Each argument is a board's short name (its console name, as in helios-<name>.local) and its
# provisioning record. Records don't keep the name, so it's given here. The record's
# console-password is read from the file, never put on a command line, and piped into the app's
# no_backup directory with run-as. Workbench moves it into its encrypted store when it starts and
# deletes the file. run-as needs a debuggable build, so release builds can't be seeded.
set -euo pipefail

package=tv.kenley.workbench
seed=no_backup/board-passwords-import.json
adb=(adb)

usage() {
  echo "usage: $0 [-s SERIAL] NAME=RECORD_DIR..." >&2
  exit 2
}

while getopts "s:" option; do
  case $option in
    s) adb+=(-s "$OPTARG") ;;
    *) usage ;;
  esac
done
shift $((OPTIND - 1))
[ $# -gt 0 ] || usage

names=()
files=()
for pair in "$@"; do
  name=${pair%%=*}
  record=${pair#*=}
  [ "$name" != "$pair" ] || usage
  [[ $name =~ ^[a-z0-9]([a-z0-9-]{0,54}[a-z0-9])?$ ]] || {
    echo "$name isn't a board name (lower-case letters, digits and -)" >&2
    exit 1
  }
  [ -f "$record/thing-name" ] || { echo "$record isn't a provisioning record (no thing-name)" >&2; exit 1; }
  [ -f "$record/console-password" ] || { echo "$record has no console-password" >&2; exit 1; }
  names+=("$name")
  files+=("$record/console-password")
done

# The JSON is built from the files and goes straight to the phone over adb's stdin.
python3 -I -c '
import json, sys
half = len(sys.argv[1:]) // 2
names, files = sys.argv[1:half + 1], sys.argv[half + 1:]
print(json.dumps({name: open(path).read().strip() for name, path in zip(names, files)}))
' "${names[@]}" "${files[@]}" |
  "${adb[@]}" shell "run-as $package sh -c 'mkdir -p no_backup && umask 077 && cat > $seed'"

# Restart Workbench so it takes the passwords in at once.
"${adb[@]}" shell am force-stop "$package"
"${adb[@]}" shell am start -n "$package/.MainActivity" >/dev/null
echo "Seeded ${#names[@]} board password(s): ${names[*]}. Check Settings > Helios boards."
