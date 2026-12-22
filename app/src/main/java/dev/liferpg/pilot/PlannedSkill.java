package dev.liferpg.pilot;

enum PracticeTier {
    EASY("Простые",100,0xff207346),
    MEDIUM("Средние",300,0xffad4905),
    HARD("Сложные",Integer.MAX_VALUE,0xffae303a);

    final String label;
    final int maxHours,fill;
    PracticeTier(String label,int maxHours,int fill){
        this.label=label;
        this.maxHours=maxHours;
        this.fill=fill;
    }
    String range(){
        if(this==EASY)return "до "+maxHours+" ч";
        if(this==MEDIUM)return (EASY.maxHours+1)+"–"+maxHours+" ч";
        return "свыше "+MEDIUM.maxHours+" ч";
    }
}

// Estimates for display only. These entries never become daily quests.
final class PlannedSkill {
    static final PlannedSkill[] ALL={
        new PlannedSkill("Малярное дело",50),
        new PlannedSkill("Кулинария",80),
        new PlannedSkill("Шитьё",100),
        new PlannedSkill("Вождение",120),
        new PlannedSkill("Слесарное дело",180),
        new PlannedSkill("Мастер на все руки",220),
        new PlannedSkill("Рисование",250),
        new PlannedSkill("3D-моделирование",300),
        new PlannedSkill("Автомеханика",400),
        new PlannedSkill("Игра на музыкальных инструментах",450),
        new PlannedSkill("Программирование",500),
        new PlannedSkill("Иностранные языки",600)
    };
    final String title;
    final int hours;
    PlannedSkill(String title,int hours){
        this.title=title;
        this.hours=hours;
    }
    PracticeTier tier(){
        if(hours<=PracticeTier.EASY.maxHours)return PracticeTier.EASY;
        if(hours<=PracticeTier.MEDIUM.maxHours)return PracticeTier.MEDIUM;
        return PracticeTier.HARD;
    }
}
