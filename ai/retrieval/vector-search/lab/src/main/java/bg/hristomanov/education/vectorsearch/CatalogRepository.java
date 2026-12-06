package bg.hristomanov.education.vectorsearch;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;
import static bg.hristomanov.education.vectorsearch.Vectors.*;

public final class CatalogRepository {
    public record Criteria(String tenant,String model,int maxPriceCents,double longitude,double latitude,double radiusMeters,int k,float[] embedding){
        public Criteria {
            if(tenant==null||tenant.isBlank()||model==null||model.isBlank()||maxPriceCents<0
                ||!Double.isFinite(longitude)||Math.abs(longitude)>180||!Double.isFinite(latitude)||Math.abs(latitude)>90
                ||!Double.isFinite(radiusMeters)||radiusMeters<0||radiusMeters>200000||k<1||k>50)
                throw new IllegalArgumentException("Invalid confirmed criteria");
            embedding=checked(embedding);
        }
        @Override public float[] embedding(){return embedding.clone();}
    }
    public record Hit(long id,String name,int priceCents,double distance,double meters){}
    public record Ticket(String tenant,long id,long revision,String hash,String model,String name,String description){}
    private final DataSource ds;
    public CatalogRepository(DataSource ds){this.ds=Objects.requireNonNull(ds);}
    private static IllegalStateException failed(SQLException e){return new IllegalStateException("Catalog operation failed",e);}
    // Materialized eligible set establishes exact search even if ANN indexes are added later.
    public static final String EXACT="""
        WITH eligible AS MATERIALIZED (
            SELECT id,name,price_cents,embedding,
                ST_Distance(location,ST_SetSRID(ST_MakePoint(?,?),4326)::geography) AS meters
            FROM vs_hotel
            WHERE tenant_id=? AND desired_model=? AND status='READY' AND active
                AND price_cents<=? AND location IS NOT NULL
                AND ST_DWithin(location,ST_SetSRID(ST_MakePoint(?,?),4326)::geography,?)
        )
        SELECT id,name,price_cents,embedding <=> CAST(? AS vector) AS distance,meters
        FROM eligible ORDER BY distance,id LIMIT ?
        """;
    public List<Hit> search(Criteria q){
        try(var c=ds.getConnection();var p=c.prepareStatement(EXACT)){
            p.setDouble(1,q.longitude());p.setDouble(2,q.latitude());p.setString(3,q.tenant());p.setString(4,q.model());
            p.setInt(5,q.maxPriceCents());p.setDouble(6,q.longitude());p.setDouble(7,q.latitude());p.setDouble(8,q.radiusMeters());
            p.setString(9,literal(q.embedding()));p.setInt(10,q.k());
            p.setQueryTimeout(5);
            try(var r=p.executeQuery()){
                var result=new ArrayList<Hit>();
                while(r.next())result.add(new Hit(r.getLong(1),r.getString(2),r.getInt(3),r.getDouble(4),r.getDouble(5)));
                return List.copyOf(result);
            }
        }catch(SQLException e){throw failed(e);}
    }
    public void addPending(String tenant,long id,String name,String description,int price,boolean active,Double lon,Double lat,String model){
        try(var c=ds.getConnection();var p=c.prepareStatement("""
                INSERT INTO vs_hotel(id,tenant_id,name,description,price_cents,active,location,content_hash,revision,desired_model,status)
                VALUES (?,?,?,?,?,?,ST_SetSRID(ST_MakePoint(?,?),4326)::geography,?,1,?,'PENDING')
                """)){
            p.setLong(1,id);p.setString(2,tenant);p.setString(3,name);p.setString(4,description);p.setInt(5,price);p.setBoolean(6,active);
            p.setObject(7,lon,Types.DOUBLE);p.setObject(8,lat,Types.DOUBLE);p.setString(9,hash(name,description));p.setString(10,model);p.executeUpdate();
        }catch(SQLException e){throw failed(e);}
    }
    public Ticket ticket(String tenant,long id){
        try(var c=ds.getConnection();var p=c.prepareStatement("SELECT revision,content_hash,desired_model,name,description FROM vs_hotel WHERE tenant_id=? AND id=? AND status='PENDING'")){
            p.setString(1,tenant);p.setLong(2,id);
            try(var r=p.executeQuery()){
                if(!r.next())throw new IllegalStateException("No pending item");
                return new Ticket(tenant,id,r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5));
            }
        }catch(SQLException e){throw failed(e);}
    }
    public int changeSemantic(String tenant,long id,String name,String description,String model){
        try(var c=ds.getConnection();var p=c.prepareStatement("""
                UPDATE vs_hotel SET name=?,description=?,content_hash=?,desired_model=?,revision=revision+1,
                    status='PENDING',embedding=NULL,embedded_model=NULL,embedded_hash=NULL,embedded_revision=NULL,embedded_at=NULL
                WHERE tenant_id=? AND id=? AND (content_hash<>? OR desired_model<>?)
                """)){
            String h=hash(name,description);
            p.setString(1,name);p.setString(2,description);p.setString(3,h);p.setString(4,model);p.setString(5,tenant);p.setLong(6,id);
            p.setString(7,h);p.setString(8,model);return p.executeUpdate();
        }catch(SQLException e){throw failed(e);}
    }
    public int changePrice(String tenant,long id,int price){
        try(var c=ds.getConnection();var p=c.prepareStatement("UPDATE vs_hotel SET price_cents=? WHERE tenant_id=? AND id=?")){
            p.setInt(1,price);p.setString(2,tenant);p.setLong(3,id);return p.executeUpdate();
        }catch(SQLException e){throw failed(e);}
    }
    /** Worker computation is outside this short, atomic DB write. Ticket is trusted server state. */
    public boolean publish(Ticket t,float[] result){
        try(var c=ds.getConnection();var p=c.prepareStatement("""
                UPDATE vs_hotel SET embedding=CAST(? AS vector),embedded_model=desired_model,
                  embedded_hash=content_hash,embedded_revision=revision,embedded_at=clock_timestamp(),status='READY'
                WHERE tenant_id=? AND id=? AND revision=? AND content_hash=? AND desired_model=? AND status='PENDING'
                """)){
            p.setString(1,literal(result));p.setString(2,t.tenant());p.setLong(3,t.id());p.setLong(4,t.revision());
            p.setString(5,t.hash());p.setString(6,t.model());return p.executeUpdate()==1;
        }catch(SQLException e){throw failed(e);}
    }
}
