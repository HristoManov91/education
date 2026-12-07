package bg.hristomanov.education.rhe;

import java.sql.*;
import java.util.HexFormat;
import java.security.*;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import static bg.hristomanov.education.rhe.EventContract.*;

public final class BankEventProcessor {
    public enum Outcome { APPLIED,REPLAY }
    private final DataSource dataSource;
    public BankEventProcessor(DataSource dataSource){this.dataSource=dataSource;}
    static String fingerprint(Event event){
        String canonical=String.join("|",event.tenant(),event.eventId(),Integer.toString(event.version()),event.type().name(),event.account(),Long.toString(event.cents()));
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public Outcome handle(Actor actor,String raw)throws SQLException{
        Event event=decode(actor,raw);String hash=fingerprint(event);
        try(Connection c=dataSource.getConnection()){
            c.setAutoCommit(false);c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            try{
                int claimed;
                try(var p=c.prepareStatement("INSERT INTO rhe_inbox(tenant,event_id,payload_hash) VALUES (?,?,?) ON CONFLICT(tenant,event_id) DO NOTHING")){
                    p.setString(1,event.tenant());p.setString(2,event.eventId());p.setString(3,hash);claimed=p.executeUpdate();
                }
                if(claimed==0){
                    try(var p=c.prepareStatement("SELECT payload_hash FROM rhe_inbox WHERE tenant=? AND event_id=?")){
                        p.setString(1,event.tenant());p.setString(2,event.eventId());
                        try(var rs=p.executeQuery()){
                            if(!rs.next()||!hash.equals(rs.getString(1)))throw new IllegalStateException("Conflicting event identity");
                        }
                    }
                    c.commit();return Outcome.REPLAY;
                }
                if(event.type()==Type.ACCOUNT_OPENED){
                    try(var p=c.prepareStatement("INSERT INTO rhe_account(tenant,account_id,invested_cents) VALUES (?,?,0)")){
                        p.setString(1,event.tenant());p.setString(2,event.account());p.executeUpdate();
                    }
                }else{
                    try(var p=c.prepareStatement("UPDATE rhe_account SET invested_cents=invested_cents+? WHERE tenant=? AND account_id=?")){
                        p.setLong(1,event.cents());p.setString(2,event.tenant());p.setString(3,event.account());
                        if(p.executeUpdate()!=1)throw new IllegalStateException("Account missing");
                    }
                }
                c.commit();return Outcome.APPLIED;
            }catch(RuntimeException|SQLException e){
                try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}
                throw e;
            }
        }
    }
}
