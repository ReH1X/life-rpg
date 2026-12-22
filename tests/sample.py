"""Generate the eight-week bodyweight template. Run from repository root."""
import pathlib,json
days=[]
def work(name,n,x,pause=75,timed=False):
    return dict(name=name,sets=n,rest=pause,**{('seconds' if timed else 'reps'):x})
def clock(name,seconds):
    return work(name,1,seconds,0,True)
for w in range(8):
    sets=[2,2,3,3,3,3,3,2][w]
    pulls=[4,5,4,5,5,6,6,4][w]
    push=[8,10,8,9,10,11,12,8][w]
    legs=[12,14,12,14,15,16,18,10][w]
    hold=[20,25,20,25,30,35,40,20][w]
    rounds=[4,5,5,6,6,7,8,4][w]
    for day,title in enumerate(['Сила А · Турник и ноги','Ровный темп','Сила Б · Опора и баланс','Отдых','Сила В · Многоповторка','Ходьба · Интервалы','Отдых']):
        items=[]
        if day not in (3,6):
            items=[clock('Разминка · Спокойная ходьба с плавным ускорением',300)]
            if day in (0,2,4):
                items+=[clock('Разминка · Плавные круги плечами и неглубокие приседания',120)]
                if day==0:
                    items += [work('Подтягивания без рывков · при необходимости с опорой ногами',sets,pulls,120),
                        work('Приседания до удобной глубины',sets,legs,90),
                        work('Отжимания на устойчивых упорах · кисть прямо',sets,push,90),
                        work('Ягодичный мост без прогиба в пояснице',sets,legs),
                        work('Планка на предплечьях',sets,hold,60,True)]
                elif day==2:
                    items += [work('Выпады назад с опорой · повторы на каждую ногу',sets,push,90),
                        work('Тяга резинки к поясу стоя · проверь крепление',sets,legs,90),
                        work('Отжимания от высокой опоры на рукоятках · кисть прямо',sets,push+2,90),
                        work('Подъёмы на носки с опорой',sets,legs+4,60),
                        work('Лёжа на спине · поочерёдно опускай пятки, повторы на сторону',sets,6+w//2 if w<7 else 5,60)]
                else:
                    items += [work('Подтягивания с опорой ногами · плавное опускание',sets,pulls+2,120),
                        work('Приседания до стула без падения на сиденье',sets,legs+2,90),
                        work('Отжимания на упорах с возвышения · кисть прямо',sets,push+2,90),
                        work('Ягодичный мост с паузой вверху',sets,legs),
                        work('Подъёмы на носки с опорой',sets,legs+4,60)]
            elif day==1:
                items += [clock('Ходьба в темпе, при котором можно говорить фразами',60*[20,22,25,28,30,32,35,20][w])]
            else:
                for r in range(rounds):
                    items += [clock(f'Интервал {r+1}/{rounds} · Бодрая ходьба без спринта',120),
                              clock(f'Интервал {r+1}/{rounds} · Спокойная ходьба',120)]
            items += [clock('Заминка · Постепенно замедляй ходьбу',300)]
        days.append(dict(title=title,items=items))
pathlib.Path('app/src/main/assets/demo.lrtraining').write_text(json.dumps(dict(version=1,title='Сила и выносливость',days=days),ensure_ascii=False,indent=2))
