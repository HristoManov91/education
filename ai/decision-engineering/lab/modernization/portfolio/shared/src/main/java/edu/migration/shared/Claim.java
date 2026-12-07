package edu.migration.shared;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
@Entity
@Table(name="mig_claim")
public class Claim {
    @Id @GeneratedValue(strategy=GenerationType.SEQUENCE,generator="claim_seq")
    @SequenceGenerator(name="claim_seq",sequenceName="mig_claim_seq",allocationSize=1)
    private Long id;
    @Column(name="amount_cents",nullable=false) private long amountCents;
    @Column(nullable=false) private boolean partner;
    @Column(nullable=false,length=16) private String decision;
    protected Claim() {}
    public Claim(long amountCents,boolean partner) {
        if(amountCents<0) throw new IllegalArgumentException("negative amount");
        this.amountCents=amountCents;this.partner=partner;
        // Observed synthetic behavior; parity does not approve the partner bypass.
        this.decision=amountCents>10000&&!partner?"REVIEW":"AUTO";
    }
    public Long getId(){return id;}
    public long getAmountCents(){return amountCents;}
    public boolean isPartner(){return partner;}
    public String getDecision(){return decision;}
}
