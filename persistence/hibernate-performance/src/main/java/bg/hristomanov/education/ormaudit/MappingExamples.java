package bg.hristomanov.education.ormaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.Subselect;
import org.hibernate.annotations.Synchronize;
import org.hibernate.type.NumericBooleanConverter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Small independent teaching mappings. Explicitly registered by the mapping audit
 * SessionFactory; deliberately outside the existing Spring Boot entity scan.
 * No generated schema in production: use reviewed migrations instead.
 */
public final class MappingExamples {
    private MappingExamples() {}

    @Entity(name = "AuditTicket")
    @Table(name = "audit_ticket")
    public static class Ticket {
        @Id
        @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "audit_ticket_seq")
        @SequenceGenerator(name = "audit_ticket_seq", sequenceName = "audit_ticket_seq", allocationSize = 1)
        private Long id;
        @Column(nullable = false)
        private String title;

        protected Ticket() {}
        public Ticket(String title) { this.title = Objects.requireNonNull(title); }
        public Long getId() { return id; }

        // This entity has no inheritance hierarchy. Never hash a generated mutable ID.
        @Override public boolean equals(Object other) {
            if (this == other) return true;
            return other instanceof Ticket ticket
                    && getId() != null && getId().equals(ticket.getId());
        }
        @Override public int hashCode() { return Ticket.class.hashCode(); }
    }

    @Entity(name = "AuditAccount")
    @Table(name = "audit_account")
    public static class Account {
        @Id
        private Long id;
        @Column(nullable = false)
        private String name;
        protected Account() {}
        public Account(long id, String name) { this.id = id; this.name = name; }
        public Long getId() { return id; }
    }

    @Entity(name = "AuditAccountSettings")
    @Table(name = "audit_account_settings")
    public static class AccountSettings {
        @Id
        @Column(name = "account_id")
        private Long id;
        @MapsId
        @OneToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "account_id", nullable = false)
        private Account account;
        @Column(nullable = false)
        private String language;

        protected AccountSettings() {}
        public AccountSettings(Account account, String language) {
            this.account = Objects.requireNonNull(account);
            this.language = Objects.requireNonNull(language);
        }
        public Long getId() { return id; }
        public Account getAccount() { return account; }
        public String getLanguage() { return language; }
    }

    @Entity(name = "AuditTeam")
    @Table(name = "audit_team")
    public static class Team {
        @Id private Long id;
        protected Team() {}
        public Team(long id) { this.id = id; }
        public Long getId() { return id; }
    }

    @Entity(name = "AuditMember")
    @Table(name = "audit_member")
    public static class Member {
        @Id private Long id;
        protected Member() {}
        public Member(long id) { this.id = id; }
        public Long getId() { return id; }
    }

    @Embeddable
    public static class MembershipKey implements Serializable {
        @Column(name = "team_id") private Long teamId;
        @Column(name = "member_id") private Long memberId;
        protected MembershipKey() {}
        public MembershipKey(Long teamId, Long memberId) {
            this.teamId = Objects.requireNonNull(teamId);
            this.memberId = Objects.requireNonNull(memberId);
        }
        @Override public boolean equals(Object other) {
            return other instanceof MembershipKey key
                    && Objects.equals(teamId, key.teamId) && Objects.equals(memberId, key.memberId);
        }
        @Override public int hashCode() { return Objects.hash(teamId, memberId); }
    }

    @Entity(name = "AuditMembership")
    @Table(name = "audit_membership")
    public static class Membership {
        @EmbeddedId private MembershipKey id;
        @MapsId("teamId")
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "team_id", nullable = false)
        private Team team;
        @MapsId("memberId")
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "member_id", nullable = false)
        private Member member;
        @Column(name = "role_name", nullable = false)
        private String role;

        protected Membership() {}
        public Membership(Team team, Member member, String role) {
            this.team = Objects.requireNonNull(team);
            this.member = Objects.requireNonNull(member);
            this.id = new MembershipKey(team.getId(), member.getId());
            this.role = Objects.requireNonNull(role);
        }
        public String getRole() { return role; }
        public void changeRole(String role) { this.role = Objects.requireNonNull(role); }
    }

    @MappedSuperclass
    public abstract static class Profile {
        @Id private Long id;
        @Version private long version;
        @Column(nullable = false) private String title;
        @Column(name = "large_payload", nullable = false, length = 4000) private String payload;
        protected Profile() {}
        protected Profile(long id, String title, String payload) {
            this.id = id;
            this.title = title;
            this.payload = payload;
        }
        public void rename(String title) { this.title = Objects.requireNonNull(title); }
        public String getTitle() { return title; }
        public String getPayload() { return payload; }
        public long getVersion() { return version; }
    }

    @Entity(name = "AuditStaticProfile")
    @Table(name = "audit_static_profile")
    public static class StaticProfile extends Profile {
        protected StaticProfile() {}
        public StaticProfile(long id, String title, String payload) { super(id, title, payload); }
    }

    @Entity(name = "AuditDynamicProfile")
    @Table(name = "audit_dynamic_profile")
    @DynamicUpdate
    public static class DynamicProfile extends Profile {
        protected DynamicProfile() {}
        public DynamicProfile(long id, String title, String payload) { super(id, title, payload); }
    }

    @Entity(name = "AuditRetiredAsset")
    @Table(name = "audit_retired_asset")
    @SoftDelete(columnName = "deleted_flag", converter = NumericBooleanConverter.class)
    public static class RetiredAsset {
        @Id private Long id;
        @Column(name = "asset_code", nullable = false, unique = true)
        private String code;
        protected RetiredAsset() {}
        public RetiredAsset(long id, String code) { this.id = id; this.code = code; }
    }

    @Entity(name = "AuditPriceLine")
    @Table(name = "audit_price_line")
    public static class PriceLine {
        @Id private Long id;
        @Column(nullable = false) private int quantity;
        @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
        private BigDecimal unitPrice;
        @Formula("quantity * unit_price")
        private BigDecimal total;
        @Generated
        @ColumnDefault("'NEW'")
        @Column(name = "db_state", length = 20, nullable = false, updatable = false)
        private String dbState;

        protected PriceLine() {}
        public PriceLine(long id, int quantity, BigDecimal unitPrice) {
            this.id = id;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
        public void changeQuantity(int quantity) { this.quantity = quantity; }
        public BigDecimal getTotal() { return total; }
        public String getDbState() { return dbState; }
    }

    @Entity(name = "AuditLineView")
    @Immutable
    @Subselect("select id, quantity * unit_price as total from audit_price_line")
    @Synchronize("audit_price_line")
    public static class LineView {
        @Id private Long id;
        private BigDecimal total;
        protected LineView() {}
        public BigDecimal getTotal() { return total; }
        // Deliberately exposed for the negative test: @Immutable ignores dirty updates,
        // it does not make the Java object immutable or authorize database access.
        public void changeInMemoryTotal(BigDecimal value) { this.total = value; }
    }

    public static Class<?>[] entityClasses() {
        return new Class<?>[] { Ticket.class, Account.class, AccountSettings.class,
                Team.class, Member.class, Membership.class, StaticProfile.class,
                DynamicProfile.class, RetiredAsset.class, PriceLine.class, LineView.class };
    }
}
