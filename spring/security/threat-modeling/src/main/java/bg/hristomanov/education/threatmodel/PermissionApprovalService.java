package bg.hristomanov.education.threatmodel;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import org.springframework.security.core.Authentication;

/**
 * Лаборатория за отделяне на изричен отказ от невъзможност да проверим право.
 * Не е Spring bean и не добавя нов публичен endpoint.
 */
final class PermissionApprovalService {

    enum Decision { ALLOW, DENY }

    enum Result { APPROVED, DENIED, PERMISSION_UNAVAILABLE }

    @FunctionalInterface
    interface PermissionLookup {
        Decision check(String actor, String owner)
                throws IOException, TimeoutException, InterruptedException;
    }

    @FunctionalInterface
    interface ApprovalWriter {
        void approve(String actor, String owner);
    }

    private final RecordAccessPolicy localPolicy = new RecordAccessPolicy();
    private final PermissionLookup lookup;
    private final ApprovalWriter writer;

    PermissionApprovalService(PermissionLookup lookup, ApprovalWriter writer) {
        this.lookup = Objects.requireNonNull(lookup);
        this.writer = Objects.requireNonNull(writer);
    }

    Result approve(Authentication actor, String owner) throws InterruptedException {
        // Локалните правила важат и когато downstream услугата е достъпна.
        if (!localPolicy.canApprove(actor, owner)) {
            return Result.DENIED;
        }

        final Decision decision;
        try {
            decision = lookup.check(actor.getName(), owner);
        } catch (IOException | TimeoutException unavailable) {
            // Отказ на инфраструктурата не е доказателство за разрешение.
            return Result.PERMISSION_UNAVAILABLE;
        }

        if (decision == null) {
            return Result.PERMISSION_UNAVAILABLE;
        }
        if (decision != Decision.ALLOW) {
            return Result.DENIED;
        }

        // Едва след положително решение. Грешки в writer-а не се превръщат в успех.
        writer.approve(actor.getName(), owner);
        return Result.APPROVED;
    }
}
