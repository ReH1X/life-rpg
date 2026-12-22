from pathlib import Path
import re,sqlite3,tempfile
root=Path(__file__).resolve().parents[1]/'app/src/main/java/dev/liferpg/pilot'
source=(root/'Quests.java').read_text()
def sql(prefix):
    query,=[line for line in re.findall('"([^"]*)"',source) if line.startswith(prefix)]
    return query
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'test.db'
    db=sqlite3.connect(f)
    for table in ['daily','reading']:db.execute(sql('CREATE TABLE '+table))
    db.execute(sql("CREATE TABLE IF NOT EXISTS step_base"))
    def log(p,date):
        return db.execute(sql('SELECT d.day'),(str(p),date)).fetchall()
    def steps(p,day,n):
        db.execute(sql('INSERT OR REPLACE INTO daily'),(p,day,n,12000,40,'',0))
    def pages(book,n):
        db.execute(sql('INSERT OR REPLACE INTO reading'),(1,day,book,n))
    day='2026-12-31'
    steps(1,day,8500)
    pages('A',25)
    pages('B',15)
    for _ in range(2):
        steps(1,day,12000)
        pages('A',25)
    assert log(1,day)==[(day,12000,12000,40,'',0,40,0)]
    assert not log(2,day)
    steps(2,day,321)
    db.commit()
    db.close()
    db=sqlite3.connect(f)
    assert log(2,day)[0][-2]==0
    pages('B',10)
    assert log(1,day)[0][-2]==35
    db.execute(sql('DELETE FROM reading'),(1,day,'B'))
    assert log(1,day)[0][-2]==25
    steps(1,'2027-01-01',500)
    assert [r[-2] for r in log(1,'2027-01-01')]==[0,25]
    reset=(root/'PilotReset.java').read_text()
    for stmt in re.findall('db.execSQL\\("([^"]+)"',reset):
        if stmt.startswith(('DELETE FROM step_base','INSERT INTO step_base','DELETE FROM reading','UPDATE daily')):
            db.execute(stmt,(1,))
    assert log(1,'2027-01-01')==[('2027-01-01',500,12000,30,'',0,0,500),(day,12000,12000,30,'',0,0,12000)]
    assert log(2,day)[0][1:4]==(321,12000,40)
    pages("C",18)
    assert log(1,day)[0][-2:]==(18,12000)
    db.close()
print('Quest storage passed')
with sqlite3.connect(':memory:') as db:
    db.execute(sql('CREATE TABLE IF NOT EXISTS day_status'))
    put=sql('INSERT OR REPLACE INTO day_status')
    get=sql('SELECT day,estimate')
    for record in [(1,'2026-12-31',2800,0,1),(1,'2026-12-31',2800,1,0),(2,'2026-12-31',0,0,1),(1,'2027-01-01',0,0,1)]:
        db.execute(put,record)
    assert db.execute(get,('1','2026-12-31')).fetchall()==[('2026-12-31',2800,1,0)]
    assert [r[-1] for r in db.execute(get,('1','2027-01-01'))]==[1,0]
print('Full days and step overrides OK')
