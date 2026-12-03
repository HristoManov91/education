package bg.hristomanov.education.documentation;

/**
 * Избира само маршрут според броя редове. Не изпълнява export и не проверява права.
 */
public final class ExportPolicy {
    public enum Route { REJECT, SYNCHRONOUS, ASYNCHRONOUS }

    private static final long SYNC_LIMIT = 1_000;
    private static final long MAX_ROWS = 10_000;

    private ExportPolicy() {}

    // tag::export-route[]
    public static Route route(long rows) {
        if (rows <= 0 || rows > MAX_ROWS) {
            return Route.REJECT;
        }
        // Границата 1000 е включителна според бизнес договора.
        return rows <= SYNC_LIMIT ? Route.SYNCHRONOUS : Route.ASYNCHRONOUS;
    }
    // end::export-route[]
}
