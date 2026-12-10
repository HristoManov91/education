package edu.extraction;

import java.time.*;
import java.util.Map;

final class Fixtures {
    private Fixtures(){}
    static final Clock CLOCK=Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"),ZoneOffset.UTC);
    static final String DOCUMENT="""
        Invoice DEMO-001
        Vendor SUP-1
        Date 2026-10-10
        Currency EUR
        L1: 2 units at 12.50
        L2: 1 unit at 5.00
        Net 30.00
        Rate 0.20
        Tax 6.00
        Total 36.00
        """;
    // Independently labeled exact expected values, not generated from the candidate or its parser.
    static final Map<String,String> EXPECTED=Map.ofEntries(
        Map.entry("invoiceId","DEMO-001"),Map.entry("vendorId","SUP-1"),
        Map.entry("date","2026-10-10"),Map.entry("currency","EUR"),
        Map.entry("line.L1.quantity","2"),Map.entry("line.L1.unitPrice","12.50"),
        Map.entry("line.L2.quantity","1"),Map.entry("line.L2.unitPrice","5.00"),
        Map.entry("net","30.00"),Map.entry("taxRate","0.20"),
        Map.entry("tax","6.00"),Map.entry("total","36.00"));
    static final String GOOD="""
        {"invoiceId":"DEMO-001","vendorId":"SUP-1","date":"2026-10-10","currency":"EUR",
        "lines":[{"lineId":"L1","quantity":2,"unitPrice":12.50},{"lineId":"L2","quantity":1,"unitPrice":5.00}],
        "net":30.00,"taxRate":0.20,"tax":6.00,"total":36.00}
        """;
    static final String WRONG=GOOD.replace("\"EUR\"","\"USD\"");
    static final String WRONG_TOTAL=GOOD.replace("\"total\":36.00","\"total\":37.00");
    static final String ONE_LINE="""
        {"invoiceId":"DEMO-001","vendorId":"SUP-1","date":"2026-10-10","currency":"EUR",
        "lines":[{"lineId":"L1","quantity":2,"unitPrice":12.50}],
        "net":25.00,"taxRate":0.20,"tax":5.00,"total":30.00}
        """;
    static final String NORMALIZED_VARIATION="""
        {"invoiceId":" DEMO-001 ","vendorId":"SUP-1","date":"2026-10-10","currency":" eur ",
        "lines":[{"lineId":"L2","quantity":1,"unitPrice":5},{"lineId":"L1","quantity":2,"unitPrice":12.5000}],
        "net":30,"taxRate":0.2,"tax":6,"total":36.0}
        """;
    static SourceVerification.Review review(){return new SourceVerification.Review(
        SourceVerification.digest(DOCUMENT),EXPECTED,"synthetic-independent-reviewer");}
}
