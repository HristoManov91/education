// Oracle19c standalone, MANUAL-ONLY. No Oracle dependency in the normal Maven reactor.
// Use an approved sandbox account and a compatible external Oracle JDBC jar.
// java --class-path /approved/path/ojdbc.jar OracleStatementCacheLab.java
// Provide ORACLE_JDBC_URL, ORACLE_JDBC_USER and ORACLE_JDBC_PASSWORD through your
// approved environment/secret mechanism. Do not paste credentials into source or logs.
import java.sql.Connection;
import java.sql.DriverManager;
import oracle.jdbc.OracleConnection;
import oracle.jdbc.OracleStatement;

class OracleStatementCacheLab {
    private static final String SQL="SELECT /* VM116_SC_ORACLE */ CAST(? AS NUMBER) FROM dual";
    public static void main(String[] args) throws Exception {
        run(false);
        run(true);
    }

    private static String required(String key) {
        String v=System.getenv(key);
        if(v==null||v.isBlank())throw new IllegalArgumentException("Missing environment variable "+key);
        return v;
    }

    private static void run(boolean enabled) throws Exception {
        // A fresh owned standalone connection; never configure or close someone else's pooled physical handle.
        try(Connection c=DriverManager.getConnection(required("ORACLE_JDBC_URL"),
                required("ORACLE_JDBC_USER"),required("ORACLE_JDBC_PASSWORD"))) {
            var oracle=c.unwrap(OracleConnection.class);
            oracle.setExplicitCachingEnabled(false);
            oracle.setStatementCacheSize(enabled?8:0);
            oracle.setImplicitCachingEnabled(enabled);
            System.out.printf("driver=%s implicit=%s cacheSize=%d%n",
                    c.getMetaData().getDriverVersion(),oracle.getImplicitCachingEnabled(),oracle.getStatementCacheSize());
            for(int value:new int[]{11,22,33}) {
                try(var q=c.prepareStatement(SQL)) {
                    // Deprecated in 19c API: observational teaching aid only; never use for correctness.
                    int state=q.unwrap(OracleStatement.class).creationState();
                    q.setInt(1,value);
                    try(var r=q.executeQuery()) {
                        if(!r.next()||r.getInt(1)!=value||r.wasNull()||r.next())
                            throw new AssertionError("Unexpected bound value result");
                    }
                    String label=state==OracleStatement.IMPLICIT?"IMPLICIT":
                            state==OracleStatement.EXPLICIT?"EXPLICIT":
                            state==OracleStatement.NEW?"NEW":"UNKNOWN("+state+")";
                    System.out.printf("bound synthetic value=%d statement origin=%s%n",value,label);
                }
            }
            // Expected on a compatible 19c driver: NEW for a fresh statement, then
            // implicit reuse may be observed when enabled. No timing/hit ratio assertion.
            // Close of owned physical connection releases remaining resources.
        }
    }
}
