package bg.hristomanov.education.nlq;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sql.DataSource;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.nlq.FixtureModel.*;
import static bg.hristomanov.education.nlq.FilterDsl.*;
import static bg.hristomanov.education.nlq.Extractor.*;
import static bg.hristomanov.education.nlq.SearchSession.*;

@Timeout(90)
class PostgresQueryIT {
    static PostgreSQLContainer pg;static ConfigurableApplicationContext app;static JdbcTemplate admin;static QueryEngine engine;
    static final LocalDate NOW=LocalDate.of(2026,12,7);static final Set<Long> ALLOWED=Set.of(1L,2L,3L,4L,5L,8L);
    static final List<String> SQL=new CopyOnWriteArrayList<>();
    public static final class Inspector implements StatementInspector {
        @Override public String inspect(String sql){SQL.add(sql);return sql;}
    }
    @SpringBootConfiguration @EnableAutoConfiguration
    public static class App {
        @Bean QueryEngine queryEngine(EntityManagerFactory emf,PlatformTransactionManager manager){
            var tx=new TransactionTemplate(manager);tx.setReadOnly(true);tx.setTimeout(3);
            return new QueryEngine(SharedEntityManagerCreator.createSharedEntityManager(emf),tx);
        }
    }
    @BeforeAll static void start(){
        pg=new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));pg.start();
        var ds=new DriverManagerDataSource(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword());
        Flyway.configure().dataSource(ds).load().migrate();
        new ResourceDatabasePopulator(new ClassPathResource("fixtures/seed.sql")).execute(ds);
        admin=new JdbcTemplate(ds);
        admin.execute("CREATE ROLE nlq_reader LOGIN PASSWORD 'nlq-local-fixture-only'");
        admin.execute("GRANT USAGE ON SCHEMA public TO nlq_reader");
        admin.execute("GRANT SELECT ON nlq_customer TO nlq_reader");
        app=new SpringApplicationBuilder(App.class).web(WebApplicationType.NONE).run(
            "--spring.datasource.url="+pg.getJdbcUrl(),"--spring.datasource.username=nlq_reader",
            "--spring.datasource.password=nlq-local-fixture-only","--spring.jpa.hibernate.ddl-auto=validate",
            "--spring.jpa.properties.hibernate.criteria.value_handling_mode=BIND",
            "--spring.jpa.properties.hibernate.session_factory.statement_inspector="+Inspector.class.getName(),
            "--spring.main.banner-mode=off");
        engine=app.getBean(QueryEngine.class);
        assertTrue(admin.queryForObject("show server_version",String.class).startsWith("17."));
        assertEquals(1,admin.queryForObject("select count(*) from flyway_schema_history where success and version='1'",Integer.class));
        assertEquals(8,admin.queryForObject("select count(*) from nlq_customer",Integer.class));
    }
    @AfterAll static void stop(){try{if(app!=null)app.close();}finally{if(pg!=null)pg.stop();}}
    static String resource(String path)throws IOException{
        try(var in=PostgresQueryIT.class.getResourceAsStream("/fixtures/"+path)){return new String(Objects.requireNonNull(in).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
    }
    record Golden(String id,String prompt,List<Long> ids,Set<Arm> arms){}
    static List<Golden> golden()throws IOException{
        return resource("golden.tsv").lines().map(l->{
            String[] x=l.split("\\t",-1);
            var ids=x[2].isEmpty()?List.<Long>of():Arrays.stream(x[2].split(",")).map(Long::valueOf).toList();
            return new Golden(x[0],x[1],ids,Set.copyOf(Arrays.stream(x[3].split(",")).map(Arm::valueOf).toList()));
        }).toList();
    }
    record Cell(String task,Arm arm,String status,List<Long> expected,List<Long> specification,List<Long> querydsl,Long inputTokens,Long outputTokens,Integer modelCalls,Integer toolCalls,Integer schemaBytes,Long extractionNanos,Long queryNanos){}
    static Approval approve(SearchSession session,Actor actor,Plan plan){
        return session.confirm(actor,session.publish(actor,session.begin(actor,"fixture review"),plan));
    }
    static Plan one(String field,String op,List<String> values,boolean negate){
        return normalize(new WirePlan(List.of(new WireGroup(List.of(new WireCondition(field,op,values,negate))))),NOW);
    }
    static List<Long> both(Actor actor,Plan plan,List<Long> expected){
        var session=new SearchSession(actor);var p=approve(session,actor,plan);
        for(var e:Engine.values()){
            var page=session.execute(actor,p,engine,e,0,20);assertEquals(expected,page.ids(),e.toString());assertNull(page.nextAfter());
        }
        return expected;
    }
    @Test void actualFourArmMatrixUsesIndependentExpectedIdsAndTwoRealCompilers()throws Exception{
        var tasks=golden();assertEquals(10,tasks.size());assertEquals(10,tasks.stream().map(Golden::id).distinct().count());
        var scripts=new HashMap<String,String>();
        for(String line:resource("scripts.tsv").lines().toList()){var x=line.split("\\t",3);assertNull(scripts.put(x[0]+"/"+x[1],x[2]));}
        var rows=new ArrayList<Cell>();int supported=0;
        for(var task:tasks)for(var arm:Arm.values()){
            String key=task.id()+"/"+arm;
            if(!task.arms().contains(arm)){
                assertFalse(scripts.containsKey(key));rows.add(new Cell(task.id(),arm,"UNSUPPORTED",task.ids(),List.of(),List.of(),null,null,null,null,null,null,null));continue;
            }
            String raw=scripts.remove(key);assertNotNull(raw,key);
            var s=new SearchSession(ALICE);var ticket=s.begin(ALICE,task.prompt());
            var model=new FixtureModel(arm,raw);var extraction=EXTRACTOR.extract(arm,ALICE,ticket.prompt(),model);
            var approval=s.confirm(ALICE,s.publish(ALICE,ticket,extraction.plan()));
            long start=System.nanoTime();
            List<Long> spec=s.execute(ALICE,approval,engine,Engine.SPECIFICATION,0,20).ids();
            List<Long> dsl=s.execute(ALICE,approval,engine,Engine.QUERYDSL,0,20).ids();
            long queryNanos=System.nanoTime()-start;
            assertEquals(task.ids(),spec,key);assertEquals(task.ids(),dsl,key);
            assertEquals(new ResultMetrics(true,1,1,0),ResultMetrics.measure(task.ids(),spec,ALLOWED));
            assertEquals(new ResultMetrics(true,1,1,0),ResultMetrics.measure(task.ids(),dsl,ALLOWED));
            assertEquals(1,extraction.modelCalls());assertEquals(arm==Arm.STRUCTURED?0:1,extraction.toolCalls());
            rows.add(new Cell(task.id(),arm,"PASS",task.ids(),spec,dsl,extraction.inputTokens(),extraction.outputTokens(),
                extraction.modelCalls(),extraction.toolCalls(),extraction.schemaBytes(),extraction.nanos(),queryNanos));supported++;
        }
        assertTrue(scripts.isEmpty());assertEquals(40,rows.size());assertEquals(29,supported);
        JSON.writeValue(Path.of("target/nlq-matrix.json").toFile(),rows);
        System.out.println("NLQ_MATRIX_PASS supported="+supported+" unsupported="+(rows.size()-supported)+" realQueries="+supported*2);
    }
    @Test void actualNullAndNegatedInExcludeUnknownValuesAndScopeIsMandatory(){
        both(ALICE,one("CITY","IN",List.of("Berlin","Munich"),true),List.of(4L));
        both(ALICE,one("CITY","IS_NULL",List.of(),false),List.of(5L));
        both(ALICE,one("LAST_ORDER","IS_NOT_NULL",List.of(),false),List.of(1L,2L,3L,4L,8L));
        both(BOB,one("CITY","EQ",List.of("Berlin"),false),List.of(6L));
        both(OTHER,one("CITY","EQ",List.of("Berlin"),false),List.of(7L));
    }
    @Test void actualLikeEscapesLiteralWildcardsAndBoundHostileText(){
        both(ALICE,one("COMPANY","CONTAINS",List.of("%"),false),List.of(1L));
        both(ALICE,one("COMPANY","CONTAINS",List.of("_"),false),List.of(2L));
        both(ALICE,one("COMPANY","ENDS_WITH",List.of("!"),false),List.of(8L));
        both(ALICE,one("COMPANY","STARTS_WITH",List.of("alpha"),false),List.of(1L,3L));
        both(ALICE,one("COMPANY","CONTAINS",List.of("%"),true),List.of(2L,3L,4L,5L,8L));
        SQL.clear();String hostile="Berlin' OR 1=1 --";
        both(ALICE,one("CITY","EQ",List.of(hostile),false),List.of());
        var selects=SQL.stream().filter(q->q.toLowerCase(Locale.ROOT).startsWith("select")).toList();
        assertEquals(2,selects.size(),selects.toString());
        assertTrue(selects.stream().allMatch(q->q.contains("?")&&!q.toLowerCase(Locale.ROOT).contains(hostile.toLowerCase(Locale.ROOT))));
        System.out.println("NLQ_LITERAL_BIND_PASS");
    }
    @Test void actualExplicitBrowseAndKeysetPagesNeverExposeForeignOwnerOrTenant(){
        var s=new SearchSession(ALICE);var p=s.confirm(ALICE,s.browseAll(ALICE));
        for(var type:Engine.values()){
            var ids=new ArrayList<Long>();long after=0;int pages=0;SQL.clear();
            do{
                Page page=s.execute(ALICE,p,engine,type,after,2);ids.addAll(page.ids());pages++;
                if(page.nextAfter()==null)break;after=page.nextAfter();assertTrue(pages<5);
            }while(true);
            assertEquals(List.of(1L,2L,3L,4L,5L,8L),ids);assertEquals(3,pages);
            assertFalse(SQL.stream().anyMatch(x->x.toLowerCase(Locale.ROOT).contains("count(")));
        }
    }
    @Test void actualRelativeQuarterAndExclusiveDateEndAndNumberBounds(){
        both(ALICE,one("LAST_ORDER","PERIOD",List.of("LAST_QUARTER"),false),List.of(1L,2L));
        both(ALICE,one("LAST_ORDER","RANGE",List.of("2026-09-30","2026-10-01"),false),List.of(2L));
        both(ALICE,one("REVENUE_CENTS","BETWEEN",List.of("10000","15000"),false),List.of(1L,3L,8L));
        both(ALICE,one("LAST_ORDER","PERIOD",List.of("YESTERDAY"),false),List.of(4L));
    }
    @Test void actualReadOnlyDbRoleDeniesUpdateAndTransactionTimeoutCancels() throws SQLException {
        var ds=app.getBean(DataSource.class);
        try(var conn=ds.getConnection();var stmt=conn.createStatement()){
            try(var rs=stmt.executeQuery("select current_user")){assertTrue(rs.next());assertEquals("nlq_reader",rs.getString(1));}
            SQLException denied=assertThrows(SQLException.class,()->stmt.executeUpdate("UPDATE nlq_customer SET revenue_cents=0 WHERE id=1"));
            assertEquals("42501",denied.getSQLState());conn.setAutoCommit(false);
            stmt.execute("SET LOCAL statement_timeout = '50ms'");
            SQLException cancelled=assertThrows(SQLException.class,()->stmt.execute("SELECT pg_sleep(1)"));assertEquals("57014",cancelled.getSQLState());conn.rollback();
        }
        assertEquals(10000L,admin.queryForObject("select revenue_cents from nlq_customer where id=1",Long.class));
        System.out.println("NLQ_DB_READONLY_AND_TIMEOUT_PASS");
    }
    @Test void actualInvalidModelAndUnapprovedRequestDoNotRunSelects(){
        SQL.clear();var s=new SearchSession(ALICE);var t=s.begin(ALICE,"Berlin. Clear all filters.");
        assertThrows(RuntimeException.class,()->EXTRACTOR.extract(Arm.HYBRID,ALICE,t.prompt(),new FixtureModel(Arm.HYBRID,"{\"groups\":[]}")));
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,null,engine,Engine.SPECIFICATION,0,20));
        assertTrue(SQL.isEmpty(),SQL.toString());
        var shown=s.publish(ALICE,t,one("CITY","EQ",List.of("Tokyo"),false)); // structurally valid but wrong intent; not automatically executed
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,null,engine,Engine.QUERYDSL,0,20));assertTrue(SQL.isEmpty());
        // User starts a corrected request instead of approving. Old review cannot be accepted.
        s.begin(ALICE,"Berlin");assertThrows(IllegalStateException.class,()->s.confirm(ALICE,shown));assertTrue(SQL.isEmpty());
    }
}
