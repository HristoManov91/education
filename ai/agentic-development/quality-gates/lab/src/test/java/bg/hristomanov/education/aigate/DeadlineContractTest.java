package bg.hristomanov.education.aigate;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineContractTest {
    @Test void canonicalDateIsParsedExactly() {
        assertEquals(LocalDate.of(2024, 2, 3), StrictDeadline.parse("02/03/2024"));
    }

    @Test void leapDayIsValidOnlyInLeapYear() {
        assertEquals(LocalDate.of(2024, 2, 29), StrictDeadline.parse("02/29/2024"));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse("02/29/2023"));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse("02/29/1900"));
        assertEquals(LocalDate.of(2000, 2, 29), StrictDeadline.parse("02/29/2000"));
    }

    @Test void rejectsImpossibleCalendarDates() {
        for (String value : List.of("02/30/2024", "04/31/2024", "13/01/2024", "01/00/2024", "00/10/2024")) {
            assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse(value), value);
        }
    }

    @Test void rejectsNonCanonicalYearWidthsAndSigns() {
        for (String value : List.of("02/03/24", "02/03/20245", "02/03/+2024", "02/03/-0001", "02/03/0000")) {
            assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse(value), value);
        }
    }

    @Test void rejectsVariableMonthAndDayWidth() {
        for (String value : List.of("2/03/2024", "02/3/2024", "2/3/2024", "002/03/2024")) {
            assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse(value), value);
        }
    }

    @Test void rejectsTrailingPrefixWhitespaceWrongSeparatorAndUnicodeDigits() {
        for (String value : List.of("02/03/2024junk", "x02/03/2024", " 02/03/2024",
                "02/03/2024 ", "02/03/2024\n", "02-03-2024", "０２/０３/２０２４", "")) {
            assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse(value), value);
        }
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse(null));
    }

    @Test void supportedYearBoundariesRoundTrip() {
        assertEquals(LocalDate.of(1, 1, 1), StrictDeadline.parse("01/01/0001"));
        assertEquals(LocalDate.of(9999, 12, 31), StrictDeadline.parse("12/31/9999"));
        assertEquals("01/01/0001", StrictDeadline.format(LocalDate.of(1, 1, 1)));
        assertEquals("12/31/9999", StrictDeadline.format(LocalDate.of(9999, 12, 31)));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.format(LocalDate.of(0, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.format(LocalDate.of(10000, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.format(null));
    }

    @Test void strictLegacyFormatterStillAcceptsWrongYearAndPartialInput() {
        SimpleDateFormat legacy = legacy();
        for (String value : List.of("02/03/24", "02/03/20245", "2/3/2024", "02/03/2024junk")) {
            assertNotNull(legacy.parse(value, new ParsePosition(0)), value);
        }
    }

    @Test void fullConsumptionPatchStillDoesNotEnforceCanonicalWidths() {
        assertFalse(fullConsumption("02/03/2024junk"));
        assertTrue(fullConsumption("02/03/24"));
        assertTrue(fullConsumption("02/03/20245"));
        assertTrue(fullConsumption("2/3/2024"));
    }

    @Test void happyPathAloneCannotDistinguishTheBrokenImplementation() {
        assertTrue(fullConsumption("02/03/2024"));
        assertEquals(LocalDate.of(2024, 2, 3), StrictDeadline.parse("02/03/2024"));
        assertThrows(IllegalArgumentException.class, () -> StrictDeadline.parse("02/03/24"));
    }

    private static SimpleDateFormat legacy() {
        SimpleDateFormat formatter = new SimpleDateFormat("MM/dd/yyyy", Locale.ROOT);
        formatter.setLenient(false);
        formatter.setTimeZone(TimeZone.getTimeZone("UTC"));
        return formatter;
    }

    private static boolean fullConsumption(String input) {
        ParsePosition position = new ParsePosition(0);
        Date result = legacy().parse(input, position);
        return result != null && position.getIndex() == input.length();
    }
}
