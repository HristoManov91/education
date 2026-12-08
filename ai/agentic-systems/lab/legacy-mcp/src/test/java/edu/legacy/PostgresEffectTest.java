package edu.legacy;

import org.junit.jupiter.api.*;
import java.sql.*;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class PostgresEffectTest {
    static Connection db()throws SQLException{
        return DriverManager.getConnection(System.getenv().getOrDefault("LEGACY_DB_URL","jdbc:postgresql://127.0.0.1:5432/education"),
            "education","education_fixture");
    }
    @BeforeEach void fixture()throws Exception{
        try(var c=db();var s=c.createStatement()){
            s.execute("CREATE TABLE IF NOT EXISTS legacy_pet_effect (actor varchar(40) NOT NULL, request_key varchar(80) NOT NULL, owner_id varchar(40) NOT NULL, pet_name varchar(80) NOT NULL, birth_date date NOT NULL, PRIMARY KEY(actor, request_key))");
            s.execute("TRUNCATE legacy_pet_effect");
        }
    }
    record Receipt(String owner,String name,LocalDate birth){}
    static Receipt create(String actor,String scope,String key,String owner,String name,String date)throws Exception{
        // Trusted identity and scope are supplied by test policy, not accepted from model args.
        if(!"clinic.write".equals(scope)||!"alice".equals(actor)||!"a".equals(owner))throw new SecurityException("denied");
        if(key==null||key.isBlank()||key.length()>80||name==null||name.isBlank()||name.length()>80||date==null)throw new IllegalArgumentException("required");
        LocalDate birth=LocalDate.parse(date);
        try(var c=db()){
            c.setAutoCommit(false);
            try{
                try(var p=c.prepareStatement("INSERT INTO legacy_pet_effect(actor,request_key,owner_id,pet_name,birth_date) VALUES(?,?,?,?,?) ON CONFLICT(actor,request_key) DO NOTHING")){
                    p.setString(1,actor);p.setString(2,key);p.setString(3,owner);p.setString(4,name);p.setObject(5,birth);p.executeUpdate();
                }
                Receipt existing;
                try(var p=c.prepareStatement("SELECT owner_id,pet_name,birth_date FROM legacy_pet_effect WHERE actor=? AND request_key=?")){
                    p.setString(1,actor);p.setString(2,key);try(var r=p.executeQuery()){
                        if(!r.next())throw new IllegalStateException("missing receipt");
                        existing=new Receipt(r.getString(1),r.getString(2),r.getObject(3,LocalDate.class));
                    }
                }
                if(!existing.equals(new Receipt(owner,name,birth)))throw new IllegalStateException("idempotency conflict");
                c.commit();return existing;
            }catch(Exception e){c.rollback();throw e;}
        }
    }
    static int effects()throws Exception{
        try(var c=db();var s=c.createStatement();var r=s.executeQuery("SELECT count(*) FROM legacy_pet_effect")){assertTrue(r.next());return r.getInt(1);}
    }
    @Test void unauthorizedAndMissingBirthNeverWriteAndExactReplayHasOneEffect()throws Exception{
        assertThrows(SecurityException.class,()->create("alice","clinic.read","k","a","Wolfy","2024-01-01"));
        assertThrows(SecurityException.class,()->create("alice","clinic.write","k","b","Wolfy","2024-01-01"));
        assertThrows(IllegalArgumentException.class,()->create("alice","clinic.write","k","a","Wolfy",null));
        assertEquals(0,effects());
        Receipt expected=new Receipt("a","Wolfy",LocalDate.of(2024,1,1));
        assertEquals(expected,create("alice","clinic.write","k","a","Wolfy","2024-01-01"));
        assertEquals(expected,create("alice","clinic.write","k","a","Wolfy","2024-01-01"));
        assertThrows(IllegalStateException.class,()->create("alice","clinic.write","k","a","Other","2024-01-01"));
        assertEquals(1,effects());
        try(var c=db();var s=c.createStatement();var r=s.executeQuery("SELECT actor,owner_id,pet_name,birth_date FROM legacy_pet_effect")){
            assertTrue(r.next());assertEquals("alice",r.getString(1));assertEquals("a",r.getString(2));assertEquals("Wolfy",r.getString(3));assertEquals(LocalDate.of(2024,1,1),r.getObject(4,LocalDate.class));assertFalse(r.next());
        }
    }
    @Test void committedEffectWithLostReceiptReconcilesOnSameKey()throws Exception{
        // Simulate the transport dropping the response after commit, not a real socket timeout.
        assertThrows(java.net.SocketTimeoutException.class,()->{
            create("alice","clinic.write","lost","a","Wolfy","2024-01-01");
            throw new java.net.SocketTimeoutException("fixture response discarded");
        });
        assertEquals(1,effects());
        assertEquals(new Receipt("a","Wolfy",LocalDate.of(2024,1,1)),create("alice","clinic.write","lost","a","Wolfy","2024-01-01"));
        assertEquals(1,effects());
    }
}
