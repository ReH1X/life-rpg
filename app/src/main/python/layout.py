THEMES = ["Песок", "Хвойный лес", "Полночь", "Аметист", "Фарфор", "Классика"]
COLORS = [
    "FFFCF6 302821 F6F1E8 6B5C4E 984718",
    "172927 ECFFF8 0D1918 ADCBC2 65E4B4",
    "171E30 F1F4FF 0D111F B2BBD3 8CB8FF",
    "251937 FFF6FF 170F24 CEBDD9 CB9DFF",
    "FFFFFF 162339 F0F4FA 52617A 214FBD",
    "FFFFFF 173D35 F3F4ED 52675F 17624E",
]
ICONS = {
    0: "M3 5H8L10 8L12 4L15 9L17 5H21V21H3Z M7 14L10 17L17 11",
    1: "M2 10H22V14H2Z M5 7V17 M8 5V19 M16 5V19 M19 7V17",
    11: "M12 5Q8 0 6 6Q1 7 4 12Q1 18 7 18Q9 23 12 19Q16 23 18 18Q23 16 20 12Q23 6 18 6Q16 0 12 5V19 M4 12H8 M16 12H20",
    2: "M12 21C4 16 2 12 3 7C4 2 10 2 12 6C15 2 20 2 21 7C22 12 19 16 12 21 M5 12H9L11 9L14 14L16 11H19",
    4: "M12 3A4 4 0 1 0 12.1 3 M4 21V18Q4 14 12 14Q20 14 20 18V21Z",
    5: "M3 17L6 5L10 3L13 7L10 9L8 8L9 14C12 10 18 9 21 15Q20 22 9 21Z M9 14L8 16",
    6: "M12 20C3 14 1 10 4 6Q8 2 12 7Q16 2 20 6C23 10 21 14 12 20 M3 12H8L10 9L14 15L16 12H21",
    13: "M12 3V21 M6 21H18 M3 7L21 5 M6 7L2 15Q6 19 10 15Z M18 6L14 14Q18 18 22 14Z",
    12: "M4 4H20V20H4Z M8 4V20 M11 9H16 M11 13H16",
    14: "M2 12Q12 -2 22 12Q12 26 2 12Z M12 9A3 3 0 1 0 12.1 9",
    15: "M9 17Q9 15 6 12A7 7 0 1 1 18 12Q15 15 15 17Z M10 21H14",
    7: "M3 20L10 13L16 15L20 21 M10 13L13 7L6 9 M13 7L18 10L22 6 M14 2A1.5 1.5 0 1 0 14.1 2",
    18: "M4 5H20V21H4Z M8 3V7 M16 3V7 M8 14L11 17L16 11",
}
TABS = [
    ("today", "Задания", 0),
    ("sport", "Спорт", 1),
    ("skills", "Навыки", 11),
    ("food", "Питание", 2),
    ("profile", "Профиль", 4),
]


def icon(i):
    return f'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="{ICONS[i]}"/></svg>'


def head(theme):
    surface, ink, paper, muted, accent = COLORS[theme].split()
    on = "111722" if 1 <= theme <= 3 else "ffffff"
    return (
        f"""<!doctype html><html lang="ru"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>:root{{--card:#{surface};--ink:#{ink};--bg:#{paper};--quiet:#{muted};--color:#{accent};--on:#{on}}}"""
        + STYLE
    )


STYLE = """
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.45 system-ui,sans-serif;overflow-wrap:anywhere}
main{max-width:620px;margin:auto;padding:22px 16px 110px}
header{display:flex;align-items:center;justify-content:space-between;font-size:12px;letter-spacing:1.6px;font-weight:700;color:var(--color)}
h1,h2,h3,p{margin:6px 0 10px}h1{font-size:29px;letter-spacing:-.7px}h2{font-size:21px}h3{font-size:17px}
p,small,label{color:var(--quiet);white-space:pre-line}p{font-size:15px}
section,details{margin:12px 0;background:var(--card);border-radius:19px;padding:15px 17px}
summary{font-weight:600;cursor:pointer;padding:4px 0}
button,input{width:100%;border:0;font:inherit;border-radius:13px;padding:12px;margin:5px 0;min-height:48px}
button{color:var(--on);background:var(--color);font-weight:600;cursor:pointer}
button:active{opacity:.7}.link{background:transparent;color:var(--color);text-align:left;padding:9px 2px}
input{color:var(--ink);background:var(--bg);border:1px solid var(--quiet)}
nav{position:fixed;bottom:0;left:0;right:0;display:flex;background:var(--card);padding:6px 3px 9px;box-shadow:0 -1px 5px #0001}
nav button{font-size:clamp(10px,3vw,13px);padding:5px 0;background:none;color:var(--quiet);margin:0}
nav .selected{color:var(--color);background:var(--bg)}
svg:not(.atlas):not(.pose){display:block;width:25px;height:25px;margin:0 auto 4px;stroke:currentColor;stroke-width:1.7;fill:none;stroke-linecap:round;stroke-linejoin:round}
progress{display:block;width:100%;height:8px;margin:9px 0 13px;border:0;border-radius:10px;overflow:hidden}
progress::-webkit-progress-bar{background:#93877730}progress::-webkit-progress-value{background:var(--color)}
img{width:100%;object-fit:cover;border-radius:12px;max-height:210px}
.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:7px}.grid details{padding:10px;margin:0;font-size:14px}
.hero{background:var(--ink);color:var(--bg)}.hero progress::-webkit-progress-value{background:var(--bg)}
.hero p{color:inherit}time{font-size:44px;font-variant-numeric:tabular-nums}
strong{color:var(--color)}.tier{color:white;display:flex;align-items:center;justify-content:space-between;gap:8px;padding:14px;border-radius:14px;margin:7px 0}
.tier b{white-space:nowrap}form{margin:8px 0}label{font-size:14px}
</style><body><main>
<script>
function act(id,el){
 const f=el.closest('form');
 const values={};
 if(f) new FormData(f).forEach((value,key)=>{values[key]=value});
 window.Life.submit(JSON.stringify([id,values]));
}
function timer(end,id){
 const tick=()=>{let s=Math.max(0,Math.ceil((end-Date.now())/1000));
 document.querySelector('time').textContent=String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0');
 if(s)setTimeout(tick,250);else act(id,document.body)};
 tick()
}
</script>
"""
