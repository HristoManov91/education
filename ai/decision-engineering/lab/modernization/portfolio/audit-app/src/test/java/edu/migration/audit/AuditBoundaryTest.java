package edu.migration.audit;
import edu.migration.shared.ClaimAccess;
import edu.migration.shared.JavaSeNamespaces;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AuditBoundaryTest {
    @Test void consumerAndSharedLibraryExposeSameNamespace()throws Exception{
        Class<?> em=Class.forName(System.getProperty("migration.namespace")+".EntityManager");
        assertNotNull(AuditBoundary.class.getMethod("decision",em,long.class));
        assertNotNull(ClaimAccess.class.getMethod("find",em,long.class));
        assertEquals("javax.sql.DataSource|javax.crypto.Cipher|javax.xml.parsers.DocumentBuilderFactory",JavaSeNamespaces.types());
    }
}
