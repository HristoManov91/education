package bg.hristomanov.education.aisecurity;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class SpringBookingToolsTest {
    private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");
    private static JwtAuthenticationToken authenticated(String subject, String... scopes) {
        // Synthetic post-authentication fixture; this is NOT JWT signature validation.
        var jwt = Jwt.withTokenValue("fixture").header("alg", "RS256")
                .subject(subject).claim("tenant", "A").build();
        var authorities = Arrays.stream(scopes).map(s -> new SimpleGrantedAuthority("SCOPE_" + s)).toList();
        return new JwtAuthenticationToken(jwt, authorities);
    }
    @Test void trustedContextNotModelArgumentsProvidesPrincipal() {
        var gateway = new BookingGateway(Clock.fixed(NOW, ZoneOffset.UTC),
                new BookingGateway.Booking("A1", "A", "alice", NOW.plusSeconds(200_000), false, 1));
        var tools = new SpringBookingTools(gateway);
        var alice = SpringBookingTools.contextFor(authenticated("alice", "booking:read", "booking:cancel"));
        var bob = SpringBookingTools.contextFor(authenticated("bob", "booking:read", "booking:cancel"));
        assertEquals("A1", tools.readBooking("A1", alice).id());
        assertThrows(SecurityException.class, () -> tools.readBooking("A1", bob));
        assertThrows(SecurityException.class, () -> tools.readBooking("A1", new ToolContext(Map.of("subject", "alice"))));
        tools.requestCancellation("A1", alice);
        assertFalse(tools.readBooking("A1", alice).cancelled());
        var readOnly = SpringBookingTools.contextFor(authenticated("alice", "booking:read"));
        assertThrows(SecurityException.class, () -> tools.requestCancellation("A1", readOnly));
    }
    @Test void onlyReadAndRequestAreExposedAndContextIsNotApproval() {
        var names = Arrays.stream(SpringBookingTools.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Tool.class)).map(m -> m.getName())
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("readBooking", "requestCancellation"), names);
        var unauthenticated = authenticated("alice", "booking:read");
        unauthenticated.setAuthenticated(false);
        assertThrows(SecurityException.class, () -> SpringBookingTools.contextFor(unauthenticated));
        assertThrows(SecurityException.class, () -> SpringBookingTools.contextFor(null));
    }
}
