package bg.hristomanov.education.hperf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.procedure.ProcedureCall;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;

/** Actual Hibernate 7.4 + PG17; no Oracle runtime or L2 cache assertion. */
@Testcontainers
class PostgresRoutinePersistenceIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static SessionFactory factory;

    @Entity(name="RoutineInvoice")
    @Table(name="vm116_orm_invoice")
    static class Invoice {
        @Id private Long id;
        @Column(nullable=false) private int amount;
        @Version private long version;
        protected Invoice() {}
        Invoice(long id,int amount) { this.id=id;this.amount=amount; }
    }

    @BeforeAll static void setup() {
        var config=new Configuration().addAnnotatedClass(Invoice.class);
        String jdbcUrl=POSTGRES.getJdbcUrl();
        config.setProperty("hibernate.connection.url",jdbcUrl+(jdbcUrl.contains("?")?"&":"?")+"escapeSyntaxCallMode=callIfNoReturn");
        config.setProperty("hibernate.connection.username",POSTGRES.getUsername());
        config.setProperty("hibernate.connection.password",POSTGRES.getPassword());
        config.setProperty("hibernate.hbm2ddl.auto","create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache","false");
        factory=config.buildSessionFactory();
        try(var s=factory.openSession()) {
            var tx=s.beginTransaction();
            try {
                s.persist(new Invoice(1,10));s.persist(new Invoice(2,10));s.flush();
                s.doWork(c -> {
                    try(var st=c.createStatement()) {
                        st.execute("""
                            CREATE FUNCTION vm116_orm_amount(p_id bigint) RETURNS integer LANGUAGE sql STABLE
                            AS $$ SELECT amount FROM vm116_orm_invoice WHERE id=p_id $$
                            """);
                        st.execute("""
                            CREATE PROCEDURE vm116_orm_adjust(p_id bigint,p_delta integer)
                            LANGUAGE plpgsql AS $$
                            BEGIN
                              UPDATE vm116_orm_invoice SET amount=amount+p_delta,version=version+1 WHERE id=p_id;
                              IF NOT FOUND THEN RAISE EXCEPTION 'Missing invoice'; END IF;
                            END $$
                            """);
                    }
                });
                tx.commit();
            } finally { if(tx.isActive())tx.rollback(); }
        }
    }

    @AfterAll static void cleanup() {
        if(factory!=null) {
            try(var s=factory.openSession()) {
                var tx=s.beginTransaction();
                try {
                    s.doWork(c -> {
                        try(var st=c.createStatement()) {
                            st.execute("DROP FUNCTION IF EXISTS vm116_orm_amount(bigint)");
                            st.execute("DROP PROCEDURE IF EXISTS vm116_orm_adjust(bigint,integer)");
                        }
                    });
                    tx.commit();
                } finally { if(tx.isActive())tx.rollback(); }
            } finally { factory.close(); }
        }
    }

    @Test void explicitFlushMakesPendingEntityWriteVisibleToJdbcFunctionOnSameConnection() {
        try(var s=factory.openSession()) {
            var tx=s.beginTransaction();
            try {
                var invoice=s.find(Invoice.class,1L);
                invoice.amount=25;
                assertThat(readAmount(s,1)).isEqualTo(10); // doReturningWork doesn't flush dirty state
                s.flush();
                assertThat(readAmount(s,1)).isEqualTo(25);
            } finally { tx.rollback(); }
        }
        assertPersisted(1,10,0);
    }

    @Test void actualProcedureCallChangesDatabaseButManagedEntityNeedsRefreshAndRollbackStillWorks() {
        try(var s=factory.openSession()) {
            var tx=s.beginTransaction();
            try {
                var invoice=s.find(Invoice.class,2L);
                assertThat(invoice.amount).isEqualTo(10);
                assertThat(invoice.version).isZero();
                try(var call=s.createStoredProcedureQuery("vm116_orm_adjust").unwrap(ProcedureCall.class)) {
                    call.registerStoredProcedureParameter(1,Long.class,ParameterMode.IN);
                    call.registerStoredProcedureParameter(2,Integer.class,ParameterMode.IN);
                    call.setParameter(1,2L);
                    call.setParameter(2,5);
                    call.execute();
                }
                assertThat(readAmount(s,2)).isEqualTo(15);
                assertThat(s.find(Invoice.class,2L)).isSameAs(invoice);
                assertThat(invoice.amount).isEqualTo(10);
                assertThat(invoice.version).isZero();
                s.refresh(invoice);
                assertThat(invoice.amount).isEqualTo(15);
                assertThat(invoice.version).isEqualTo(1);
            } finally { tx.rollback(); }
        }
        assertPersisted(2,10,0);
    }

    private static int readAmount(Session s,long id) {
        return s.doReturningWork(c -> {
            try(var q=c.prepareStatement("SELECT vm116_orm_amount(?)")) {
                q.setLong(1,id);
                try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getInt(1); }
            }
        });
    }

    private static void assertPersisted(long id,int amount,long version) {
        try(var s=factory.openSession()) {
            var tx=s.beginTransaction();
            try {
                var row=s.find(Invoice.class,id);
                assertThat(row.amount).isEqualTo(amount);
                assertThat(row.version).isEqualTo(version);
                tx.commit();
            } finally { if(tx.isActive())tx.rollback(); }
        }
    }
}
