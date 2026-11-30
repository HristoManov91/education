package bg.hristomanov.education.hperf;
class AdvancedQueryTest extends AdvancedQueryContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_advanced_query"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
