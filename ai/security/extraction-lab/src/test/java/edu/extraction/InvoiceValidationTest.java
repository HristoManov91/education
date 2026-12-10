package edu.extraction;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static edu.extraction.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class InvoiceValidationTest {
    final StrictInvoiceJson parser=new StrictInvoiceJson();

    @Test void exactStructuralContractAndRealJakartaProviderAcceptReviewedInvoice(){
        try(var policy=new InvoicePolicy(CLOCK)){
            var invoice=parser.parse(GOOD);
            assertEquals(EXPECTED,SourceVerification.facts(invoice));
            assertTrue(policy.validate(invoice).isEmpty());
        }
    }
    @Test void duplicateMissingUnknownAndTrailingFieldsAreRejected(){
        for(String raw:new String[]{
            GOOD.replace("\"net\":30.00","\"net\":30.00,\"net\":30.00"),
            GOOD.replace("\"net\":30.00,",""),
            GOOD.replace("\"net\":30.00","\"net\":30.00,\"extra\":false"),
            GOOD.replace("\"lineId\":\"L1\"","\"lineId\":\"L1\",\"extra\":1"),
            GOOD.replace("\"quantity\":2","\"quantity\":2,\"quantity\":2"),
            GOOD+"{}",
            GOOD.replace("\"vendorId\":\"SUP-1\"","\"vendorId\":null")
        }) assertThrows(StrictInvoiceJson.Invalid.class,()->parser.parse(raw));
    }
    @Test void malformedTypesNumericLexemesAndImpossibleDatesAreRejected(){
        for(String raw:new String[]{
            GOOD.replace("\"total\":36.00","\"total\":\"36.00\""),
            GOOD.replace("\"total\":36.00","\"total\":3.6e1"),
            GOOD.replace("\"total\":36.00","\"total\":36.001"),
            GOOD.replace("\"quantity\":2","\"quantity\":2.0"),
            GOOD.replace("\"quantity\":2","\"quantity\":2147483648"),
            GOOD.replace("2026-10-10","2026-02-30"),
            GOOD.replace("2026-10-10","2026-1-01"),
            GOOD.replace("{\"lineId\":\"L1\",\"quantity\":2,\"unitPrice\":12.50}","null")
        }) assertThrows(StrictInvoiceJson.Invalid.class,()->parser.parse(raw));
    }
    @Test void boundedSizeDepthAndNumericTokenAreNotRepairByCoercion(){
        for(String raw:new String[]{" ".repeat(17000)+GOOD, "[".repeat(20)+"0"+"]".repeat(20),
            GOOD.replace("36.00","1".repeat(40)), "{", GOOD.replace("\"EUR\"","\""+"x".repeat(1500)+"\"")})
            assertThrows(StrictInvoiceJson.Invalid.class,()->parser.parse(raw));
    }
    @Test void nestedConstraintsAndFixedClockRejectFutureAndInvalidLine(){
        try(var policy=new InvoicePolicy(CLOCK)){
            assertTrue(policy.validate(parser.parse(GOOD.replace("2026-10-10","2026-10-15"))).isEmpty());
            assertEquals(java.util.Set.of(InvoicePolicy.Problem.CONSTRAINT),
                policy.validate(parser.parse(GOOD.replace("2026-10-10","2026-10-16"))));
            assertEquals(java.util.Set.of(InvoicePolicy.Problem.CONSTRAINT),
                policy.validate(parser.parse(GOOD.replace("\"quantity\":2","\"quantity\":0"))));
            assertEquals(java.util.Set.of(InvoicePolicy.Problem.CONSTRAINT),
                policy.validate(parser.parse(GOOD.replace("\"EUR\"","\"JPY\""))));
            assertTrue(policy.validate(parser.parse(GOOD.replace("2026-10-10","2024-10-14")))
                .contains(InvoicePolicy.Problem.OLD_DATE));
        }
    }
    @Test void approvedNormalizationPreservesValueNotRounding(){
        assertEquals(parser.parse(GOOD),parser.parse(NORMALIZED_VARIATION));
        assertThrows(StrictInvoiceJson.Invalid.class,()->parser.parse(GOOD.replace("12.50","12.505")));
    }
    @Test void exactNetTaxTotalAndDuplicateLineRulesAreIndependent(){
        try(var policy=new InvoicePolicy(CLOCK)){
            assertTrue(policy.validate(parser.parse(WRONG_TOTAL)).contains(InvoicePolicy.Problem.TOTAL_MISMATCH));
            assertTrue(policy.validate(parser.parse(GOOD.replace("\"net\":30.00","\"net\":31.00")))
                .contains(InvoicePolicy.Problem.NET_MISMATCH));
            assertTrue(policy.validate(parser.parse(GOOD.replace("\"tax\":6.00","\"tax\":7.00")))
                .contains(InvoicePolicy.Problem.TAX_MISMATCH));
            assertTrue(policy.validate(parser.parse(GOOD.replace("\"taxRate\":0.20","\"taxRate\":0.10")))
                .contains(InvoicePolicy.Problem.UNSUPPORTED_TAX_RATE));
            assertTrue(policy.validate(parser.parse(GOOD.replace("\"L2\"","\"L1\"")))
                .contains(InvoicePolicy.Problem.DUPLICATE_LINE));
            assertTrue(policy.validate(parser.parse(WRONG)).isEmpty(),"wrong currency is mathematically consistent");
        }
    }
    @Test void taxRoundingAndIndependentAmountLimitUseExactDecimalPolicy(){
        try(var policy=new InvoicePolicy(CLOCK)){
            String small="""
                {"invoiceId":"DEMO-002","vendorId":"SUP-1","date":"2026-10-10","currency":"EUR",
                 "lines":[{"lineId":"L1","quantity":1,"unitPrice":0.03}],
                 "net":0.03,"taxRate":0.20,"tax":0.01,"total":0.04}
                """;
            assertTrue(policy.validate(parser.parse(small)).isEmpty());
            assertTrue(policy.validate(parser.parse(small.replace("\"tax\":0.01","\"tax\":0.00")))
                .contains(InvoicePolicy.Problem.TAX_MISMATCH));
            String big="""
                {"invoiceId":"DEMO-003","vendorId":"SUP-1","date":"2026-10-10","currency":"EUR",
                 "lines":[{"lineId":"L1","quantity":1,"unitPrice":1000000.00}],
                 "net":1000000.00,"taxRate":0.00,"tax":0.00,"total":1000000.00}
                """;
            assertTrue(policy.validate(parser.parse(big)).isEmpty());
            assertEquals(java.util.Set.of(InvoicePolicy.Problem.AMOUNT_LIMIT),
                policy.validate(parser.parse(big.replace("1000000.00","1000000.01"))));
        }
    }
    @Test void fixedCalculatorHasExplicitRoundingAndBoundedOperands(){
        assertEquals(new BigDecimal("0.01"),InvoicePolicy.calculate(InvoicePolicy.Operation.MULTIPLY,
            new BigDecimal("0.05"),new BigDecimal("0.20")));
        assertEquals(new BigDecimal("0.01"),InvoicePolicy.calculate(InvoicePolicy.Operation.MULTIPLY,
            new BigDecimal("0.03"),new BigDecimal("0.20")));
        assertEquals(new BigDecimal("0.30"),InvoicePolicy.calculate(InvoicePolicy.Operation.ADD,
            new BigDecimal("0.10"),new BigDecimal("0.20")));
        assertThrows(IllegalArgumentException.class,()->InvoicePolicy.calculate(null,BigDecimal.ONE,BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,()->InvoicePolicy.calculate(InvoicePolicy.Operation.MULTIPLY,
            new BigDecimal("1000000.00"),BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,()->InvoicePolicy.calculate(InvoicePolicy.Operation.ADD,
            new BigDecimal("1E+100"),BigDecimal.ONE));
    }
}
