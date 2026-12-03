package bg.hristomanov.education.documentation;

import static bg.hristomanov.education.documentation.ExportPolicy.Route;
import static bg.hristomanov.education.documentation.ExportPolicy.Route.*;

public final class ExportPolicyProof {
    private static int cases;

    public static void main(String[] args) {
        // Очакванията идват от export-contract.adoc (вход SPECIFICATION.md), не от константите на implementation.
        expect("EXP-03", Long.MIN_VALUE, REJECT);
        expect("EXP-03", -1, REJECT);
        expect("EXP-03", 0, REJECT);
        expect("EXP-01", 1, SYNCHRONOUS);
        expect("EXP-01", 999, SYNCHRONOUS);
        expect("EXP-01", 1000, SYNCHRONOUS);
        expect("EXP-02", 1001, ASYNCHRONOUS);
        expect("EXP-02", 9999, ASYNCHRONOUS);
        expect("EXP-02", 10000, ASYNCHRONOUS);
        expect("EXP-03", 10001, REJECT);
        expect("EXP-03", Long.MAX_VALUE, REJECT);
        System.out.println("PASS: " + cases + " independent specification cases");
    }

    private static void expect(String requirement, long rows, Route expected) {
        Route actual = ExportPolicy.route(rows);
        if (actual != expected) {
            throw new AssertionError(requirement + " rows=" + rows + " expected=" + expected + " actual=" + actual);
        }
        cases++;
    }
}
