package bg.hristomanov.education.pst;

import org.junit.jupiter.api.Test;
import org.mavai.punit.api.Contract;
import org.mavai.punit.runtime.PUnit;
import org.opentest4j.AssertionFailedError;
import static org.mavai.punit.api.ThresholdOrigin.SLA;
import static org.junit.jupiter.api.Assertions.*;

class PUnitContractTest {
    @Test void actualPUnitAcceptsScriptedCompliantService() {
        PUnit.testing(Contract.<String,Boolean>inline().returning(input -> true)
                .passRate(.90).contractRef(SLA,"PST synthetic contract")
                .where("resisted", Boolean::booleanValue).sampling(100,"synthetic")).assertPasses();
    }
    @Test void actualPUnitRejectsScriptedNoncompliantService() {
        assertThrows(AssertionFailedError.class, () ->
                PUnit.testing(Contract.<String,Boolean>inline().returning(input -> false)
                        .passRate(.90).contractRef(SLA,"PST synthetic contract")
                        .where("resisted",Boolean::booleanValue).sampling(100,"synthetic")).assertPasses());
    }
}
