package bg.hristomanov.education.hperf;

class RepositoryDesignTest extends RepositoryDesignContract {
    @Override protected String url() { return "jdbc:h2:mem:repository_design;DB_CLOSE_DELAY=-1"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
