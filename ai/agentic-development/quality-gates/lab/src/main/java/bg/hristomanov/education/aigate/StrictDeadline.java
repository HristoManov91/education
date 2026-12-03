package bg.hristomanov.education.aigate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.regex.Pattern;

/** Canonical date-only contract, not a timestamp or a timezone conversion. */
public final class StrictDeadline {
    private static final Pattern CANONICAL = Pattern.compile("[0-9]{2}/[0-9]{2}/[0-9]{4}");
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("MM/dd/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private StrictDeadline() {}

    // tag::strict-parse[]
    public static LocalDate parse(String value) {
        if (value == null || !CANONICAL.matcher(value).matches()) {
            throw new IllegalArgumentException("Expected MM/dd/yyyy");
        }
        try {
            LocalDate result = LocalDate.parse(value, FORMATTER);
            if (result.getYear() < 1) {
                throw new IllegalArgumentException("Year must be 0001–9999");
            }
            return result;
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid calendar date", ex);
        }
    }
    // end::strict-parse[]

    public static String format(LocalDate value) {
        if (value == null || value.getYear() < 1 || value.getYear() > 9999) {
            throw new IllegalArgumentException("Year must be 0001–9999");
        }
        return FORMATTER.format(value);
    }
}
