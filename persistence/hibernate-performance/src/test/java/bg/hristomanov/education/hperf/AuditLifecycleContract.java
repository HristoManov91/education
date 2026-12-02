package bg.hristomanov.education.hperf;

import bg.hristomanov.education.auditlab.AuditScope;
import bg.hristomanov.education.auditlab.AuditExamples.*;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.Instant;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AuditLifecycleContract {
    private SessionFactory factory;
    static final AuditScope.Stamp ALICE=new AuditScope.Stamp("alice",Instant.parse("2026-01-01T10:00:00Z"));
    static final AuditScope.Stamp BOB=new AuditScope.Stamp("bob",Instant.parse("2026-01-01T11:00:00Z"));
    static final AuditScope.Stamp CAROL=new AuditScope.Stamp("carol",Instant.parse("2026-01-01T12:00:00Z"));
    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config=new Configuration().addAnnotatedClass(Note.class)
                .addAnnotatedClass(ActorRevision.class).addAnnotatedClass(GeneratedNote.class);
        config.setProperty("hibernate.connection.url",jdbcUrl());
        config.setProperty("hibernate.connection.username",username());
        config.setProperty("hibernate.connection.password",password());
        config.setProperty("hibernate.hbm2ddl.auto","create-drop");
        config.setProperty("hibernate.jdbc.time_zone","UTC");
        config.setProperty("hibernate.cache.use_second_level_cache","false");
        config.setProperty("org.hibernate.envers.audit_strategy",
                "org.hibernate.envers.strategy.internal.ValidityAuditStrategy");
        config.setProperty("org.hibernate.envers.store_data_at_delete","true");
        factory=config.buildSessionFactory();
    }

    @AfterAll void close() { if (factory!=null) factory.close(); }

    @Test void callbacksKeepCreationAndUpdateMetadataAndNoOpDoesNotCreateRevision() {
        create(1);
        tx(ALICE,s -> {
            var n=s.find(Note.class,1L);
            assertThat(n.getAudit().getCreatedBy()).isEqualTo("alice");
            assertThat(n.getAudit().getModifiedBy()).isEqualTo("alice");
            assertThat(n.getAudit().getCreatedAt()).isEqualTo(ALICE.time());
            return null;
        });
        tx(BOB,s -> { s.find(Note.class,1L).rename("edited"); return null; });
        tx(CAROL,s -> {
            var n=s.find(Note.class,1L);
            assertThat(n.getAudit().getCreatedBy()).isEqualTo("alice");
            assertThat(n.getAudit().getCreatedAt()).isEqualTo(ALICE.time());
            assertThat(n.getAudit().getModifiedBy()).isEqualTo("bob");
            assertThat(n.getAudit().getModifiedAt()).isEqualTo(BOB.time());
            assertThat(n.getVersion()).isEqualTo(1);
            s.flush(); // read/no-op, not an actual entity update
            assertThat(n.isPostUpdateObserved()).isFalse();
            return null;
        });
        assertThat(revisions(1)).hasSize(2);
        tx(ALICE,s -> {
            assertThat(s.find(Note.class,1L).getAudit().getModifiedBy()).isEqualTo("bob");
            return null;
        });
    }

    @Test void postUpdateAfterFlushIsNotCommitAndRevisionRollsBackWithBusinessData() {
        create(2);
        AuditScope.callAs(BOB,() -> {
            try (Session s=factory.openSession()) {
                var t=s.beginTransaction();
                try {
                    var n=s.find(Note.class,2L);
                    n.rename("must rollback");
                    s.flush();
                    assertThat(n.isPostUpdateObserved()).isTrue();
                    assertThat(n.getAudit().getModifiedBy()).isEqualTo("bob");
                    t.rollback();
                } finally { if (t.isActive()) t.rollback(); }
            }
            return null;
        });
        tx(ALICE,s -> {
            var n=s.find(Note.class,2L);
            assertThat(n.getTitle()).isEqualTo("initial");
            assertThat(n.getAudit().getModifiedBy()).isEqualTo("alice");
            assertThat(n.getVersion()).isZero();
            return null;
        });
        assertThat(revisions(2)).hasSize(1);
    }

    @Test void enversGroupsChangesByTransactionAndTracksDeleteAndValidityIntervals() {
        tx(ALICE,s -> {
            s.persist(new Note(31,"first"));
            s.persist(new Note(32,"second"));
            return null;
        });
        Number initial=revisions(31).getFirst();
        assertThat(revisions(32)).containsExactly(initial);
        tx(BOB,s -> { s.find(Note.class,31L).rename("updated"); return null; });
        tx(CAROL,s -> { s.remove(s.find(Note.class,31L)); return null; });
        List<Number> revs=revisions(31);
        assertThat(revs).hasSize(3);
        tx(ALICE,s -> {
            var reader=AuditReaderFactory.get(s);
            assertThat(reader.findRevision(ActorRevision.class,revs.get(0)).getActor()).isEqualTo("alice");
            assertThat(reader.findRevision(ActorRevision.class,revs.get(1)).getActor()).isEqualTo("bob");
            assertThat(reader.findRevision(ActorRevision.class,revs.get(2)).getActor()).isEqualTo("carol");
            assertThat(reader.find(Note.class,31L,revs.get(0)).getTitle()).isEqualTo("first");
            assertThat(reader.find(Note.class,31L,revs.get(1)).getTitle()).isEqualTo("updated");
            assertThat(s.find(Note.class,31L)).isNull();
            var history=reader.createQuery().forRevisionsOfEntity(Note.class,false,true)
                    .add(AuditEntity.id().eq(31L)).addOrder(AuditEntity.revisionNumber().asc()).getResultList();
            assertThat(history).hasSize(3);
            assertThat(((Object[])history.get(0))[2]).isEqualTo(RevisionType.ADD);
            assertThat(((Object[])history.get(1))[2]).isEqualTo(RevisionType.MOD);
            assertThat(((Object[])history.get(2))[2]).isEqualTo(RevisionType.DEL);
            assertThat(((Note)((Object[])history.get(2))[0]).getTitle()).isEqualTo("updated");
            s.doWork(c -> {
                try (var ps=c.prepareStatement("select revend from audit_lab_note_history where id=? and rev=?")) {
                    ps.setLong(1,31);ps.setInt(2,revs.getFirst().intValue());
                    try (var rs=ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getInt(1)).isEqualTo(revs.get(1).intValue());
                    }
                    ps.setInt(2,revs.get(1).intValue());
                    try (var rs=ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getInt(1)).isEqualTo(revs.get(2).intValue());
                    }
                }
            });
            return null;
        });
    }

    @Test void multipleFlushesProduceOneCommittedRevisionAndAsOfReadsCrossRevisionGaps() {
        create(71);
        Number initial=revisions(71).getFirst();
        create(72); // Друга entity създава глобална ревизия, но не променя Note 71.
        Number gap=revisions(72).getFirst();
        assertThat(gap.intValue()).isGreaterThan(initial.intValue());

        tx(BOB,s -> {
            var n=s.find(Note.class,71L);
            n.rename("intermediate");
            s.flush();
            assertThat(n.getVersion()).isEqualTo(1);
            n.rename("final");
            s.flush();
            assertThat(n.getVersion()).isEqualTo(2);
            return null;
        });

        var revs=revisions(71);
        assertThat(revs).hasSize(2);
        assertThat(revs.getFirst()).isEqualTo(initial);
        Number last=revs.getLast();
        assertThat(last.intValue()).isGreaterThan(gap.intValue());
        tx(CAROL,s -> {
            var reader=AuditReaderFactory.get(s);
            assertThat(reader.find(Note.class,71L,initial).getTitle()).isEqualTo("initial");
            assertThat(reader.find(Note.class,71L,gap).getTitle()).isEqualTo("initial");
            assertThat(reader.find(Note.class,71L,last).getTitle()).isEqualTo("final");
            assertThat(reader.findRevision(ActorRevision.class,last).getActor()).isEqualTo("bob");
            assertThat(s.find(Note.class,71L).getTitle()).isEqualTo("final");
            assertThat(s.find(Note.class,71L).getVersion()).isEqualTo(2);
            // Независима проверка на физическите интервали и липсата на междинен snapshot.
            s.doWork(c -> {
                try (var ps=c.prepareStatement(
                        "select rev, revend, title from audit_lab_note_history where id=? order by rev")) {
                    ps.setLong(1,71L);
                    try (var rs=ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getInt(1)).isEqualTo(initial.intValue());
                        assertThat(rs.getInt(2)).isEqualTo(last.intValue());
                        assertThat(rs.getString(3)).isEqualTo("initial");
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getInt(1)).isEqualTo(last.intValue());
                        assertThat(rs.getObject(2)).isNull();
                        assertThat(rs.getString(3)).isEqualTo("final");
                        assertThat(rs.next()).isFalse();
                    }
                }
            });
            return null;
        });
    }

    @Test void bulkAndNativeWritesBypassCallbacksAndEnversAndMayLeaveManagedStateStale() {
        create(4);
        tx(BOB,s -> {
            var managed=s.find(Note.class,4L);
            // Negative example, intentionally no audit fields or version increment.
            assertThat(s.createMutationQuery("update AuditLabNote set title='bulk' where id=4").executeUpdate())
                    .isEqualTo(1);
            assertThat(managed.getTitle()).isEqualTo("initial");
            assertThat(managed.isPostUpdateObserved()).isFalse();
            s.clear();
            assertThat(s.find(Note.class,4L).getTitle()).isEqualTo("bulk");
            return null;
        });
        tx(CAROL,s -> {
            s.doWork(c -> {
                try (var ps=c.prepareStatement("update audit_lab_note set title=? where id=?")) {
                    ps.setString(1,"native");ps.setLong(2,4L);
                    assertThat(ps.executeUpdate()).isEqualTo(1);
                }
            });
            return null;
        });
        tx(ALICE,s -> {
            var n=s.find(Note.class,4L);
            assertThat(n.getTitle()).isEqualTo("native");
            assertThat(n.getAudit().getModifiedBy()).isEqualTo("alice");
            assertThat(n.getVersion()).isZero();
            var reader=AuditReaderFactory.get(s);
            assertThat(reader.getRevisions(Note.class,4L)).hasSize(1);
            assertThat(reader.find(Note.class,4L,reader.getRevisions(Note.class,4L).getFirst()).getTitle())
                    .isEqualTo("initial");
            return null;
        });
    }

    @Test void modernBeforeExecutionGeneratorPopulatesActorForInsertAndActualUpdate() {
        tx(ALICE,s -> {
            var note=new GeneratedNote(5,"new");
            s.persist(note);
            s.flush();
            assertThat(note.getCreatedBy()).isEqualTo("alice");
            assertThat(note.getModifiedBy()).isEqualTo("alice");
            return null;
        });
        tx(BOB,s -> { s.find(GeneratedNote.class,5L).rename("edited"); return null; });
        tx(CAROL,s -> {
            var note=s.find(GeneratedNote.class,5L);
            assertThat(note.getCreatedBy()).isEqualTo("alice");
            assertThat(note.getModifiedBy()).isEqualTo("bob");
            s.flush();
            assertThat(note.getModifiedBy()).isEqualTo("bob");
            return null;
        });
        tx(ALICE,s -> {
            assertThat(s.find(GeneratedNote.class,5L).getModifiedBy()).isEqualTo("bob");
            return null;
        });
    }

    @Test void missingActorFailsClosedAndScopedActorRestoredOnException() {
        assertThatThrownBy(AuditScope::require).isInstanceOf(IllegalStateException.class);
        AuditScope.callAs(ALICE,() -> {
            assertThatThrownBy(() -> AuditScope.callAs(BOB,() -> {
                assertThat(AuditScope.require()).isEqualTo(BOB);
                throw new IllegalArgumentException("command failed");
            })).isInstanceOf(IllegalArgumentException.class);
            assertThat(AuditScope.require()).isEqualTo(ALICE);
            return null;
        });
        assertThatThrownBy(AuditScope::require).isInstanceOf(IllegalStateException.class);
        try (Session s=factory.openSession()) {
            var t=s.beginTransaction();
            try {
                assertThatThrownBy(() -> { s.persist(new Note(6,"forbidden")); s.flush(); })
                        .satisfies(e -> {
                            boolean found=false;
                            for(Throwable cause=e;cause!=null;cause=cause.getCause()) {
                                if(cause instanceof IllegalStateException &&
                                        "Missing trusted audit context".equals(cause.getMessage())) {
                                    found=true;break;
                                }
                            }
                            assertThat(found).isTrue();
                        });
            } finally { if(t.isActive())t.rollback(); }
        }
        tx(ALICE,s -> {
            assertThat(s.find(Note.class,6L)).isNull();
            assertThat(AuditReaderFactory.get(s).getRevisions(Note.class,6L)).isEmpty();
            return null;
        });
    }

    private void create(long id) { tx(ALICE,s -> { s.persist(new Note(id,"initial"));return null; }); }
    private List<Number> revisions(long id) {
        return tx(ALICE,s -> AuditReaderFactory.get(s).getRevisions(Note.class,id));
    }

    private <T> T tx(AuditScope.Stamp stamp,Function<Session,T> action) {
        return AuditScope.callAs(stamp,() -> {
            try (Session s=factory.openSession()) {
                var t=s.beginTransaction();
                try {
                    T result=action.apply(s);
                    t.commit();
                    return result;
                } catch(RuntimeException|Error failure) {
                    if(t.isActive())t.rollback();
                    throw failure;
                }
            }
        });
    }
}
