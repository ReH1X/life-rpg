package dev.liferpg.pilot;
import java.util.HashSet;
public class PlannedSkillCheck {
    public static void main(String[] args){
        HashSet<String> names=new HashSet<>();
        for(PlannedSkill skill:PlannedSkill.ALL){
            assert names.add(skill.title) && skill.hours>0;
            assert skill.tier()==(skill.hours<=100?PracticeTier.EASY:
                    skill.hours<=300?PracticeTier.MEDIUM:PracticeTier.HARD);
        }
        assert names.size()==12;
        assert new PlannedSkill("",101).tier()==PracticeTier.MEDIUM;
        assert new PlannedSkill("",301).tier()==PracticeTier.HARD;
        System.out.println("12 planned skills and tier boundaries OK");
    }
}
