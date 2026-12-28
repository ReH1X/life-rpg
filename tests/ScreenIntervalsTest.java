package dev.liferpg.pilot;
public class ScreenIntervalsTest {
    public static void main(String[] args) {
        ScreenIntervals s = new ScreenIntervals(100);
        s.display(10,true);
        s.lock(30,false);
        s.display(120,false);
        s.lock(121,true);
        s.display(140,true);
        s.lock(170,false);
        s.lock(175,false);
        s.reset(190);
        assert s.advance(200)==40;
        s.display(230,true);
        s.lock(245,false);
        assert s.advance(270)==65;
        s.lock(280,true);
        assert s.advance(300)==75;
    }
}
