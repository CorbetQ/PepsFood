#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
platform=${1:-"$root/../pepsgoal-platform"}
"$platform/node_modules/.bin/esbuild" "$platform/packages/shared/tools/food-android-entry.ts" --bundle --platform=browser --target=chrome92 --minify --global-name=FoodDomain --outfile="$root/app/src/main/assets/domain.js"
