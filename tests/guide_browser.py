"""Check the standalone handbook with mobile and desktop Chromium."""
import os
from pathlib import Path
from playwright.sync_api import sync_playwright

guide = Path(__file__).resolve().parents[1]/"docs"/"LIFE-RPG-Home-2027.html"
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=os.getenv("CHROMIUM"),
                                 args=["--disable-gpu", "--disable-software-rasterizer"])
    p = browser.new_page(viewport={"width": 375, "height": 825})
    errors = []
    p.on("pageerror", lambda err: errors.append(str(err)))
    p.context.set_offline(True)
    p.goto(guide.as_uri())
    assert not errors, errors
    assert p.locator(".tech .pose").count() == 1
    if os.getenv("CAPTURE"):
        p.screenshot(path="/tmp/guide-small.png")
        p.locator(".tech").screenshot(path="/tmp/guide-exercise.png")
    p.locator(".bar").nth(2).click()
    assert "тяжёлая" in p.inner_text("#week")
    p.locator("#overview summary").click()
    p.locator("#phase").select_option("6")
    p.locator("#bars .bar").last.click()
    p.locator("#days .date").last.click()
    assert "Итоги года" == p.inner_text("#title")
    assert p.evaluate("document.body.scrollWidth <= innerWidth")
    p.evaluate("""() => {
      for(let i=0;i<52;++i){
        selectWeek(i);
        for(let day=0;day<7;++day){
          selectDay(day);
          if(day!==3 && day!==6 && !document.querySelector('.tech .atlas')) throw Error(i+' '+day);
          if(document.body.scrollWidth>innerWidth)throw Error('overflow '+i+' '+day)
        }
      }
    }""")
    p.set_viewport_size({"width": 1240, "height": 925})
    p.locator("#overview summary").click()
    p.locator("#phase").select_option("0")
    p.locator("#visual .atlas").wait_for(state="visible")
    if os.getenv("CAPTURE"):
        p.screenshot(path="/tmp/guide-large.png")
    assert not errors, errors
    print("52 weeks, offline day picker, diagrams and review passed")
    browser.close()
