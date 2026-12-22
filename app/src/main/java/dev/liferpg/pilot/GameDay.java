package dev.liferpg.pilot;
import java.time.*;

final class GameDay {
    private static final ZoneId MOSCOW=ZoneId.of("Europe/Moscow");
    static LocalDate at(Instant time){return time.atZone(MOSCOW).toLocalDate();}
    static String today(){return at(Instant.now()).toString();}
    static long untilReset(Instant time){
        Instant next=at(time).plusDays(1).atStartOfDay(MOSCOW).toInstant();
        return Math.max(1,next.toEpochMilli()-time.toEpochMilli());
    }
}
