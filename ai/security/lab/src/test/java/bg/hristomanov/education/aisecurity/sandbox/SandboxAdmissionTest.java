package bg.hristomanov.education.aisecurity.sandbox;

import org.junit.jupiter.api.Test;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import static bg.hristomanov.education.aisecurity.sandbox.SandboxAdmission.*;
import static bg.hristomanov.education.aisecurity.sandbox.CredentialBroker.*;
import static org.junit.jupiter.api.Assertions.*;

class SandboxAdmissionTest {
    private static final byte[] KIT = "abc".getBytes(StandardCharsets.UTF_8);
    private static final String HASH = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final Route READ = new Route("github", "education", Operation.READ_ISSUES, "GET",
            URI.create("https://api.example.invalid/repos/education/issues"));
    private static final Limits LIMITS = new Limits(500, 256, 64, 120);
    private static final Set<Mount> MOUNTS = Set.of(Mount.TASK_WORKSPACE_READ_WRITE, Mount.FIXTURE_READ_ONLY);

    private Manifest fixture(SandboxAdmission.Runtime runtime, Set<Mount> mounts, Set<Route> routes,
                             Set<String> credentials, Limits limits, boolean nonRoot,
                             boolean noNewPrivileges, boolean defaultDeny, boolean hostDaemon) {
        return new Manifest(runtime, mounts, routes, credentials, limits, nonRoot, noNewPrivileges,
                defaultDeny, hostDaemon);
    }
    private Manifest safe() {
        return fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS, Set.of(READ), Set.of("fixture"),
                LIMITS, true, true, true, false);
    }
    private Approval approval() { return new Approval(HASH, safe()); }

    @Test void digestIsComputedFromActualBytesAndApprovedManifestAdmitted() {
        assertEquals(HASH, digest(KIT));
        assertTrue(permitted(approval(), KIT, safe()));
        assertFalse(permitted(approval(), "abcd".getBytes(StandardCharsets.UTF_8), safe()));
    }

    @Test void requiresApprovedIsolationAndResourceCeiling() {
        assertFalse(permitted(approval(), KIT, fixture(SandboxAdmission.Runtime.CONTAINER, MOUNTS, Set.of(READ),
                Set.of("fixture"), LIMITS, true, true, true, false)));
        for (Limits excess : Set.of(new Limits(501, 256, 64, 120), new Limits(500, 257, 64, 120),
                new Limits(500, 256, 65, 120), new Limits(500, 256, 64, 121))) {
            assertFalse(permitted(approval(), KIT, fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS,
                    Set.of(READ), Set.of("fixture"), excess, true, true, true, false)));
        }
        assertThrows(IllegalArgumentException.class, () -> new Limits(0, 256, 64, 120));
    }

    @Test void hostHomeSshAndDockerSocketNeverBecomeAllowedMounts() {
        for (Mount mount : Set.of(Mount.HOST_HOME, Mount.HOST_SSH, Mount.HOST_DOCKER_SOCKET)) {
            Manifest unsafe = fixture(SandboxAdmission.Runtime.MICRO_VM, Set.of(mount), Set.of(READ),
                    Set.of("fixture"), LIMITS, true, true, true, false);
            assertFalse(permitted(approval(), KIT, unsafe));
            assertFalse(permitted(new Approval(HASH, unsafe), KIT, unsafe));
        }
    }

    @Test void kitCannotAddNewEndpointOrCredentialByRequestingIt() {
        Route extra = new Route("github", "education", Operation.CREATE_PR, "POST",
                URI.create("https://api.example.invalid/repos/education/pulls"));
        assertFalse(permitted(approval(), KIT, fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS,
                Set.of(READ, extra), Set.of("fixture"), LIMITS, true, true, true, false)));
        assertFalse(permitted(approval(), KIT, fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS,
                Set.of(READ), Set.of("fixture", "extra"), LIMITS, true, true, true, false)));
    }

    @Test void observedUnsafeRuntimeFlagsFailEvenForApprovedKit() {
        for (Manifest actual : Set.of(
                fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS, Set.of(READ), Set.of("fixture"), LIMITS, false, true, true, false),
                fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS, Set.of(READ), Set.of("fixture"), LIMITS, true, false, true, false),
                fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS, Set.of(READ), Set.of("fixture"), LIMITS, true, true, false, false),
                fixture(SandboxAdmission.Runtime.MICRO_VM, MOUNTS, Set.of(READ), Set.of("fixture"), LIMITS, true, true, true, true))) {
            assertFalse(permitted(approval(), KIT, actual));
        }
    }

    @Test void narrowerRuntimePolicyAndCapabilitiesAreAccepted() {
        Manifest narrow = fixture(SandboxAdmission.Runtime.MICRO_VM, Set.of(Mount.FIXTURE_READ_ONLY),
                Set.of(), Set.of(), new Limits(250, 128, 16, 30), true, true, true, false);
        assertTrue(permitted(approval(), KIT, narrow));
    }
}
