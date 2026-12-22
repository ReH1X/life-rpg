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

# Additional offline plans use the same schema as imported blocks.
def save_plan(asset, title, schedule):
    path=pathlib.Path('app/src/main/assets')/(asset+'.lrtraining')
    path.write_text(json.dumps(dict(version=1,title=title,days=schedule),ensure_ascii=False,indent=2))

home=[]
run=[]
for w in range(8):
    n=[6,7,8,8,9,10,10,6][w]
    pairs=[5,6,6,7,7,8,8,5][w]
    for d in range(7):
        warm=clock('Разминка · Спокойная ходьба',300)
        cool=clock('Заминка · Спокойная ходьба с замедлением',300)
        items=[]
        title='Отдых'
        if d in (0,2,4):
            title=['Ноги и равновесие','Плечи и корпус','Сила и подвижность'][d//2]
            lower=[work('Вставание со стула · без рывков',2,n),
                   work('Подъём на носки · держись за спинку стула',2,n+2,60),
                   work('Отведение ноги в сторону стоя с опорой · на каждую сторону',2,n,60)]
            upper=[work('Сведение лопаток сидя · не поднимай плечи',2,n,45),
                   work('Ягодичный мост · не прогибай поясницу',2,n),
                   work('Поочерёдное опускание пяток лёжа · на каждую сторону',2,n,60)]
            moves=lower if d==0 else upper if d==2 else [lower[0],upper[0],lower[1],upper[1]]
            items=[warm,clock('Разминка · Небольшие круги плечами',30),*moves,
                   work('Подвижность · Сидя потяни носки на себя и от себя',1,10,0),cool]
        elif d in (1,5):
            title='Ходьба и гибкость'
            items=[warm,clock('Ходьба · Сохраняй разговорный темп',n*120),
                   clock('Заминка · Постепенно замедляй ходьбу',300),
                   clock('Растяжка икр у стены · Левая пятка на полу',20),
                   clock('Растяжка икр у стены · Правая пятка на полу',20)]
        home.append(dict(title=title,items=items))
        items=[]
        if d in (0,2,5):
            items=[warm]
            for i in range(pairs):
                items.extend([clock(f'Бег · Лёгкий темп, отрезок {i+1} из {pairs}',60),
                              clock('Ходьба · Спокойное восстановление',90)])
            items.append(cool)
        run.append(dict(title='Бег и ходьба' if items else 'Отдых',items=items))
save_plan('home','Дома со стулом',home)
save_plan('runwalk','Бег и ходьба',run)
