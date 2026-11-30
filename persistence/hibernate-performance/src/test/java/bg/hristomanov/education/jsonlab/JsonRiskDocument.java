package bg.hristomanov.education.jsonlab;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Objects;

/** Isolated fixture: versioned, bounded, typed JSON value, not an independently managed collection. */
@Entity(name = "JsonRiskDocument")
@Table(name = "vm116_json_orm")
@DynamicUpdate
public class JsonRiskDocument {
    @Id
    private Long id;

    @Column(nullable = false, length = 40)
    private String title;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false)
    private RiskMetadata payload;

    @Version
    private long version;

    protected JsonRiskDocument() {}

    public JsonRiskDocument(long id, String title, RiskMetadata payload) {
        this.id = id;
        this.title = Objects.requireNonNull(title);
        this.payload = Objects.requireNonNull(payload);
    }

    public record Measurement(String code, int qty) {
        public Measurement {
            Objects.requireNonNull(code);
            if (qty < 1) throw new IllegalArgumentException("Positive quantity required");
        }
    }

    public record RiskMetadata(int schemaVersion, String channel, int risk, List<Measurement> items) {
        public RiskMetadata {
            if (schemaVersion != 2 || risk < 0 || risk > 100)
                throw new IllegalArgumentException("Unsupported schema version or risk");
            Objects.requireNonNull(channel);
            items = List.copyOf(items);
        }

        public RiskMetadata withRisk(int newRisk) {
            return new RiskMetadata(schemaVersion, channel, newRisk, items);
        }
    }

    public String title() { return title; }
    public RiskMetadata payload() { return payload; }
    public long version() { return version; }
    public void rename(String newTitle) { title = Objects.requireNonNull(newTitle); }
    public void replacePayload(RiskMetadata newPayload) { payload = Objects.requireNonNull(newPayload); }
}
