package bg.hristomanov.education.hperf;

class AdvancedLockingTest extends AdvancedLockingContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_advanced_locking"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
