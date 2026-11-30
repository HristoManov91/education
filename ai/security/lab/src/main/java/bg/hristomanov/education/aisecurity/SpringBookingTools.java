package bg.hristomanov.education.aisecurity;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Spring AI adapter; no model, HTTP server or credentials are started by this module. */
public final class SpringBookingTools {
    private static final String ACTOR = "trustedActor";
    private final BookingGateway gateway;
    public SpringBookingTools(BookingGateway gateway) { this.gateway = gateway; }

    /** Called only by server code after Resource Server validated issuer, signature, audience and expiry. */
    public static ToolContext contextFor(JwtAuthenticationToken authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new SecurityException("Authentication required");
        }
        var jwt = authentication.getToken();
        Set<String> scopes = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("SCOPE_"))
                .map(a -> a.substring("SCOPE_".length()))
                .collect(Collectors.toUnmodifiableSet());
        var actor = new BookingGateway.Actor(jwt.getClaimAsString("tenant"), jwt.getSubject(), scopes);
        return new ToolContext(Map.of(ACTOR, actor));
    }
    private static BookingGateway.Actor actor(ToolContext context) {
        if (context == null || !(context.getContext().get(ACTOR) instanceof BookingGateway.Actor actor)) {
            throw new SecurityException("Missing trusted context");
        }
        return actor;
    }
    @Tool(description = "Read a booking belonging to the authenticated user")
    public BookingGateway.BookingView readBooking(String bookingId, ToolContext context) {
        return gateway.read(actor(context), bookingId);
    }
    @Tool(description = "Request cancellation; requires separate user approval")
    public BookingGateway.Pending requestCancellation(String bookingId, ToolContext context) {
        return gateway.requestCancellation(actor(context), bookingId);
    }
    // Intentionally no @Tool method to approve or execute a cancellation.
}
