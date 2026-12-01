package bg.hristomanov.education.associationlifecycle;

class AssociationLifecycleTest extends AssociationLifecycleContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:association_lifecycle;DB_CLOSE_DELAY=-1"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
