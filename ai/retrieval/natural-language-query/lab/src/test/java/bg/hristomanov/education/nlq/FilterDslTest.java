package bg.hristomanov.education.nlq;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.nlq.FilterDsl.*;
import static bg.hristomanov.education.nlq.DatePeriods.*;

class FilterDslTest {
    static final LocalDate NOW=LocalDate.of(2026,12,7);
    static WirePlan one(String field,String op,List<String> values,boolean negate){return new WirePlan(List.of(new WireGroup(List.of(new WireCondition(field,op,values,negate)))));}
    @Test void strictJsonRejectsUnknownDuplicateTrailingAndCoercedTypes(){
        String valid="{\"groups\":[{\"conditions\":[{\"field\":\"CITY\",\"operator\":\"EQ\",\"values\":[\"Berlin\"],\"negate\":false}]}]}";
        assertEquals(normalize(one("CITY","EQ",List.of("Berlin"),false),NOW),normalize(decode(valid),NOW));
        for(String bad:List.of(valid.replace("\"field\":\"CITY\"","\"field\":\"CITY\",\"field\":\"COMPANY\""),valid+" {}",valid.replace("\"Berlin\"","4"),
            valid.replace("false","\"false\""),valid.replace("\"field\":\"CITY\"","\"field\":\"CITY\",\"tenant\":\"other\""),"{\"groups\":[]}","{\"groups\":[{\"conditions\":[]}]}"))
            assertThrows(RuntimeException.class,()->normalize(decode(bad),NOW),bad);
    }
    @Test void invalidFieldOperatorArityAndEmptyLiteralRejectWholeProposal(){
        for(var p:List.of(one("TENANT","EQ",List.of("other"),false),one("CITY","GTE",List.of("Berlin"),false),
            one("CITY","EQ",List.of("Berlin","Munich"),false),one("CITY","EQ",List.of(" "),false),
            one("REVENUE_CENTS","BETWEEN",List.of("5","1"),false),one("REVENUE_CENTS","EQ",List.of("1.2"),false),
            one("LAST_ORDER","RANGE",List.of("2026-12-07","2026-12-07"),false),one("CITY","IS_NULL",List.of(),true)))
            assertThrows(RuntimeException.class,()->normalize(p,NOW),p.toString());
        var valid=one("CITY","EQ",List.of("Berlin"),false).groups().getFirst().conditions().getFirst();
        assertThrows(IllegalArgumentException.class,()->normalize(new WirePlan(List.of(new WireGroup(List.of(valid,new WireCondition("OWNER","EQ",List.of("bob"),false))))),NOW));
    }
    @Test void groupConditionAndValueBudgetsEnforced(){
        var x=one("CITY","EQ",List.of("Berlin"),false).groups().getFirst();
        assertThrows(IllegalArgumentException.class,()->normalize(new WirePlan(Collections.nCopies(4,x)),NOW));
        assertThrows(IllegalArgumentException.class,()->normalize(one("CITY","IN",List.of("a","b","c","d","e","f"),false),NOW));
        var cs=new ArrayList<WireCondition>();for(int i=0;i<9;i++)cs.add(condition("CITY","EQ","C"+i,false));
        assertThrows(IllegalArgumentException.class,()->normalize(new WirePlan(List.of(new WireGroup(cs))),NOW));
        var many=new ArrayList<WireCondition>();
        for(int i=0;i<5;i++)many.add(new WireCondition("CITY","IN",List.of("a"+i,"b"+i,"c"+i,"d"+i,"e"+i),false));
        assertThrows(IllegalArgumentException.class,()->normalize(new WirePlan(List.of(new WireGroup(many))),NOW));
    }
    @Test void textAliasesEscapedLikeAndExplicitNull(){
        assertEquals(normalize(one("CITY","EQ",List.of("Munich"),false),NOW),normalize(one("CITY","EQ",List.of("Мюнхен"),false),NOW));
        var c=(TextCondition)normalize(one("COMPANY","CONTAINS",List.of("!%_"),false),NOW).groups().getFirst().getFirst();
        assertEquals("%!!!%!_%",likePattern(c));
        assertEquals(new NullCondition(Field.CITY,true),normalize(one("CITY","IS_NULL",List.of(),false),NOW).groups().getFirst().getFirst());
    }
    @Test void previousQuarterAndYearAcrossJanuary(){
        assertEquals(new Range(LocalDate.of(2026,7,1),LocalDate.of(2026,10,1)),resolve(Period.LAST_QUARTER,NOW));
        var jan=LocalDate.of(2027,1,1);
        assertEquals(new Range(LocalDate.of(2026,10,1),jan),resolve(Period.LAST_QUARTER,jan));
        assertEquals(new Range(LocalDate.of(2026,1,1),jan),resolve(Period.LAST_YEAR,jan));
        assertEquals(new Range(LocalDate.of(2026,11,30),NOW),resolve(Period.LAST_WEEK,NOW));
    }
    @Test void leapDayAndStrictDateInput(){
        var march=LocalDate.of(2024,3,1);
        assertEquals(new Range(LocalDate.of(2024,2,1),march),resolve(Period.LAST_MONTH,march));
        assertEquals(new Range(LocalDate.of(2024,2,29),march),resolve(Period.YESTERDAY,march));
        assertThrows(RuntimeException.class,()->normalize(one("LAST_ORDER","EQ",List.of("2026-02-29"),false),NOW));
        assertThrows(RuntimeException.class,()->normalize(one("LAST_ORDER","EQ",List.of("07.12.2026"),false),NOW));
    }
    @Test void trustedZoneAndDstDayLengths(){
        var clock=Clock.fixed(Instant.parse("2026-12-06T22:30:00Z"),ZoneOffset.UTC);
        var zone=ZoneId.of("Europe/Sofia");
        assertEquals(NOW,today(clock,zone));assertEquals(NOW.minusDays(1),today(clock,ZoneOffset.UTC));
        var spring=resolve(Period.TODAY,LocalDate.of(2026,3,29));
        var autumn=resolve(Period.TODAY,LocalDate.of(2026,10,25));
        assertEquals(23,Duration.between(spring.start(zone),spring.end(zone)).toHours());
        assertEquals(25,Duration.between(autumn.start(zone),autumn.end(zone)).toHours());
    }
    @Test void relativePeriodNormalizesToTypedHalfOpenDates(){
        var result=normalize(one("LAST_ORDER","PERIOD",List.of("LAST_QUARTER"),false),NOW);
        assertEquals(new DateCondition(Op.RANGE,List.of(LocalDate.of(2026,7,1),LocalDate.of(2026,10,1)),false),result.groups().getFirst().getFirst());
    }
}
