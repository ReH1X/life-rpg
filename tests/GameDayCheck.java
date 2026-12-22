package dev.liferpg.pilot;
import java.time.*;
import java.util.TimeZone;

public class GameDayCheck {
    public static void main(String[] args) {
        for (String id:new String[]{"Asia/Yekaterinburg","America/New_York","UTC","Europe/Moscow"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(id));
            Instant last=Instant.parse("2026-12-31T20:59:59.999Z");
            Instant midnight=last.plusMillis(1);
            assert GameDay.at(last).equals(LocalDate.of(2026,12,31));
            assert GameDay.untilReset(last)==1L;
            assert GameDay.at(midnight).equals(LocalDate.of(2027,1,1));
            assert GameDay.untilReset(midnight)==86400000L;
            assert GameDay.at(Instant.parse("2028-02-28T21:00:00Z")).equals(LocalDate.of(2028,2,29));
            assert Block.offset("2026-12-31",GameDay.at(midnight).toString())==1;
        }
        System.out.println("Moscow midnight checks passed");
    }
}
