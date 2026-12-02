package bg.hristomanov.education.ormaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.IdGeneratorType;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.generator.BeforeExecutionGenerator;
import org.hibernate.generator.EventType;
import org.hibernate.generator.GeneratorCreationContext;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.DialectOverride;
import org.hibernate.annotations.JoinFormula;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.Subselect;
import org.hibernate.annotations.Synchronize;
import org.hibernate.type.NumericBooleanConverter;
import org.hibernate.jdbc.Expectation;
import org.hibernate.dialect.OracleDialect;

import java.io.Serializable;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.EnumSet;
import java.util.UUID;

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


    /**
     * Legacy registry: business_code is a stable, non-null candidate key.
     * The entity still has a separate primary key and persistence identity.
     */
    @Entity(name = "AuditRegistryItem")
    @Table(name = "audit_registry_item")
    public static class RegistryItem {
        @Id private Long id;
        @Column(name = "business_code", nullable = false, unique = true, updatable = false, length = 24)
        private String code;
        @Column(nullable = false) private String description;

        protected RegistryItem() {}
        public RegistryItem(long id, String code, String description) {
            if (code == null || !code.matches("[A-Z0-9-]{1,24}")) {
                throw new IllegalArgumentException("Expected a canonical registry code");
            }
            this.id = id;
            this.code = code;
            this.description = Objects.requireNonNull(description);
        }
        public Long getId() { return id; }
        public String getCode() { return code; }
        public String getDescription() { return description; }
        public void rename(String value) { description = Objects.requireNonNull(value); }

        // Stable key only; mutable description and associated entities are excluded.
        @Override public boolean equals(Object other) {
            if (this == other) return true;
            return other instanceof RegistryItem item
                    && getCode() != null && getCode().equals(item.getCode());
        }
        @Override public int hashCode() { return Objects.hashCode(getCode()); }
    }

    @Entity(name = "AuditRegistryReference")
    @Table(name = "audit_registry_reference")
    public static class RegistryReference {
        @Id private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "registry_code", referencedColumnName = "business_code", nullable = false)
        private RegistryItem item;

        protected RegistryReference() {}
        public RegistryReference(long id, RegistryItem item) {
            this.id = id;
            this.item = Objects.requireNonNull(item);
        }
        public RegistryItem getItem() { return item; }
    }

    @Entity(name = "AuditCaseHeader")
    @Table(name = "audit_case_header")
    public static class CaseHeader {
        @Id @Column(name = "header_key") private Long id;

        // Derived read association, not a stored FK. Tie-break by unique event_key.
        @ManyToOne(fetch = FetchType.LAZY)
        @JoinFormula("(select e.event_key from audit_case_event e "
                + "where e.header_fk = header_key order by e.event_seq desc, e.event_key desc limit 1)")
        @DialectOverride.JoinFormula(dialect = OracleDialect.class,
                override = @JoinFormula("(select e.event_key from audit_case_event e "
                        + "where e.header_fk = header_key order by e.event_seq desc, e.event_key desc fetch first 1 row only)"))
        private CaseEvent latestEvent;

        protected CaseHeader() {}
        public CaseHeader(long id) { this.id = id; }
        public Long getId() { return id; }
        public CaseEvent getLatestEvent() { return latestEvent; }
    }

    @Entity(name = "AuditCaseEvent")
    @Table(name = "audit_case_event", indexes = @Index(name = "audit_case_event_latest_idx",
            columnList = "header_fk,event_seq,event_key"))
    public static class CaseEvent {
        @Id @Column(name = "event_key") private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "header_fk", nullable = false)
        private CaseHeader header;
        @Column(name = "event_seq", nullable = false)
        private int sequence;

        protected CaseEvent() {}
        public CaseEvent(long id, CaseHeader header, int sequence) {
            this.id = id;
            this.header = Objects.requireNonNull(header);
            this.sequence = sequence;
        }
        public Long getId() { return id; }
    }


    /**
     * Read-only ORM representation of the SAME physical row as PriceLine.
     * Its persistence-context identity is separate; it is not a live view of a Java object.
     */
    @Entity(name = "AuditPriceSummary")
    @Table(name = "audit_price_line")
    @Immutable
    public static class PriceSummary {
        @Id private Long id;
        @Column(nullable = false) private int quantity;

        protected PriceSummary() {}
        public int getQuantity() { return quantity; }
    }

    /**
     * Explicit versioned custom delete contract for a legacy numeric indicator.
     * Deliberately separate from the existing unversioned @SoftDelete example.
     * The SQL parameter order is PK then current version.
     */
    @Entity(name = "AuditVersionedRetirement")
    @Table(name = "audit_versioned_retirement")
    @SQLRestriction("deleted_flag = 0")
    @SQLDelete(sql = """
            update audit_versioned_retirement
            set deleted_flag=1, version_no=version_no+1
            where id=? and version_no=? and deleted_flag=0
            """, verify = Expectation.RowCount.class)
    public static class VersionedRetirement {
        @Id private Long id;
        @Version @Column(name = "version_no", nullable = false) private long version;
        @Column(name = "deleted_flag", nullable = false) private int deleted;
        @Column(nullable = false) private String title;

        protected VersionedRetirement() {}
        public VersionedRetirement(long id, String title) {
            this.id = id;
            this.title = Objects.requireNonNull(title);
        }
        public long getVersion() { return version; }
        public String getTitle() { return title; }
        public void rename(String value) { title = Objects.requireNonNull(value); }
    }

    // Only registered in a separate naming-strategy SessionFactory, not in entityClasses().
    @Entity(name = "AuditNamingProbe")
    @Table(name = "auditNamingProbe")
    public static class NamingProbe {
        @Id private Long id;
        @Column(nullable = false) private String displayName;
        @Column(name = "legacyCode", nullable = false) private String code;
        @Column(name = "\"ExactCode\"", nullable = false) private String exact;

        protected NamingProbe() {}
        public NamingProbe(long id, String displayName, String code, String exact) {
            this.id = id;
            this.displayName = displayName;
            this.code = code;
            this.exact = exact;
        }
    }


    /** Отделна factory избира pooled-lo, без да променя останалите mappings. */
    @Entity(name = "AuditPooledEntry")
    @Table(name = "audit_pooled_entry")
    public static class PooledEntry {
        @Id
        @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "audit_pooled_generator")
        @SequenceGenerator(name = "audit_pooled_generator", sequenceName = "audit_pooled_seq",
                initialValue = 1, allocationSize = 5)
        private Long id;
        @Column(nullable = false) private String label;

        protected PooledEntry() {}
        public PooledEntry(String label) { this.label = Objects.requireNonNull(label); }
        public Long getId() { return id; }
    }

    /** Типизирана конфигурация на генератор, без string-based @GenericGenerator. */
    @IdGeneratorType(ReferenceGenerator.class)
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.FIELD, ElementType.METHOD})
    public @interface GeneratedReference {
        String prefix();
    }

    public static class ReferenceGenerator implements BeforeExecutionGenerator {
        private final String prefix;

        public ReferenceGenerator(GeneratedReference configuration, GeneratorCreationContext context) {
            prefix = configuration.prefix();
            if (!prefix.matches("[A-Z]{2,6}")) {
                throw new IllegalArgumentException("Expected a bounded uppercase reference prefix");
            }
        }

        @Override public EnumSet<EventType> getEventTypes() {
            return EnumSet.of(EventType.INSERT);
        }

        @Override public Object generate(SharedSessionContractImplementor session, Object owner,
                                         Object currentValue, EventType eventType) {
            // UUID is a library-provided random identifier, not a homemade TSID algorithm.
            return prefix + "-" + UUID.randomUUID();
        }
    }

    @Entity(name = "AuditExternalReference")
    @Table(name = "audit_external_reference")
    public static class ExternalReference {
        @Id @GeneratedReference(prefix = "REF")
        @Column(length = 43, nullable = false)
        private String id;
        @Column(nullable = false) private String title;

        protected ExternalReference() {}
        public ExternalReference(String title) { this.title = Objects.requireNonNull(title); }
        public String getId() { return id; }
        public String getTitle() { return title; }
        public void rename(String title) { this.title = Objects.requireNonNull(title); }
    }

    /** Hibernate 6.6+ discriminator-based value inheritance, not entity inheritance. */
    @Embeddable
    @DiscriminatorColumn(name = "delivery_kind", length = 12)
    public static abstract class Destination {
        @Column(name = "delivery_label") private String label;

        protected Destination() {}
        protected Destination(String label) { this.label = Objects.requireNonNull(label); }
        public String getLabel() { return label; }
    }

    @Embeddable
    @DiscriminatorValue("EMAIL")
    public static class EmailDestination extends Destination {
        @Column(name = "delivery_email") private String email;

        protected EmailDestination() {}
        public EmailDestination(String label, String email) {
            super(label);
            this.email = Objects.requireNonNull(email);
        }
        public String getEmail() { return email; }
    }

    @Embeddable
    @DiscriminatorValue("SMS")
    public static class SmsDestination extends Destination {
        @Column(name = "delivery_phone") private String phone;

        protected SmsDestination() {}
        public SmsDestination(String label, String phone) {
            super(label);
            this.phone = Objects.requireNonNull(phone);
        }
        public String getPhone() { return phone; }
    }

    @Entity(name = "AuditDeliveryPlan")
    @Table(name = "audit_delivery_plan")
    public static class DeliveryPlan {
        @Id private Long id;
        @Embedded private Destination destination;

        protected DeliveryPlan() {}
        public DeliveryPlan(long id, Destination destination) {
            this.id = id;
            this.destination = Objects.requireNonNull(destination);
        }
        public Destination getDestination() { return destination; }
        public void changeDestination(Destination destination) {
            this.destination = Objects.requireNonNull(destination);
        }
    }


    /** Един SQL ред за всяко известие; numeric discriminator е schema contract, не priority. */
    @Entity(name = "AuditNotification")
    @Table(name = "audit_notification")
    @Inheritance(strategy = InheritanceType.SINGLE_TABLE)
    @DiscriminatorColumn(name = "notification_kind", discriminatorType = DiscriminatorType.INTEGER)
    public static abstract class Notification {
        @Id private Long id;
        @Column(nullable = false) private String subject;

        protected Notification() {}
        protected Notification(long id, String subject) {
            this.id = id;
            this.subject = Objects.requireNonNull(subject);
        }
        public Long getId() { return id; }
        public String getSubject() { return subject; }
    }

    @Entity(name = "AuditEmailNotification")
    @DiscriminatorValue("10")
    public static class EmailNotification extends Notification {
        @Column(name = "email_address") private String address;

        protected EmailNotification() {}
        public EmailNotification(long id, String subject, String address) {
            super(id, subject);
            this.address = Objects.requireNonNull(address);
        }
        public String getAddress() { return address; }
    }

    @Entity(name = "AuditSmsNotification")
    @DiscriminatorValue("20")
    public static class SmsNotification extends Notification {
        @Column(name = "phone_number") private String number;

        protected SmsNotification() {}
        public SmsNotification(long id, String subject, String number) {
            super(id, subject);
            this.number = Objects.requireNonNull(number);
        }
        public String getNumber() { return number; }
    }

    public static Class<?>[] entityClasses() {
        return new Class<?>[] { Ticket.class, Account.class, AccountSettings.class,
                Team.class, Member.class, Membership.class, StaticProfile.class,
                DynamicProfile.class, RetiredAsset.class, PriceLine.class, LineView.class,
                RegistryItem.class, RegistryReference.class, CaseHeader.class, CaseEvent.class,
                PriceSummary.class, VersionedRetirement.class, ExternalReference.class,
                DeliveryPlan.class, Destination.class, EmailDestination.class, SmsDestination.class,
                Notification.class, EmailNotification.class, SmsNotification.class };
    }
}
