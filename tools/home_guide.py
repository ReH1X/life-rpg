"""Generate a standalone, network-free training companion. Run with Python 3.12."""
from pathlib import Path
import json
import sys
import zipfile
from datetime import date, timedelta

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'app/src/main/python'))
from annual import GUIDE, PHASES, load, intensity, prescription
from atlas import MOVES, muscle_map, movement, key_for


def build():
    atlas = {k: [*v[1:], movement(k), muscle_map(k)] for k, v in MOVES.items()}
    exercise_defs = []
    days = []
    for i in range(365):
        row = prescription(i)
        ids = []
        for item in row["items"]:
            name = item["name"]
            key = key_for(name)
            entry = [name, key, item["sets"], item.get("reps"), item.get("seconds"), item["rest"]]
            if entry not in exercise_defs:
                exercise_defs.append(entry)
            ids.append(exercise_defs.index(entry))
        days.append([(date(2027,1,1)+timedelta(days=i)).strftime('%d.%m'), row["title"],
                     row.get("minutes",0),row["note"],ids])
    weeks = [[*intensity(w),load(w)] for w in range(52)]
    data = dict(atlas=atlas,days=days,items=exercise_defs,weeks=weeks,phases=PHASES,guide=GUIDE)
    page = Path(__file__).with_name("home_template.html").read_text(encoding="utf-8")
    target = ROOT / 'docs' / 'LIFE-RPG-Home-2027.html'
    target.write_text(page.replace("/*TRAINING_DATA*/", json.dumps(
        data, ensure_ascii=False, separators=(',',':')).replace('</','<\\/')),encoding="utf-8")
    with zipfile.ZipFile(target.with_suffix(".zip"), "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr(zipfile.ZipInfo(target.name, (2027,1,1,0,0,0)), target.read_bytes(),
                         compress_type=zipfile.ZIP_DEFLATED)
    print(target.name,target.stat().st_size)


if __name__ == '__main__':
    build()
