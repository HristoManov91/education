package bg.hristomanov.education.nlq;

import java.time.LocalDate;
import jakarta.persistence.*;
@Entity @Table(name="nlq_customer")
public class Customer {
    @Id Long id;
    @Column(name="tenant_id",nullable=false) String tenant;
    @Column(name="owner_id",nullable=false) String owner;
    String city;
    @Column(nullable=false) String company;
    @Column(name="revenue_cents",nullable=false) Long revenueCents;
    @Column(name="last_order") LocalDate lastOrder;
    protected Customer(){}
}
