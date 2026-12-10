package edu.factory;

import javax.sql.DataSource;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Durable project-row admission. All mutators use the same project-first lock order.
 * Network/agent/OPA calls must be outside these short JDBC transactions.
 * Trusted fixture observations only: no external sender, IAM or Git provider.
 */
public final class SpecQueue {
    public enum State { QUEUED, STARTING, RUNNING, AWAITING_REVIEW, RECONCILE, DONE }
    public record Project(String project,String base,String config,boolean paused,boolean halted){}
    public record Candidate(String project,String item,String spec,String config,String base,
                            String creator,String reviewer,Readiness.Risk risk,long epoch){}
    public record Lease(String project,String item,String spec,String config,String base,long epoch,Instant deadline){}
    public record Awaiting(Lease lease,String creator,String reviewer,Readiness.Risk risk,String runId,String head){}
    public record Snapshot(State state,long epoch,String runId,String head,String receipt){}
    public record Audit(String item,long epoch,String kind,String observation){}
    public sealed interface Reconciliation permits Accepted,NoEffect {
        Lease lease();
    }
    /** A trusted authoritative observation; not a model report or a guessed timeout outcome. */
    public record Accepted(Lease lease,String runId) implements Reconciliation {}
    /** Requires authoritative proof that the old attempt did not and can no longer execute.
     * A 404, expired lease or missing record alone is NOT such a proof.
     */
    public record NoEffect(Lease lease,String observationId) implements Reconciliation {}
    record Row(String project,String item,String spec,String config,String creator,String reviewer,
               Readiness.Risk risk,State state,long epoch,Instant deadline,String attemptBase,
               String runId,String head,String receipt){
        Candidate candidate(Project p){return new Candidate(project,item,spec,config,p.base(),creator,reviewer,risk,epoch);}
        Lease lease(){return new Lease(project,item,spec,config,attemptBase,epoch,deadline);}
        Awaiting awaiting(){return new Awaiting(lease(),creator,reviewer,risk,runId,head);}
        Snapshot snapshot(){return new Snapshot(state,epoch,runId,head,receipt);}
    }
    @FunctionalInterface interface Work<T>{T run(Connection c)throws SQLException;}
    private final DataSource db;
    public SpecQueue(DataSource db){this.db=Objects.requireNonNull(db);}

    private <T> T tx(Work<T> work)throws SQLException {
        try(Connection c=db.getConnection()){
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            try {
                try(Statement st=c.createStatement()){
                    st.execute("SET LOCAL lock_timeout = '2s'");
                    st.execute("SET LOCAL statement_timeout = '5s'");
                }
                T result=work.run(c);
                c.commit();return result;
            }catch(SQLException|RuntimeException e){
                try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}
                throw e;
            }
        }
    }
    private static PreparedStatement stmt(Connection c,String sql,Object... args)throws SQLException{
        PreparedStatement p=c.prepareStatement(sql);
        try{
            for(int i=0;i<args.length;i++){
                Object value=args[i];
                p.setObject(i+1,value instanceof Instant instant?OffsetDateTime.ofInstant(instant,ZoneOffset.UTC):value);
            }
            return p;
        }catch(SQLException|RuntimeException e){try{p.close();}catch(SQLException close){e.addSuppressed(close);}throw e;}
    }
    private static int execute(Connection c,String sql,Object... args)throws SQLException{
        try(var p=stmt(c,sql,args)){return p.executeUpdate();}
    }
    private static void event(Connection c,String project,String item,long epoch,String kind,String observation)throws SQLException{
        one(execute(c,"INSERT INTO sf_event(project_id,item_id,epoch,kind,observation_id) VALUES(?,?,?,?,?)",
            project,item,epoch,kind,observation));
    }
    private static void one(int rows)throws SQLException{
        if(rows!=1)throw new SQLException("unexpected queue update count");
    }
    private static Project project(Connection c,String project,String lock)throws SQLException{
        try(var p=stmt(c,"SELECT project_id,base_sha,config_digest,paused,halted FROM sf_project WHERE project_id=? "+lock,project);
            var r=p.executeQuery()){
            return r.next()?new Project(r.getString(1),r.getString(2),r.getString(3),r.getBoolean(4),r.getBoolean(5)):null;
        }
    }
    private static Project lock(Connection c,String project)throws SQLException{
        return project(c,project,"FOR UPDATE");
    }
    private static Row row(ResultSet r)throws SQLException{
        var time=r.getObject("lease_until",OffsetDateTime.class);
        return new Row(r.getString("project_id"),r.getString("item_id"),r.getString("spec_digest"),
            r.getString("config_digest"),r.getString("creator"),r.getString("reviewer"),
            Readiness.Risk.valueOf(r.getString("risk")),State.valueOf(r.getString("state")),r.getLong("epoch"),
            time==null?null:time.toInstant(),r.getString("attempt_base"),r.getString("run_id"),
            r.getString("candidate_head"),r.getString("integration_receipt"));
    }
    private static Row item(Connection c,String project,String item)throws SQLException{
        try(var p=stmt(c,"SELECT * FROM sf_item WHERE project_id=? AND item_id=?",project,item);var r=p.executeQuery()){
            return r.next()?row(r):null;
        }
    }
    private static Row held(Connection c,String project)throws SQLException{
        try(var p=stmt(c,"SELECT * FROM sf_item WHERE project_id=? AND state IN ('STARTING','RUNNING','AWAITING_REVIEW','RECONCILE')",project);
            var r=p.executeQuery()){return r.next()?row(r):null;}
    }
    private static Candidate next(Connection c,Project project)throws SQLException{
        if(project==null||project.paused()||project.halted()||held(c,project.project())!=null)return null;
        // Project row protects every same-project mutation. This LIMIT query
        // does not independently lock the item. Oracle uses FETCH FIRST instead.
        try(var p=stmt(c,"""
            SELECT i.* FROM sf_item i
            WHERE i.project_id=? AND i.state='QUEUED'
              AND NOT EXISTS (
                SELECT 1 FROM sf_dependency d JOIN sf_item parent
                  ON parent.project_id=d.project_id AND parent.item_id=d.requires_id
                WHERE d.project_id=i.project_id AND d.item_id=i.item_id AND parent.state<>'DONE'
              )
            ORDER BY i.position,i.item_id LIMIT 1
            """,project.project());var r=p.executeQuery()){
            return r.next()?row(r).candidate(project):null;
        }
    }

    /** Trusted fixture setup; no external project creation endpoint. */
    void createProject(String project,String base,String config)throws SQLException{
        Readiness.need(Readiness.id(project)&&Readiness.sha1(base)&&Readiness.digest(config),"PROJECT");
        tx(c->{one(execute(c,"INSERT INTO sf_project(project_id,base_sha,config_digest) VALUES(?,?,?)",project,base,config));return null;});
    }
    void enqueue(List<Readiness.Approved> plan)throws SQLException{
        Readiness.need(plan!=null&&!plan.isEmpty()&&plan.size()<=6,"PLAN_SIZE");
        String project=plan.getFirst().project();
        tx(c->{
            var gate=lock(c,project);
            Readiness.need(gate!=null&&!gate.paused()&&!gate.halted(),"PROJECT_HOLD");
            try(var p=stmt(c,"SELECT count(*) FROM sf_item WHERE project_id=?",project);var r=p.executeQuery()){
                r.next();Readiness.need(r.getLong(1)==0,"PLAN_ALREADY_QUEUED");
            }
            // One finite approved plan per fixture project; no automatic plan replacement.
            for(int i=0;i<plan.size();i++){
                var a=plan.get(i);
                Readiness.need(project.equals(a.project())&&gate.base().equals(a.baseRevision())
                    &&gate.config().equals(a.configDigest()),"PLAN_DRIFT");
                one(execute(c,"""
                    INSERT INTO sf_item(project_id,item_id,position,spec_digest,config_digest,reviewed_spec_base,
                    creator,reviewer,risk) VALUES(?,?,?,?,?,?,?,?,?)
                    """,project,a.item(),i,a.specDigest(),a.configDigest(),a.baseRevision(),a.creator(),a.reviewer(),a.risk().name()));
                event(c,project,a.item(),0,"QUEUED",null);
            }
            for(var a:plan)for(String dep:a.dependencies())
                one(execute(c,"INSERT INTO sf_dependency VALUES(?,?,?)",project,a.item(),dep));
            return null;
        });
    }
    public Optional<Project> project(String id)throws SQLException{
        return tx(c->Optional.ofNullable(project(c,id,"")));
    }
    public Optional<Candidate> peek(String project)throws SQLException{
        return tx(c->Optional.ofNullable(next(c,project(c,project,""))));
    }
    public Snapshot snapshot(String project,String item)throws SQLException{
        return tx(c->{var r=item(c,project,item);if(r==null)throw new Readiness.Held("ITEM");return r.snapshot();});
    }
    public List<Audit> audit(String project)throws SQLException{
        return tx(c->{
            List<Audit> entries=new ArrayList<>();
            try(var p=stmt(c,"SELECT item_id,epoch,kind,observation_id FROM sf_event WHERE project_id=? ORDER BY sequence_id",project);
                var r=p.executeQuery()){
                while(r.next())entries.add(new Audit(r.getString(1),r.getLong(2),r.getString(3),r.getString(4)));
            }
            return List.copyOf(entries);
        });
    }
    /** Compare candidate observed before OPA with the fresh ready row under lock.
     * No policy decision may be transferred to a different candidate or epoch.
     */
    Optional<Lease> claim(Candidate expected,String actualSpec,String actualConfig,Instant now,Duration ttl)throws SQLException{
        Readiness.need(ttl!=null&&!ttl.isNegative()&&!ttl.isZero()&&ttl.compareTo(Duration.ofMinutes(5))<=0,"LEASE_TTL");
        Objects.requireNonNull(now);
        // Keep exact JDBC timestamp comparisons stable at PostgreSQL microsecond precision.
        Readiness.need(now.getNano()%1000==0&&ttl.getNano()%1000==0,"CLOCK_PRECISION");
        return tx(c->{
            var gate=project(c,expected.project(),"FOR UPDATE SKIP LOCKED");
            if(gate==null)return Optional.empty();
            var current=next(c,gate);
            if(!expected.equals(current)||!expected.spec().equals(actualSpec)||!expected.config().equals(actualConfig)
                ||!gate.config().equals(actualConfig))return Optional.empty();
            if(expected.epoch()>=3)return Optional.empty(); // bounded fixture attempts
            long epoch=expected.epoch()+1;
            Instant deadline=now.plus(ttl);
            one(execute(c,"""
                UPDATE sf_item SET state='STARTING',epoch=?,lease_until=?,attempt_base=?
                WHERE project_id=? AND item_id=? AND state='QUEUED' AND epoch=?
                """,epoch,deadline,gate.base(),expected.project(),expected.item(),expected.epoch()));
            event(c,expected.project(),expected.item(),epoch,"CLAIMED",null);
            return Optional.of(new Lease(expected.project(),expected.item(),expected.spec(),actualConfig,gate.base(),epoch,deadline));
        });
    }

    void pause(String project,boolean paused)throws SQLException{
        tx(c->{Readiness.need(lock(c,project)!=null,"PROJECT");one(execute(c,"UPDATE sf_project SET paused=? WHERE project_id=?",paused,project));return null;});
    }
    // A changed trusted deployment fingerprint invalidates queued execution until re-reviewed.
    // The sample has no automatic config migration or release of in-flight work.
    void configChanged(String project,String newConfig)throws SQLException{
        Readiness.need(Readiness.digest(newConfig),"CONFIG");
        tx(c->{Readiness.need(lock(c,project)!=null,"PROJECT");one(execute(c,"UPDATE sf_project SET config_digest=? WHERE project_id=?",newConfig,project));return null;});
    }
    private static boolean matches(Row r,Lease lease,State state){
        return r!=null&&r.state()==state&&r.lease().equals(lease);
    }
    private static void enterReconcile(Connection c,Row r)throws SQLException{
        one(execute(c,"UPDATE sf_item SET state='RECONCILE' WHERE project_id=? AND item_id=? AND state='STARTING'",
            r.project(),r.item()));
        one(execute(c,"UPDATE sf_project SET halted=true WHERE project_id=?",r.project()));
        event(c,r.project(),r.item(),r.epoch(),"START_UNKNOWN",null);
    }
    boolean startUnknown(Lease lease)throws SQLException{
        return tx(c->{if(lock(c,lease.project())==null)return false;
            var r=item(c,lease.project(),lease.item());if(!matches(r,lease,State.STARTING))return false;
            enterReconcile(c,r);return true;});
    }
    boolean expireStart(String project,Instant now)throws SQLException{
        return tx(c->{if(lock(c,project)==null)return false;var r=held(c,project);
            if(r==null||r.state()!=State.STARTING||now.isBefore(r.deadline()))return false;
            enterReconcile(c,r);return true;});
    }
    boolean started(Lease lease,String runId,Instant now)throws SQLException{
        Readiness.need(Readiness.id(runId),"RUN_ID");
        return tx(c->{if(lock(c,lease.project())==null)return false;
            var r=item(c,lease.project(),lease.item());if(!matches(r,lease,State.STARTING))return false;
            if(!now.isBefore(r.deadline())){enterReconcile(c,r);return false;}
            one(execute(c,"UPDATE sf_item SET state='RUNNING',run_id=? WHERE project_id=? AND item_id=?",runId,r.project(),r.item()));
            event(c,r.project(),r.item(),r.epoch(),"STARTED",runId);
            return true;});
    }

    /** Only trusted reconciliation input from outside the execution actor.
     * NoEffect asserts a terminal no-effect observation, not an ordinary missing lookup.
     * The fixture assumes receipt authenticity; real receiver idempotency is external.
     */
    boolean reconcile(PolicyClient.Actor reviewer,Reconciliation evidence)throws SQLException{
        Lease lease=evidence.lease();
        if(!"approver".equals(reviewer.role())||!reviewer.permitted(lease.project()))return false;
        return tx(c->{var gate=lock(c,lease.project());if(gate==null||!gate.halted())return false;
            var r=item(c,lease.project(),lease.item());if(!matches(r,lease,State.RECONCILE)
                ||r.creator().equals(reviewer.id()))return false;
            switch(evidence){
                case Accepted a -> {
                    if(!Readiness.id(a.runId()))return false;
                    one(execute(c,"UPDATE sf_item SET state='RUNNING',run_id=? WHERE project_id=? AND item_id=?",a.runId(),r.project(),r.item()));
                    event(c,r.project(),r.item(),r.epoch(),"RECONCILED_ACCEPTED",a.runId());
                }
                case NoEffect n -> {
                    if(!Readiness.id(n.observationId())||r.epoch()>=3)return false;
                    one(execute(c,"UPDATE sf_item SET state='QUEUED',lease_until=NULL,attempt_base=NULL WHERE project_id=? AND item_id=?",r.project(),r.item()));
                    event(c,r.project(),r.item(),r.epoch(),"RECONCILED_NO_EFFECT",n.observationId());
                }
            }
            one(execute(c,"UPDATE sf_project SET halted=false WHERE project_id=?",r.project()));
            return true;});
    }
    boolean completed(Lease lease,String runId,String head)throws SQLException{
        Readiness.need(Readiness.id(runId)&&Readiness.sha1(head),"CANDIDATE");
        return tx(c->{if(lock(c,lease.project())==null)return false;
            var r=item(c,lease.project(),lease.item());if(!matches(r,lease,State.RUNNING)||!runId.equals(r.runId()))return false;
            one(execute(c,"UPDATE sf_item SET state='AWAITING_REVIEW',candidate_head=? WHERE project_id=? AND item_id=?",head,r.project(),r.item()));
            event(c,r.project(),r.item(),r.epoch(),"CANDIDATE_READY",null);
            return true;});
    }
    Optional<Awaiting> awaiting(String project,String item)throws SQLException{
        return tx(c->{var r=item(c,project,item);return r!=null&&r.state()==State.AWAITING_REVIEW?Optional.of(r.awaiting()):Optional.empty();});
    }
    boolean running(Lease lease,String runId)throws SQLException{
        return tx(c->{var r=item(c,lease.project(),lease.item());
            var p=project(c,lease.project(),"");
            return matches(r,lease,State.RUNNING)&&Objects.equals(runId,r.runId())&&p!=null
                &&lease.config().equals(p.config())&&lease.base().equals(p.base());});
    }
    Optional<Readiness.Risk> riskFor(Lease lease,String runId)throws SQLException{
        return tx(c->{var r=item(c,lease.project(),lease.item());
            return matches(r,lease,State.RUNNING)&&Objects.equals(runId,r.runId())?Optional.of(r.risk()):Optional.empty();});
    }
    boolean current(Lease lease)throws SQLException{
        return tx(c->{var p=project(c,lease.project(),"");
            return p!=null&&!p.halted()&&lease.config().equals(p.config())&&lease.base().equals(p.base());});
    }
    boolean integrated(Awaiting reviewed,Integration.Receipt receipt)throws SQLException{
        Lease lease=reviewed.lease();
        return tx(c->{var gate=lock(c,lease.project());if(gate==null||gate.halted())return false;
            var r=item(c,lease.project(),lease.item());
            if(!matches(r,lease,State.AWAITING_REVIEW)||!reviewed.equals(r.awaiting())||
                !gate.base().equals(lease.base())||!gate.config().equals(lease.config())||
                !Integration.matches(reviewed,receipt))return false;
            one(execute(c,"UPDATE sf_item SET state='DONE',integration_receipt=? WHERE project_id=? AND item_id=?",receipt.observationId(),r.project(),r.item()));
            one(execute(c,"UPDATE sf_project SET base_sha=? WHERE project_id=?",receipt.newBase(),r.project()));
            event(c,r.project(),r.item(),r.epoch(),"INTEGRATED",receipt.observationId());
            return true;});
    }
}
