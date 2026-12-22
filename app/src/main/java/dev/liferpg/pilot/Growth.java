package dev.liferpg.pilot;
final class Growth {
    static final String[] names={"Сила","Выносливость","Логика","Память","Внимание","Творчество","Ловкость","Дисциплина"};
    static final int[] icons={5,6,13,12,14,15,7,18};
    static final String[] hints={
        "+2 за завершённую тренировку с упражнениями на повторения.",
        "+1 за дневную цель шагов и +1 за завершённую тренировку.",
        "+1 за каждый завершённый квест шахмат.",
        "+1 за день с выполненной целью чтения.",
        "+1 за дневную цель чтения и +1 за каждый завершённый квест навыка.",
        "+2 за каждый квест книжного ремесла.",
        "+1 за квест книжного ремесла и +1 за тренировку с повторениями.",
        "+1 за день с обеими целями чтения и шагов, +1 за тренировку и +1 за квест навыка."
    };
    static int[] scores(int workouts,int strength,int reading,int walking,int both,int quests,int chess,int books){
        int[] values={2*strength,walking+workouts,chess,reading,reading+quests,2*books,books+strength,both+workouts+quests};
        for(int i=0;i<values.length;i++)values[i]=Math.min(100,values[i]);
        return values;
    }
}
