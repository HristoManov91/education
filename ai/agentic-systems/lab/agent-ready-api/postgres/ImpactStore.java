package edu.agentready.pg;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.time.Clock;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Independent JDBC teaching contract: all methods use a caller-owned READ COMMITTED
 * transaction. Every resource/dependency writer locks the same parent row FIRST.
 * A row lock alone does not stop out-of-band writers from bypassing this protocol.
 * No cloud/database destruction: only synthetic data in the owned lab schema.
 */
public final class ImpactStore {
    public enum Role { OWNER, REVIEWER }
    public record Actor(String tenant,String user,Role role) {
        public Actor {
            if(tenant==null||user==null||!tenant.matches("[a-z0-9-]{1,40}")||!user.matches("[a-z0-9-]{1,40}"))
                throw new IllegalArgumentException("trusted identity");
            Objects.requireNonNull(role);
        }
    }
    public enum State { PREPARED, APPROVED, EXECUTED }
    public enum Outcome { APPLIED, REPLAY }
    public enum Reason { DENIED, STALE, EXPIRED, NOT_APPROVED, NO_BACKUP, INVALID_PLAN, DESTROYED }
    public static final class Held extends RuntimeException {
        public final Reason reason;
        Held(Reason reason){super(reason.name());this.reason=reason;}
    }
    public record Plan(UUID id,String tenant,int resource,String proposer,long version,
                       List<Integer> dependencies,String backup,long expires,String digest,
                       State state,String approver) {
        public Plan { dependencies=List.copyOf(dependencies); }
    }
    public record Receipt(UUID planId,int removedCount,Outcome outcome){}
    private record Resource(String owner,long version,String backup,boolean destroyed){}
    private final Clock clock;
    public ImpactStore(Clock clock){this.clock=Objects.requireNonNull(clock);}
    private static void require(boolean ok,Reason reason){if(!ok)throw new Held(reason);}
    private static void tx(Connection c)throws SQLException{
        if(c.getAutoCommit()||c.getTransactionIsolation()!=Connection.TRANSACTION_READ_COMMITTED)
            throw new IllegalStateException("caller must own READ COMMITTED transaction");
    }
    private static PreparedStatement statement(Connection c,String sql,Object... args)throws SQLException{
        var p=c.prepareStatement(sql);
        try{
            p.setQueryTimeout(8);
            for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);
            return p;
        }catch(SQLException|RuntimeException e){p.close();throw e;}
    }
    private static int update(Connection c,String sql,Object... args)throws SQLException{
        try(var p=statement(c,sql,args)){return p.executeUpdate();}
    }
    private static void one(int rows)throws SQLException{
        if(rows!=1)throw new SQLException("unexpected write count "+rows);
    }
    private static Resource lock(Connection c,String tenant,int id)throws SQLException{
        try(var p=statement(c,"SELECT owner_id,version,backup_evidence,destroyed FROM resources WHERE tenant=? AND id=? FOR UPDATE",tenant,id);
            var r=p.executeQuery()){
            require(r.next(),Reason.DENIED);
            return new Resource(r.getString(1),r.getLong(2),r.getString(3),r.getBoolean(4));
        }
    }
    private static void owner(Actor a,Resource r){require(a.role()==Role.OWNER&&r.owner().equals(a.user()),Reason.DENIED);}
    private static void live(Resource r){require(!r.destroyed(),Reason.DESTROYED);}
    private static List<Integer> deps(Connection c,String tenant,int id)throws SQLException{
        try(var p=statement(c,"SELECT application_id FROM dependencies WHERE tenant=? AND resource_id=? ORDER BY application_id",tenant,id);
            var r=p.executeQuery()){
            var out=new ArrayList<Integer>();
            while(r.next()){if(out.size()>=8)throw new Held(Reason.INVALID_PLAN);out.add(r.getInt(1));}
            return List.copyOf(out);
        }
    }
    private static String roster(List<Integer> deps){
        return deps.isEmpty()?"-":deps.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
    private static List<Integer> parseRoster(String s){
        if(s.equals("-"))return List.of();
        if(!s.matches("[0-9]{1,3}(,[0-9]{1,3}){0,7}"))throw new Held(Reason.INVALID_PLAN);
        var out=Arrays.stream(s.split(",")).map(Integer::parseInt).toList();
        require(out.equals(out.stream().distinct().sorted().toList()),Reason.INVALID_PLAN);
        return out;
    }
    private static String digest(UUID id,String tenant,int resource,String proposer,long version,
                                 List<Integer> deps,String backup,long expires){
        // Fixed, validated fixture alphabet; production uses a versioned canonical serialization.
        String value=String.join("|","AA51-v1","DESTROY",id.toString(),tenant,Integer.toString(resource),proposer,
            Long.toString(version),roster(deps),Objects.toString(backup,"-"),Long.toString(expires));
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static Plan load(Connection c,String tenant,UUID id,boolean locked)throws SQLException{
        String sql="SELECT id,tenant,resource_id,proposer,resource_version,dependency_roster,backup_evidence,expires_at,digest,state,approver FROM impact_plans WHERE tenant=? AND id=?"+(locked?" FOR UPDATE":"");
        try(var p=statement(c,sql,tenant,id);var r=p.executeQuery()){
            require(r.next(),Reason.DENIED);
            return new Plan(r.getObject(1,UUID.class),r.getString(2),r.getInt(3),r.getString(4),
                r.getLong(5),parseRoster(r.getString(6)),r.getString(7),r.getLong(8),r.getString(9),
                State.valueOf(r.getString(10)),r.getString(11));
        }
    }
    private static void intact(Plan p,String submitted){
        require(p.digest().equals(submitted)&&p.digest().equals(digest(p.id(),p.tenant(),p.resource(),p.proposer(),
            p.version(),p.dependencies(),p.backup(),p.expires())),Reason.INVALID_PLAN);
    }
    private void current(Connection c,Plan p,Resource r)throws SQLException{
        live(r);
        require(clock.instant().getEpochSecond()<p.expires(),Reason.EXPIRED);
        require(r.version()==p.version()&&r.owner().equals(p.proposer())
            &&Objects.equals(r.backup(),p.backup())&&deps(c,p.tenant(),p.resource()).equals(p.dependencies()),Reason.STALE);
        require(p.backup()!=null&&p.backup().matches("backup-fixture-[0-9]+"),Reason.NO_BACKUP);
    }
    public Plan prepare(Connection c,Actor actor,int resource)throws SQLException{
        tx(c);
        var r=lock(c,actor.tenant(),resource);owner(actor,r);live(r);
        var ids=deps(c,actor.tenant(),resource);
        UUID id=UUID.randomUUID();long expires=Math.addExact(clock.instant().getEpochSecond(),300);
        String hash=digest(id,actor.tenant(),resource,actor.user(),r.version(),ids,r.backup(),expires);
        one(update(c,"INSERT INTO impact_plans(id,tenant,resource_id,proposer,resource_version,dependency_roster,backup_evidence,expires_at,digest,state) VALUES (?,?,?,?,?,?,?,?,?,'PREPARED')",
            id,actor.tenant(),resource,actor.user(),r.version(),roster(ids),r.backup(),expires,hash));
        return load(c,actor.tenant(),id,false);
    }
    /** An authenticated human-facing UI would render THIS exact immutable plan, not agent prose. */
    public Plan inspect(Connection c,Actor actor,UUID id)throws SQLException{
        tx(c);Plan p=load(c,actor.tenant(),id,false);
        require(actor.role()==Role.REVIEWER||actor.role()==Role.OWNER&&actor.user().equals(p.proposer()),Reason.DENIED);
        intact(p,p.digest());return p;
    }
    public Plan approve(Connection c,Actor reviewer,UUID id,String digest)throws SQLException{
        tx(c);Plan hint=load(c,reviewer.tenant(),id,false);
        require(reviewer.role()==Role.REVIEWER&&!reviewer.user().equals(hint.proposer()),Reason.DENIED);
        Resource r=lock(c,reviewer.tenant(),hint.resource());
        Plan p=load(c,reviewer.tenant(),id,true);
        require(p.state()==State.PREPARED,Reason.INVALID_PLAN);intact(p,digest);current(c,p,r);
        one(update(c,"UPDATE impact_plans SET state='APPROVED',approver=? WHERE id=? AND state='PREPARED'",reviewer.user(),id));
        return load(c,reviewer.tenant(),id,false);
    }
    public Receipt execute(Connection c,Actor actor,UUID id,String digest)throws SQLException{
        tx(c);Plan hint=load(c,actor.tenant(),id,false);
        // Resource before plan is the same lock order as approve and every dependency mutation.
        Resource r=lock(c,actor.tenant(),hint.resource());owner(actor,r);
        Plan p=load(c,actor.tenant(),id,true);
        require(actor.user().equals(p.proposer()),Reason.DENIED);intact(p,digest);
        if(p.state()==State.EXECUTED){
            try(var q=statement(c,"SELECT removed_count FROM receipts WHERE plan_id=? AND tenant=? AND resource_id=?",id,actor.tenant(),p.resource());
                var result=q.executeQuery()){
                require(result.next(),Reason.INVALID_PLAN);
                return new Receipt(id,result.getInt(1),Outcome.REPLAY);
            }
        }
        require(p.state()==State.APPROVED&&p.approver()!=null&&!p.approver().equals(actor.user()),Reason.NOT_APPROVED);
        current(c,p,r);
        int removed=update(c,"DELETE FROM dependencies WHERE tenant=? AND resource_id=?",actor.tenant(),p.resource());
        if(removed!=p.dependencies().size())throw new SQLException("impact changed");
        one(update(c,"UPDATE resources SET destroyed=true,payload=NULL,version=version+1 WHERE tenant=? AND id=? AND version=? AND NOT destroyed",
            actor.tenant(),p.resource(),p.version()));
        one(update(c,"INSERT INTO receipts VALUES (?,?,?,?)",id,actor.tenant(),p.resource(),removed));
        one(update(c,"UPDATE impact_plans SET state='EXECUTED' WHERE id=? AND state='APPROVED'",id));
        return new Receipt(id,removed,Outcome.APPLIED);
    }
    /** Detach only: data stays. Never substitute destruction for this operation. */
    public boolean unlink(Connection c,Actor actor,int resource,int application)throws SQLException{
        tx(c);Resource r=lock(c,actor.tenant(),resource);owner(actor,r);live(r);
        int count=update(c,"DELETE FROM dependencies WHERE tenant=? AND resource_id=? AND application_id=?",actor.tenant(),resource,application);
        if(count==0)return false;
        one(count);one(update(c,"UPDATE resources SET version=version+1 WHERE tenant=? AND id=?",actor.tenant(),resource));
        return true;
    }
    public void attach(Connection c,Actor actor,int resource,int application)throws SQLException{
        tx(c);require(application>=101&&application<=108,Reason.DENIED);
        Resource r=lock(c,actor.tenant(),resource);owner(actor,r);live(r);
        require(deps(c,actor.tenant(),resource).size()<8,Reason.INVALID_PLAN);
        one(update(c,"INSERT INTO dependencies VALUES (?,?,?)",actor.tenant(),resource,application));
        one(update(c,"UPDATE resources SET version=version+1 WHERE tenant=? AND id=?",actor.tenant(),resource));
    }
    /** Simulated trusted backup evidence update, not proof of actual restore capability. */
    public void invalidateBackup(Connection c,Actor actor,int resource)throws SQLException{
        tx(c);Resource r=lock(c,actor.tenant(),resource);owner(actor,r);live(r);
        one(update(c,"UPDATE resources SET backup_evidence=NULL,version=version+1 WHERE tenant=? AND id=?",actor.tenant(),resource));
    }
}
