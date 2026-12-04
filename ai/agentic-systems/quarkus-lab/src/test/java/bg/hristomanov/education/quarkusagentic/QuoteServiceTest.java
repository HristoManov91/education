package bg.hristomanov.education.quarkusagentic;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class QuoteServiceTest {
    @Inject QuoteService service;

    @Test void quarkusCdiInvokesRealLangChain4jFlowWithFixtureModels() {
        assertEquals("EUR 149.00", service.quote("P1"));
        assertEquals("EUR 149.00", service.quote("P1"));
    }

    @Test void unsupportedProductRejectedBeforeModelInvocation() {
        assertThrows(IllegalArgumentException.class, () -> service.quote("unknown"));
    }
}
