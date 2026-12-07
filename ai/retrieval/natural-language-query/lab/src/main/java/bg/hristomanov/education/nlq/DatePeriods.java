package bg.hristomanov.education.nlq;

import java.time.*;
import java.time.temporal.TemporalAdjusters;

public final class DatePeriods {
    private DatePeriods(){}
    public enum Period { TODAY,YESTERDAY,LAST_WEEK,LAST_MONTH,LAST_QUARTER,LAST_YEAR,THIS_MONTH,THIS_YEAR }
    public record Range(LocalDate from,LocalDate toExclusive){
        public Range{if(from==null||toExclusive==null||!from.isBefore(toExclusive))throw new IllegalArgumentException("Invalid range");}
        public Instant start(ZoneId zone){return from.atStartOfDay(zone).toInstant();}
        public Instant end(ZoneId zone){return toExclusive.atStartOfDay(zone).toInstant();}
    }
    public static Range resolve(Period p,LocalDate now){
        var month=now.withDayOfMonth(1);var year=now.withDayOfYear(1);
        var monday=now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        var quarter=LocalDate.of(now.getYear(),((now.getMonthValue()-1)/3)*3+1,1);
        return switch(p){
            case TODAY->new Range(now,now.plusDays(1));case YESTERDAY->new Range(now.minusDays(1),now);
            case LAST_WEEK->new Range(monday.minusWeeks(1),monday);
            case LAST_MONTH->new Range(month.minusMonths(1),month);
            case LAST_QUARTER->new Range(quarter.minusMonths(3),quarter);
            case LAST_YEAR->new Range(year.minusYears(1),year);
            case THIS_MONTH->new Range(month,month.plusMonths(1));
            case THIS_YEAR->new Range(year,year.plusYears(1));
        };
    }
    public static LocalDate today(Clock clock,ZoneId zone){return LocalDate.now(clock.withZone(zone));}
}
