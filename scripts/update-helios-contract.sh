#!/usr/bin/env bash
# Updates the Helios Control API document to a helios-contract release, for example:
#   scripts/update-helios-contract.sh v0.11.0
set -euo pipefail
version="${1:?usage: $0 <helios-contract tag, for example v0.11.0>}"
dir="$(dirname "$0")/../contract/helios-control/openapi"
curl -fsSL -o "$dir/HeliosControl.openapi.json" \
  "https://github.com/kench/helios-contract/releases/download/$version/HeliosControl.openapi.json"
echo "$version" > "$dir/VERSION"
echo "Updated to helios-contract $version. Build, then fix what the new client changed."
