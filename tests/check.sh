#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
: "${JSON_JAR:?Set JSON_JAR to org.json 20240303 jar}"
compiler=(javac)
if [[ -n "${ECJ_JAR:-}" ]]; then compiler=(java -jar "$ECJ_JAR" -17); fi
"${compiler[@]}" -encoding UTF-8 -cp "$JSON_JAR" -d "$out" tests/*Check.java app/src/main/java/dev/liferpg/pilot/{MiSteps,PlannedSkill,Growth,StepSource,SkillRun,SkillPack,Streak,Block,GameDay,BlockReport,Workout,DayLog,Daily}.java
for test in Check dev.liferpg.pilot.{MiStepsCheck,PlannedSkillCheck,GrowthCheck,StreakCheck,BlockCheck,DailyCheck,GameDayCheck,ReportCheck}; do java -ea -cp "$out:$JSON_JAR" "$test"; done
python3 tests/storage.py
python3 tests/quests.py
if [[ $# -eq 0 ]]; then set -- app/src/main/assets/bookcraft.lrskill; fi
if [[ $# -ge 1 ]]; then java -ea -cp "$out:$JSON_JAR" dev.liferpg.pilot.SkillCheck "$1"; fi
python3 tests/skills.py
python3 tests/menu.py
python3 tests/release.py
python3 tests/xiaomi.py
