package bg.hristomanov.education.threatmodel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import static bg.hristomanov.education.threatmodel.PermissionApprovalService.Decision.ALLOW;
import static bg.hristomanov.education.threatmodel.PermissionApprovalService.Decision.DENY;
import static bg.hristomanov.education.threatmodel.PermissionApprovalService.Result.APPROVED;
import static bg.hristomanov.education.threatmodel.PermissionApprovalService.Result.DENIED;
import static bg.hristomanov.education.threatmodel.PermissionApprovalService.Result.PERMISSION_UNAVAILABLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionApprovalServiceTest {

    private record Approval(String actor, String owner) {}

    private final List<Approval> writes = new ArrayList<>();
    private final Authentication reviewer = actor("alice", "ROLE_REVIEWER");

    @Test
    void explicitAllowIsTheOnlyPathToTheWrite() throws Exception {
        List<Approval> checks = new ArrayList<>();
        var service = service((actor, owner) -> {
            checks.add(new Approval(actor, owner));
            return ALLOW;
        });

        assertThat(service.approve(reviewer, "alice")).isEqualTo(APPROVED);
        assertThat(checks).containsExactly(new Approval("alice", "alice"));
        assertThat(writes).containsExactly(new Approval("alice", "alice"));
    }

    @Test
    void explicitDenialDoesNotWrite() throws Exception {
        assertThat(service((actor, owner) -> DENY).approve(reviewer, "alice"))
                .isEqualTo(DENIED);
        assertThat(writes).isEmpty();
    }

    @Test
    void missingDecisionIsNotPermission() throws Exception {
        assertThat(service((actor, owner) -> null).approve(reviewer, "alice"))
                .isEqualTo(PERMISSION_UNAVAILABLE);
        assertThat(writes).isEmpty();
    }

    @Test
    void downstreamTimeoutDoesNotWrite() throws Exception {
        var service = service((actor, owner) -> { throw new TimeoutException("demo"); });
        assertThat(service.approve(reviewer, "alice")).isEqualTo(PERMISSION_UNAVAILABLE);
        assertThat(writes).isEmpty();
    }

    @Test
    void downstreamIoFailureDoesNotWrite() throws Exception {
        var service = service((actor, owner) -> { throw new IOException("demo"); });
        assertThat(service.approve(reviewer, "alice")).isEqualTo(PERMISSION_UNAVAILABLE);
        assertThat(writes).isEmpty();
    }

    @Test
    void localIdentityOwnershipAndRoleAreRequiredBeforeLookup() throws Exception {
        var calls = new AtomicInteger();
        var service = service((actor, owner) -> {
            calls.incrementAndGet();
            return ALLOW;
        });

        assertThat(service.approve(null, "alice")).isEqualTo(DENIED);
        assertThat(service.approve(reviewer, null)).isEqualTo(DENIED);
        assertThat(service.approve(reviewer, "bob")).isEqualTo(DENIED);
        assertThat(service.approve(actor("alice", "ROLE_USER"), "alice")).isEqualTo(DENIED);
        assertThat(calls.get()).isZero();
        assertThat(writes).isEmpty();
    }

    @Test
    void programmingFailurePropagatesRatherThanGrantingPermission() {
        var service = service((actor, owner) -> { throw new IllegalStateException("demo"); });
        assertThatThrownBy(() -> service.approve(reviewer, "alice"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(writes).isEmpty();
    }

    @Test
    void interruptedLookupPropagatesCancellationWithoutWriting() {
        var service = service((actor, owner) -> { throw new InterruptedException("demo"); });
        assertThatThrownBy(() -> service.approve(reviewer, "alice"))
                .isInstanceOf(InterruptedException.class);
        assertThat(writes).isEmpty();
    }

    @Test
    void failedWriteIsNotReportedAsApproved() {
        var service = new PermissionApprovalService(
                (actor, owner) -> ALLOW,
                (actor, owner) -> { throw new IllegalStateException("write failed"); });
        assertThatThrownBy(() -> service.approve(reviewer, "alice"))
                .isInstanceOf(IllegalStateException.class);
    }

    private PermissionApprovalService service(PermissionApprovalService.PermissionLookup lookup) {
        return new PermissionApprovalService(lookup,
                (actor, owner) -> writes.add(new Approval(actor, owner)));
    }

    private static Authentication actor(String name, String role) {
        return new UsernamePasswordAuthenticationToken(
                name, null, List.of(new SimpleGrantedAuthority(role)));
    }
}
