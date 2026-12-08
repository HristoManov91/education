package edu.migration.shared;
import javax.persistence.EntityManager;
public final class ClaimAccess {
    private ClaimAccess(){}
    public static Claim create(EntityManager em,long cents,boolean partner){
        Claim claim=new Claim(cents,partner);em.persist(claim);em.flush();return claim;
    }
    public static Claim find(EntityManager em,long id){return em.find(Claim.class,id);}
}
