package bg.hristomanov.education.tenantaudit;

import org.hibernate.engine.jdbc.connections.spi.AbstractDataSourceBasedMultiTenantConnectionProviderImpl;
import javax.sql.DataSource;
import java.util.Map;
import java.util.Objects;

/**
 * Allowlisted immutable routing registry. Each target has stable connection settings.
 * DataSource lifecycle belongs to the caller. Bootstrap metadata target is not a
 * fallback for missing or unknown request tenants.
 */
public final class TenantDataSources extends AbstractDataSourceBasedMultiTenantConnectionProviderImpl<String> {
    private final DataSource metadataSource;
    private final Map<String, DataSource> targets;

    public TenantDataSources(DataSource metadataSource, Map<String, DataSource> targets) {
        this.metadataSource = Objects.requireNonNull(metadataSource);
        this.targets = Map.copyOf(targets);
        if (this.targets.isEmpty()) throw new IllegalArgumentException("Empty tenant registry");
    }

    @Override protected DataSource selectAnyDataSource() { return metadataSource; }

    @Override protected DataSource selectDataSource(String tenantIdentifier) {
        if (tenantIdentifier == null || tenantIdentifier.isBlank())
            throw new IllegalArgumentException("Missing tenant");
        DataSource target = targets.get(tenantIdentifier);
        if (target == null) throw new IllegalArgumentException("Unknown tenant");
        return target;
    }

    // Ordinary pooled JDBC connections cannot guarantee aggressive reacquisition.
    @Override public boolean supportsAggressiveRelease() { return false; }
}
