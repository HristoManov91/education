package bg.hristomanov.education.aisecurity.sandbox;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;

/** Normalized teaching manifest; not an OCI or Docker kit parser. */
public final class SandboxAdmission {
    private SandboxAdmission() {}
    public enum Runtime { CONTAINER, MICRO_VM }
    public enum Mount { TASK_WORKSPACE_READ_WRITE, FIXTURE_READ_ONLY, HOST_HOME, HOST_SSH, HOST_DOCKER_SOCKET }
    public record Limits(int cpuMillis, long memoryMiB, int pids, int wallSeconds) {
        public Limits {
            if (cpuMillis <= 0 || memoryMiB <= 0 || pids <= 0 || wallSeconds <= 0) {
                throw new IllegalArgumentException("Resource limits required");
            }
        }
        boolean within(Limits cap) {
            return cpuMillis <= cap.cpuMillis && memoryMiB <= cap.memoryMiB
                    && pids <= cap.pids && wallSeconds <= cap.wallSeconds;
        }
    }
    public record Manifest(Runtime runtime, Set<Mount> mounts, Set<CredentialBroker.Route> routes,
                           Set<String> credentials, Limits limits,
                           boolean nonRoot, boolean noNewPrivileges, boolean defaultDenyEgress,
                           boolean hostDaemonAccess) {
        public Manifest {
            Objects.requireNonNull(runtime); mounts = Set.copyOf(mounts); routes = Set.copyOf(routes);
            credentials = Set.copyOf(credentials); Objects.requireNonNull(limits);
        }
    }
    public record Approval(String digest, Manifest ceiling) {
        public Approval {
            Objects.requireNonNull(digest); Objects.requireNonNull(ceiling);
            if (!digest.matches("sha256:[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid digest");
        }
    }

    /** Exact bytes are a synthetic kit fixture; trusted parser must bind manifest to actual artifact. */
    public static String digest(byte[] bytes) {
        try {
            return "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static boolean permitted(Approval approval, byte[] kitBytes, Manifest actual) {
        Objects.requireNonNull(approval); Objects.requireNonNull(actual);
        Manifest cap = approval.ceiling();
        return approval.digest().equals(digest(kitBytes)) && actual.runtime().ordinal() >= cap.runtime().ordinal()
                && cap.mounts().containsAll(actual.mounts())
                && actual.mounts().stream().allMatch(m -> m == Mount.TASK_WORKSPACE_READ_WRITE || m == Mount.FIXTURE_READ_ONLY)
                && cap.routes().containsAll(actual.routes()) && cap.credentials().containsAll(actual.credentials())
                && actual.limits().within(cap.limits()) && actual.nonRoot() && actual.noNewPrivileges()
                && actual.defaultDenyEgress() && !actual.hostDaemonAccess();
    }
}
