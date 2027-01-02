#!/usr/bin/env bash
# From the project root, give the classpath to application classes, stdlib,
# a JVM implementation of org.json and android.jar in that order.
set -eu
cp=${1:?Usage: bash checks/upgrade.sh CLASSPATH}
k=app/src/main/kotlin/dev/liferpg/pilot
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
git show 148daa3:$k/Chapter.kt | sed '1c package before\nimport dev.liferpg.pilot.*' > "$d/Chapter050.kt"
git show 148daa3:$k/Load.kt | sed -n '/^fun annualMinutes(/,/^}/p' >> "$d/Chapter050.kt"
git show 148daa3:app/src/main/assets/catalog.json > "$d/catalog.json"
kotlinc -jvm-target 17 -classpath "$cp" -d "$d/upgrade.jar" "$d/Chapter050.kt" checks/Upgrade.kt
java -cp "$d/upgrade.jar:$cp" dev.liferpg.pilot.UpgradeKt "$d/catalog.json"
