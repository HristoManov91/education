package bg.hristomanov.education.cleanai.adapterai.negative;

import bg.hristomanov.education.cleanai.adapterjdbc.JdbcRecipeCatalog;

/** Negative control only. */
public final class PersistenceLeak {
    private final JdbcRecipeCatalog catalog;
    public PersistenceLeak(JdbcRecipeCatalog catalog) { this.catalog = catalog; }
    public JdbcRecipeCatalog catalog() { return catalog; }
}
