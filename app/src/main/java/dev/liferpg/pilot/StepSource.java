package dev.liferpg.pilot;
final class StepSource {
    static int estimate(int calculated,String day,String tracker,String manual){
        return day.equals(tracker)||day.equals(manual)?0:calculated;
    }
}
