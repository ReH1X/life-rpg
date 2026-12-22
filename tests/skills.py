from pathlib import Path
import re,sqlite3,tempfile
source=Path('app/src/main/java/dev/liferpg/pilot/SkillStore.java').read_text()
def sql(prefix):
    q,=[x for x in re.findall('"([^"]*)"',source) if x.startswith(prefix)]
    return q
with tempfile.TemporaryDirectory() as d:
    f=Path(d)/'data.db'
    db=sqlite3.connect(f)
    db.execute(sql("CREATE TABLE"))
    def install(player,v,state):
        with db:
            db.execute(sql("UPDATE"),(player,'k'))
            db.execute(sql("INSERT"),(player,'k',v,b'body',state))
    install(1,'1.0.0','{}')
    install(2,'1.0.0','{}')
    state='{"done:q01":true}'
    with db:
        assert db.execute('UPDATE skill_data SET state=? WHERE '+sql('player=? AND id=?'),(state,1,'k','1.0.0','{}')).rowcount==1
    install(1,'1.1.0',state)
    try:install(1,'1.1.0','{}');raise AssertionError()
    except sqlite3.IntegrityError:pass
    db.close()
    db=sqlite3.connect(f)
    assert db.execute(sql('SELECT body'),('1',)).fetchall()==[(b'body',state)]
    assert db.execute(sql('SELECT body'),('2',)).fetchall()==[(b'body','{}')]
    assert db.execute('select count(*) from skill_data').fetchone()==(3,)
    print('Skill storage, isolation and rollback OK')
