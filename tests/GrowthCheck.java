package dev.liferpg.pilot;
import java.util.Arrays;
class GrowthCheck {
    public static void main(String[] args){
        assert Arrays.equals(Growth.scores(0,0,0,0,0,0,0,0),new int[8]);
        int[] sample={2,3,1,1,4,2,2,6};
        for(int i=0;i<3;i++)assert Arrays.equals(sample,Growth.scores(2,1,1,1,1,3,1,1));
        for(int s:Growth.scores(200,150,150,200,125,300,200,100))assert s==100;
        System.out.println("Growth OK");
    }
}
