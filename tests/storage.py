"""Exercise the exact SQL strings in the Android helper with string-bound query arguments."""
import re
import sqlite3
from pathlib import Path
source=(Path(__file__).resolve().parents[1]/'app/src/main/java/dev/liferpg/pilot/Journal.java').read_text()
def sql(prefix):
    query, = [q for q in re.findall('"([^"]*)"', source) if q.startswith(prefix)]
    return query

for version in [1,2,3]:
    db=sqlite3.connect(':memory:')
    db.execute(sql('CREATE TABLE entry').replace(', day TEXT','') if version==1 else sql('CREATE TABLE entry'))
    if version<3:
        db.execute("INSERT INTO entry(player,token,stamp,sets,best,total) VALUES(1,'old',0,'12',12,12)")
    if version==1: db.execute(sql('ALTER TABLE entry ADD COLUMN day'))
    for prefix in ['ALTER TABLE entry ADD COLUMN exercise','CREATE INDEX','CREATE TABLE correction']:
        db.execute(sql(prefix))
    def get(player,ex):
        return db.execute(sql('SELECT sets'),(str(player),str(ex),str(ex))).fetchall()
    if version<3: assert get(1,0)[0][1]==12
    for player in [1,2]:
        for ex in range(4):
            for duplicate in range(2):
                db.execute(sql('INSERT OR IGNORE'),(player,str(ex),123,'12 + 8',12,20,'2026-12-20',ex))
    assert len(get(1,-1))==(5 if version<3 else 4)
    assert len(get(2,-1))==4
    with db:
        db.execute(sql('INSERT INTO correction'),(124,1,1,'1'))
        db.execute(sql('UPDATE entry'),('9 + 8',9,17,1,1,'1'))
    assert get(1,1)==[('9 + 8',9,17,'2026-12-20',123)]
    assert get(2,1)[0][2]==get(1,2)[0][2]==20
    assert db.execute('SELECT previous FROM correction').fetchall()==[('12 + 8',)]
    db.close()
print('Storage checks passed for dev1, dev2 and new DB')
