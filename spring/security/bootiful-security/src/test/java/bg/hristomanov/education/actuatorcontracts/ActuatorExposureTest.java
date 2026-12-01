package bg.hristomanov.education.actuatorcontracts;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.OperationType;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointsSupplier;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real Boot actuator discovery and security filter chain, in-process MVC, no public server. */
@SpringBootTest(classes=ActuatorExposureTest.Config.class, properties={
        "management.endpoints.access.default=none",
        "management.endpoints.access.max-permitted=read-only",
        "management.endpoint.health.access=read-only",
        "management.endpoint.persistencesummary.access=unrestricted",
        "management.endpoint.fixturehidden.access=read-only",
        "management.endpoints.web.exposure.include=health,persistencesummary",
        "management.endpoints.jmx.exposure.exclude=*",
        "management.endpoint.health.show-details=never"
})
@AutoConfigureMockMvc
class ActuatorExposureTest {
    private static final String PATH="/actuator/persistencesummary";
    private static final String PASSWORD="isolated-test-password";

    @Autowired MockMvc mvc;
    @Autowired WebEndpointsSupplier endpoints;
    @Autowired SummaryEndpoint summary;

    @Test void anonymousRequestIsRejectedByAuthentication() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    @Test void authenticatedNonOperatorIsRejected() throws Exception {
        mvc.perform(get(PATH).with(httpBasic("viewer",PASSWORD))).andExpect(status().isForbidden());
    }

    @Test void operatorReceivesOnlyBoundedAllowlistedSummaryFields() throws Exception {
        mvc.perform(get(PATH).with(httpBasic("operator",PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkedCount").value(3))
                .andExpect(jsonPath("$.warningCount").value(1))
                .andExpect(jsonPath("$.*",hasSize(2)));
    }

    @Test void readOnlyCapRemovesWriteOperationEvenForAuthorizedOperatorWithCsrf() throws Exception {
        var endpoint=endpoints.getEndpoints().stream()
                .filter(e -> e.getEndpointId().toString().equals("persistencesummary"))
                .findFirst().orElseThrow();
        assertThat(endpoint.getOperations()).extracting(op -> op.getType())
                .containsExactly(OperationType.READ);
        int before=summary.writes.get();
        mvc.perform(post(PATH).with(httpBasic("operator",PASSWORD)).with(csrf()))
                .andExpect(status().is4xxClientError());
        assertThat(summary.writes.get()).isEqualTo(before);
    }

    @Test void allowedButUnexposedEndpointIsAbsentAndUnrelatedPathsRemainDenied() throws Exception {
        assertThat(endpoints.getEndpoints()).extracting(e -> e.getEndpointId().toString())
                .contains("persistencesummary","health")
                .doesNotContain("fixturehidden","env","configprops");
        mvc.perform(get("/actuator/fixturehidden").with(httpBasic("operator",PASSWORD)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/actuator/env").with(httpBasic("operator",PASSWORD)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/not-a-management-endpoint").with(httpBasic("operator",PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Configuration(proxyBeanMethods=false)
    @EnableAutoConfiguration
    static class Config {
        @Bean SummaryEndpoint summaryEndpoint() { return new SummaryEndpoint(); }
        @Bean HiddenEndpoint hiddenEndpoint() { return new HiddenEndpoint(); }

        @Bean UserDetailsService users() {
            var encoder=PasswordEncoderFactories.createDelegatingPasswordEncoder();
            // Synthetic in-memory credentials in a test-only configuration.
            return new InMemoryUserDetailsManager(
                    User.withUsername("operator").password(encoder.encode(PASSWORD)).roles("OPS").build(),
                    User.withUsername("viewer").password(encoder.encode(PASSWORD)).roles("VIEWER").build());
        }

        @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
            // Fixed base path for this fixture. In production account for custom management
            // paths/ports and use Boot EndpointRequest with a deny-by-default fallback.
            return http.authorizeHttpRequests(a -> a
                            .requestMatchers("/actuator/**").hasRole("OPS")
                            .anyRequest().denyAll())
                    .httpBasic(Customizer.withDefaults()).build();
        }
    }

    @Endpoint(id="persistencesummary")
    public static class SummaryEndpoint {
        final AtomicInteger writes=new AtomicInteger();

        @ReadOperation
        public Map<String,Integer> summary() {
            // Fixed synthetic counters: no SQL, secrets, entity names or raw advisor messages.
            return Map.of("checkedCount",3,"warningCount",1);
        }

        // Test-only canary: the global read-only cap must remove this operation.
        @WriteOperation
        public void reset() { writes.incrementAndGet(); }
    }

    @Endpoint(id="fixturehidden")
    public static class HiddenEndpoint {
        @ReadOperation public Map<String,Boolean> info() { return Map.of("fixture",true); }
    }
}
