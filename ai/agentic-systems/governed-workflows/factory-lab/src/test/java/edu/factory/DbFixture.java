package edu.factory;

import org.junit.jupiter.api.*;
import org.postgresql.ds.PGSimpleDataSource;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

abstract class DbFixture {
    PGSimpleDataSource admin,db;
    String schema;
    SpecQueue queue;

    @BeforeEach void openDatabase()throws Exception{
        if(!"true".equals(System.getenv("FACTORY_LAB_ENABLED")))
            throw new IllegalStateException("Start only disposable factory fixtures and opt in with FACTORY_LAB_ENABLED=true");
        admin=source(null);
        // Only a unique owned schema in the dedicated loopback CI database.
        schema="sf_"+UUID.randomUUID().toString().replace("-","");
        try(Connection c=admin.getConnection();Statement st=c.createStatement()){
            try(ResultSet r=st.executeQuery("SHOW server_version_num")){
                assertTrue(r.next());
                assertEquals(17,Integer.parseInt(r.getString(1))/10000,"actual PostgreSQL17 required");
            }
            st.execute("CREATE SCHEMA "+schema);
        }
        db=source(schema);
        try(var in=DbFixture.class.getResourceAsStream("/schema.sql")){
            assertNotNull(in);
            String ddl=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            try(Connection c=db.getConnection();Statement st=c.createStatement()){st.execute(ddl);}
        }
        queue=new SpecQueue(db);
    }
    private static PGSimpleDataSource source(String schema){
        var s=new PGSimpleDataSource();
        s.setServerNames(new String[]{"127.0.0.1"});
        s.setPortNumbers(new int[]{Integer.parseInt(System.getenv().getOrDefault("FACTORY_PG_PORT","15432"))});
        s.setDatabaseName("factory");
        s.setUser("factory");
        s.setPassword("factory-test-only");
        s.setConnectTimeout(5);
        s.setSocketTimeout(10);
        if(schema!=null)s.setCurrentSchema(schema);
        return s;
    }
    @AfterEach void closeDatabase()throws Exception{
        if(admin!=null&&schema!=null){
            try(Connection c=admin.getConnection();Statement st=c.createStatement()){st.execute("DROP SCHEMA IF EXISTS "+schema+" CASCADE");}
        }
    }
    Fixtures.Plan setup(String project,Readiness.Risk risk,Readiness.Spec... specs)throws Exception{
        var plan=Fixtures.reviewed(project,risk,specs);
        queue.createProject(project,Fixtures.BASE,Fixtures.CONFIG);
        queue.enqueue(plan.approved());
        return plan;
    }
    SpecQueue.Lease claim(String project)throws Exception{
        var c=queue.peek(project).orElseThrow();
        return queue.claim(c,c.spec(),c.config(),Fixtures.NOW,Fixtures.TTL).orElseThrow();
    }
}
