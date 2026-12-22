import shutil
from playwright.sync_api import sync_playwright
from pathlib import Path
import json
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=shutil.which('google-chrome') or shutil.which('chromium'),args=['--no-sandbox'])
    p=browser.new_page(viewport={'width':360,'height':780})
    errors=[]
    p.on('pageerror',lambda e:errors.append(str(e)))
    p.evaluate("""window.Life={today:()=>'2026-12-23',load:()=>JSON.stringify({page:'home',skills:[['Шитьё',100]],days:{'2026-12-23':{stats:[1,2],names:['Сила','Ум'],steps:14000,total:14000,read:20,minutes:20,gold:500,xp:33}},state:window.stored||{}}),action:(k,v)=>window.action=[k,v],save:x=>{window.stored=JSON.parse(x);return true}};true""")
    p.set_content(Path('app/src/main/assets/season.html').read_text())
    def run(js):return p.evaluate(js)
    def click(text):p.get_by_text(text,exact=True).first.click(timeout=2000)
    assert not errors,errors
    for page in run("Object.keys(pages)"):
        run("go("+json.dumps(page)+")")
        assert run("document.documentElement.scrollWidth<=360"),page
    assert run("new Set(Object.values(groups).flat()).size")==200
    assert run("badges().length")==120
    run("go('badges')")
    click("Шаги · 0/10")
    click("Забрать +10")
    assert run("gold()")==510
    run("go('shop')")
    click('Охра · 100 золота')
    assert run("gold()")==410
    run("go('skills')")
    click('Готовые направления')
    click('Шитьё · 100 ч')
    click('Начать практику')
    run('S.timer.at-=61000')
    click('Завершить практику')
    assert run("minutes()")==1
    run("go('sport')")
    click('В тренировку')
    click('Отжимания от стены · рекорд 0 кг')
    click('Записать подход')
    assert run('S.sets.length')==1
    run("go('food')")
    click('+250 мл')
    click('Добавить ингредиент')
    click('Сохранить блюдо')
    click('Яйцо · 100 г')
    click('В дневник за сегодня')
    assert run('window.action[0]')=='meal'
    run("go('map');receive('point','56,60');receive('point','56.001,60')")
    assert 111 < run("distance(route)") < 112
    run("receive('geo',JSON.stringify({type:'LineString',coordinates:[[60,56],[60,56.001]]}))")
    assert run('window.roads.length')==1
    click('Сохранить маршрут')
    assert run('stored.routes.length')==1
    assert run('stored.claimed.length')==1
    state=run('window.stored')
    p.reload()
    p.evaluate("window.Life={today:()=>'2026-12-23',load:()=>JSON.stringify({page:'home',skills:[],days:{},state:window.stored}),save:()=>true};true")
    p.evaluate("s=>window.stored=s",state)
    p.set_content(Path('app/src/main/assets/season.html').read_text())
    assert run('S.claimed.length===1 && S.routes.length===1 && S.gear===1 && S.recipes.length===1')
    assert not errors,errors
    print('Season mobile screens, practice, purchases, badges, meals, sets, GPS OK')
    browser.close()
