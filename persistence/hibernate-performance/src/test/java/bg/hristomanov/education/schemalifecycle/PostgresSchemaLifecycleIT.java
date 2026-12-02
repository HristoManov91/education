package bg.hristomanov.education.schemalifecycle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.SchemaValidationException;
import jakarta.persistence.PersistenceConfiguration;
import jakarta.persistence.PersistenceUnitTransactionType;
import jakarta.persistence.SharedCacheMode;
import jakarta.persistence.Table;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Real PG17 schema migration and ORM validation. All schemas are disposable. */
@Testcontainers
class PostgresSchemaLifecycleIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static final String LOCATION = "classpath:vm25/schema-lifecycle";
    private String schema;

    @BeforeEach void newSchema() {
        schema = "edu_ac_" + UUID.randomUUID().toString().replace("-", "");
    }

    private String url() {
        return POSTGRES.getJdbcUrl() + (POSTGRES.getJdbcUrl().contains("?") ? "&" : "?")
                + "currentSchema=" + schema;
    }

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(schema).defaultSchema(schema).locations(LOCATION)
                .baselineOnMigrate(false).cleanDisabled(true).target(target).load();
    }

    private SessionFactory factory(Class<?> entity, String schemaAction) {
        return new Configuration().addAnnotatedClass(entity)
                .setProperty("hibernate.connection.url",url())
                .setProperty("hibernate.connection.username",POSTGRES.getUsername())
                .setProperty("hibernate.connection.password",POSTGRES.getPassword())
                .setProperty("hibernate.default_schema",schema)
                .setProperty("hibernate.connection.pool_size","2")
                .setProperty("hibernate.cache.use_second_level_cache","false")
                .setProperty("hibernate.hbm2ddl.auto",schemaAction)
                .buildSessionFactory();
    }

    @Test void expandAllowsOldAndNewMappingsAndContractRequiresOldWritersToBeRetired() throws SQLException {
        assertThat(flyway("1").migrate().migrationsExecuted).isEqualTo(1);
        try(var old = factory(OldDocument.class,"validate")) {
            tx(old,s -> s.persist(new OldDocument(1,"original","old note")));
        }
        missingColumn(NewDocument.class,"status");

        assertThat(flyway("2").migrate().migrationsExecuted).isEqualTo(1);
        // Model the compatibility window, not a simultaneous rolling cluster.
        try(var old = factory(OldDocument.class,"validate");
            var current = factory(NewDocument.class,"validate")) {
            tx(old,s -> s.persist(new OldDocument(2,"old writer","still supported")));
            tx(current,s -> {
                assertThat(s.find(NewDocument.class,1L).status).isEqualTo("OPEN");
                assertThat(s.find(NewDocument.class,2L).status).isEqualTo("OPEN");
                s.persist(new NewDocument(3,"new writer","PUBLISHED"));
            });
            tx(old,s -> assertThat(s.find(OldDocument.class,3L).title).isEqualTo("new writer"));
        }
        assertThat(flyway("3").migrate().migrationsExecuted).isEqualTo(1);
        missingColumn(OldDocument.class,"legacy_note");
        try(var current = factory(NewDocument.class,"validate")) {
            tx(current,s -> assertThat(s.find(NewDocument.class,3L).status).isEqualTo("PUBLISHED"));
        }
        assertThat(scalar("select count(*) from edu_ac_document")).isEqualTo(3);
        assertThat(flyway("3").migrate().migrationsExecuted).isZero();
        assertThat(flyway("3").validateWithResult().validationSuccessful).isTrue();
    }

    @Test void validMigrationHistoryDoesNotDetectOutOfBandMissingColumn() throws SQLException {
        var f = flyway("3");
        assertThat(f.migrate().migrationsExecuted).isEqualTo(3);
        execute("alter table edu_ac_document drop column status");
        assertThat(f.validateWithResult().validationSuccessful).isTrue();
        missingColumn(NewDocument.class,"status");
        // Validation did not silently recreate the column.
        assertThat(scalar("select count(*) from information_schema.columns where table_schema=current_schema() "
                + "and table_name='edu_ac_document' and column_name='status'")).isZero();
    }

    @Test void wrongPhysicalTypeIsRejectedInsteadOfAlteredByValidation() throws SQLException {
        flyway("3").migrate();
        execute("alter table edu_ac_document alter column title type integer using length(title)");
        assertThatThrownBy(() -> { try(var ignored = factory(NewDocument.class,"validate")) {} })
                .isInstanceOf(SchemaManagementException.class)
                .hasMessageContaining("wrong column type").hasMessageContaining("title");
        assertThat(scalar("select count(*) from information_schema.columns where table_schema=current_schema() "
                + "and table_name='edu_ac_document' and column_name='title' and data_type='integer'")).isEqualTo(1);
    }

    @Test void mappingAndHistoryValidationAreNotProofOfBusinessConstraints() throws SQLException, SchemaValidationException {
        var f = flyway("3");
        f.migrate();
        var rejected = assertThrows(SQLException.class,
                () -> execute("insert into edu_ac_document(id,title,status) values (1,'invalid','UNKNOWN')"));
        assertThat(rejected.getSQLState()).isEqualTo("23514");
        execute("alter table edu_ac_document drop constraint edu_ac_status_ck");
        assertThat(f.validateWithResult().validationSuccessful).isTrue();
        // The CHECK is a business constraint outside this entity's declared mapping.
        try(var current = factory(NewDocument.class,"validate")) {
            jakarta.persistence.SchemaManager manager = current.getSchemaManager();
            manager.validate();
        }
        execute("insert into edu_ac_document(id,title,status) values (1,'invalid','UNKNOWN')");
        assertThat(scalar("select count(*) from edu_ac_document where status not in ('OPEN','PUBLISHED')")).isEqualTo(1);
    }

    @Test void nonemptyUnmanagedSchemaRequiresExplicitBaselineDecision() throws SQLException {
        try(var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
            var s = c.createStatement()) {
            s.execute("create schema " + schema); // generated identifier in disposable container
        }
        execute("create table unrelated_data(id integer primary key)");
        execute("insert into unrelated_data values (7)");
        assertThatThrownBy(() -> flyway("3").migrate()).isInstanceOf(FlywayException.class);
        assertThat(scalar("select count(*) from unrelated_data")).isEqualTo(1);
        assertThat(scalar("select count(*) from information_schema.tables where table_schema=current_schema() "
                + "and table_name='edu_ac_document'")).isZero();
    }

    @Test void springExplicitInitializationDependencyMigratesBeforeEntityManagerFactoryValidation() throws SQLException, SchemaValidationException {
        // Manual Spring configuration, not Boot Flyway auto-configuration.
        try(var context = new AnnotationConfigApplicationContext()) {
            var target = flyway("3");
            context.getBeanFactory().registerSingleton("migrationTarget",target);
            context.getBeanFactory().registerSingleton("dataSource",
                    new DriverManagerDataSource(url(),POSTGRES.getUsername(),POSTGRES.getPassword()));
            context.register(StartupConfig.class);
            context.refresh();
            var emf = context.getBean(jakarta.persistence.EntityManagerFactory.class);
            assertThat(emf.isOpen()).isTrue();
            emf.getSchemaManager().validate();
            assertThat(scalar("select count(*) from flyway_schema_history where success and version in ('1','2','3')"))
                    .isEqualTo(3);
            assertThat(target.validateWithResult().validationSuccessful).isTrue();
        }
    }

    @Test void concurrentUniqueIndexFailureCanLeaveAnInvalidPhysicalIndex() throws SQLException {
        var f = flyway("3");
        f.migrate();
        execute("insert into edu_ac_document(id,title) values (1,'duplicate'),(2,'duplicate')");
        // CREATE INDEX CONCURRENTLY is not legal inside a transaction block.
        try(var c = open(); var stmt = c.createStatement()) {
            c.setAutoCommit(false);
            var rejected = assertThrows(SQLException.class,
                    () -> stmt.execute("create index concurrently edu_ac_bad_tx on edu_ac_document(title)"));
            assertThat(rejected.getSQLState()).isEqualTo("25001");
            c.rollback();
        }

        // Direct JDBC/autocommit experiment, NOT Flyway nontransactional execution.
        var duplicate = assertThrows(SQLException.class,
                () -> execute("create unique index concurrently edu_ac_failed_uq on edu_ac_document(title)"));
        assertThat(duplicate.getSQLState()).isEqualTo("23505");
        assertThat(scalar("""
                select count(*) from pg_index i
                join pg_class idx on idx.oid=i.indexrelid
                join pg_namespace n on n.oid=idx.relnamespace
                where n.nspname=current_schema() and idx.relname='edu_ac_failed_uq' and not i.indisvalid
                """)).isEqualTo(1);
        assertThat(f.validateWithResult().validationSuccessful).isTrue();

        // Inspect first; cleanup only the exact disposable index from this test.
        execute("drop index edu_ac_failed_uq");
        execute("update edu_ac_document set title='distinct' where id=2");
        execute("create unique index concurrently edu_ac_failed_uq on edu_ac_document(title)");
        assertThat(scalar("""
                select count(*) from pg_index i
                join pg_class idx on idx.oid=i.indexrelid
                join pg_namespace n on n.oid=idx.relnamespace
                where n.nspname=current_schema() and idx.relname='edu_ac_failed_uq'
                  and i.indisvalid and i.indisready and i.indisunique
                """)).isEqualTo(1);
    }

    @Test void jpa32ProgrammaticBootstrapUsesExplicitManagedClassesAndValidatesMigratedSchema()
            throws SQLException {
        var migrations = flyway("3");
        migrations.migrate();
        // No persistence.xml and no custom PersistenceUnitInfo implementation.
        var configuration = new PersistenceConfiguration("aj1-" + schema)
                .provider("org.hibernate.jpa.HibernatePersistenceProvider")
                .transactionType(PersistenceUnitTransactionType.RESOURCE_LOCAL)
                .managedClass(NewDocument.class)
                .sharedCacheMode(SharedCacheMode.NONE)
                .property("jakarta.persistence.jdbc.url",url())
                .property("jakarta.persistence.jdbc.user",POSTGRES.getUsername())
                .property("jakarta.persistence.jdbc.password",POSTGRES.getPassword())
                .property("hibernate.default_schema",schema)
                .property("hibernate.connection.pool_size","2")
                .property("jakarta.persistence.schema-generation.database.action","validate");
        try (var emf=configuration.createEntityManagerFactory()) {
            // The existing Blaze integration contributes its own synthetic entity.
            // Permit only that known infrastructure type; unexpected application types still fail.
            assertThat(emf.getMetamodel().getEntities().stream()
                    .map(type -> type.getJavaType().getName())
                    .filter(name -> !name.equals("com.blazebit.persistence.impl.function.entity.ValuesEntity"))
                    .toList()).containsExactly(NewDocument.class.getName());
            var nativeFactory=emf.unwrap(org.hibernate.engine.spi.SessionFactoryImplementor.class);
            assertThat(nativeFactory.getJdbcServices().getDialect())
                    .isInstanceOf(org.hibernate.dialect.PostgreSQLDialect.class);
            emf.runInTransaction(em -> em.persist(new NewDocument(101L,"programmatic","OPEN")));
            assertThatThrownBy(() -> emf.runInTransaction(em -> {
                em.persist(new NewDocument(102L,"rolled back","OPEN"));
                em.flush();
                throw new IllegalStateException("rollback probe");
            })).isInstanceOf(IllegalStateException.class).hasMessage("rollback probe");
            String title=emf.callInTransaction(em -> em.find(NewDocument.class,101L).title);
            assertThat(title).isEqualTo("programmatic");
        }
        // Closing the factory must not drop or alter the migrated schema.
        assertThat(scalar("select count(*) from edu_ac_document where id=101")).isEqualTo(1);
        assertThat(scalar("select count(*) from edu_ac_document where id=102")).isZero();
        assertThat(migrations.validateWithResult().validationSuccessful).isTrue();
    }

    @Test void mappingMetadataDoesNotProvePhysicalColumnExists() throws SQLException {
        flyway("3").migrate();
        // Hibernate boot mapping metadata is independent of the live table definition.
        var registry=new StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url",url())
                .applySetting("hibernate.connection.username",POSTGRES.getUsername())
                .applySetting("hibernate.connection.password",POSTGRES.getPassword())
                .applySetting("hibernate.default_schema",schema)
                .applySetting("hibernate.connection.pool_size","2")
                .applySetting("hibernate.hbm2ddl.auto","none")
                .build();
        try {
            var metadata=new MetadataSources(registry).addAnnotatedClass(NewDocument.class).buildMetadata();
            var entity=metadata.getEntityBindings().stream()
                    .filter(binding -> NewDocument.class.getName().equals(binding.getClassName()))
                    .findFirst().orElseThrow();
            assertThat(entity.getTable().getName()).isEqualTo("edu_ac_document");
            assertThat(entity.getProperty("status").getColumns())
                    .extracting(org.hibernate.mapping.Column::getName).containsExactly("status");
            try (var c=open();
                 var columns=c.getMetaData().getColumns(null,schema,"edu_ac_document","status")) {
                assertThat(columns.next()).isTrue();
                assertThat(columns.getString("COLUMN_NAME")).isEqualTo("status");
                assertThat(columns.next()).isFalse();
            }

            // Intentional out-of-band drift, only in the disposable test schema.
            execute("alter table edu_ac_document drop column status");
            try (var c=open();
                 var columns=c.getMetaData().getColumns(null,schema,"edu_ac_document","status")) {
                assertThat(columns.next()).isFalse();
            }
            assertThat(entity.getProperty("status").getColumns())
                    .extracting(org.hibernate.mapping.Column::getName).containsExactly("status");
            missingColumn(NewDocument.class,"status");
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private void missingColumn(Class<?> model,String column) {
        assertThatThrownBy(() -> { try(var ignored = factory(model,"validate")) {} })
                .isInstanceOf(SchemaManagementException.class)
                .hasMessageContaining("missing column").hasMessageContaining(column);
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url(),POSTGRES.getUsername(),POSTGRES.getPassword());
    }

    private void execute(String sql) throws SQLException {
        try(var c=open(); var s=c.createStatement()) { s.execute(sql); }
    }

    private long scalar(String sql) throws SQLException {
        try(var c=open(); var s=c.createStatement(); var rs=s.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getLong(1);
        }
    }

    private static void tx(SessionFactory f,Consumer<org.hibernate.Session> work) {
        try(var s=f.openSession()) {
            var t=s.beginTransaction();
            try { work.accept(s); t.commit(); }
            finally { if(t.isActive()) t.rollback(); }
        }
    }

    @org.springframework.context.annotation.Configuration(proxyBeanMethods=false)
    static class StartupConfig {
        // Separate bean name from the target so initialization is an explicit dependency.
        @Bean Flyway appliedMigration(@org.springframework.beans.factory.annotation.Qualifier("migrationTarget") Flyway target) {
            target.migrate();
            return target;
        }

        @Bean @DependsOn("appliedMigration")
        LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
            var f=new LocalContainerEntityManagerFactoryBean();
            f.setDataSource(source);
            // Do not scan both model versions in one persistence unit.
            f.setManagedTypes(PersistenceManagedTypes.of(NewDocument.class.getName()));
            f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            f.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto","validate",
                    "hibernate.cache.use_second_level_cache","false"));
            return f;
        }
    }

    @Entity(name="OldAcDocument") @Table(name="edu_ac_document")
    public static class OldDocument {
        @Id Long id;
        @Column(nullable=false,length=80) String title;
        @Column(name="legacy_note",length=80) String legacyNote;
        protected OldDocument() {}
        OldDocument(long id,String title,String note) { this.id=id;this.title=title;this.legacyNote=note; }
    }

    @Entity(name="NewAcDocument") @Table(name="edu_ac_document")
    public static class NewDocument {
        @Id Long id;
        @Column(nullable=false,length=80) String title;
        @Column(nullable=false,length=16) String status;
        protected NewDocument() {}
        NewDocument(long id,String title,String status) { this.id=id;this.title=title;this.status=status; }
    }
}
