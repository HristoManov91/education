package bg.hristomanov.education.querycontracts;

class AdvancedSpringQueryTest extends AdvancedSpringQueryContract {
    @Override protected String url() { return "jdbc:h2:mem:advanced_spring_query;DB_CLOSE_DELAY=-1"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
