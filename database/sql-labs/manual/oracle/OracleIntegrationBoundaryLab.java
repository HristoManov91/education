// Manual-only, Java 25 + a compatible approved Oracle JDBC driver.
// Run with java --class-path /approved/path/ojdbc.jar OracleIntegrationBoundaryLab.java
// Use a disposable Oracle19c schema, NEVER a shared/production schema. No default URL/password.
// Required environment: EDU_ORACLE_URL, EDU_ORACLE_USER, EDU_ORACLE_PASSWORD,
// EDU_ORACLE_DISPOSABLE_SCHEMA (exact authenticated schema; must start EDU_IT_).
// The caller obtains the schema and permissions from an authorized administrator.
import java.sql.*;
import java.util.UUID;

class OracleIntegrationBoundaryLab {
    private static String env(String name) {
        String value=System.getenv(name);
        if(value==null||value.isBlank())throw new IllegalArgumentException("Required: "+name);
        return value;
    }
    private static Connection open() throws SQLException {
        var c=DriverManager.getConnection(env("EDU_ORACLE_URL"),env("EDU_ORACLE_USER"),env("EDU_ORACLE_PASSWORD"));
        try {
            var expected=env("EDU_ORACLE_DISPOSABLE_SCHEMA");
            if(!expected.matches("EDU_IT_[A-Z0-9_]{1,20}")
                ||c.getMetaData().getDatabaseMajorVersion()!=19
                ||!expected.equals(value(c,"SELECT SYS_CONTEXT('USERENV','SESSION_USER') FROM dual"))
                ||!expected.equals(value(c,"SELECT SYS_CONTEXT('USERENV','CURRENT_SCHEMA') FROM dual"))) {
                throw new IllegalStateException("Expected explicitly approved disposable Oracle19c schema");
            }
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            return c;
        } catch(Exception failure) {
            c.close();
            throw failure;
        }
    }
    public static void main(String[] args) throws Exception {
        String table="EDU_PROBE_"+UUID.randomUUID().toString().replace("-","").substring(0,12).toUpperCase(java.util.Locale.ROOT);
        String extra=table+"_DDL";
        boolean created=false,extraCreated=false;
        try(var a=open();var b=open()) {
            try {
                execute(a,"CREATE TABLE "+table+"(id NUMBER PRIMARY KEY,label VARCHAR2(20), amount NUMBER CHECK(amount>=0))");
                created=true;
                execute(a,"INSERT INTO "+table+" VALUES(1,'',10)");
                check(count(b,table)==0,"uncommitted insert visible");
                a.commit();
                check(count(b,table)==1,"commit not visible");
                check(value(b,"SELECT CASE WHEN label IS NULL THEN 'NULL' ELSE 'VALUE' END FROM "+table).equals("NULL"),"empty string");
                execute(a,"INSERT INTO "+table+" VALUES(2,'ok',20)");
                try {
                    execute(a,"INSERT INTO "+table+" VALUES(1,'duplicate',1)");
                    throw new AssertionError("Expected duplicate key");
                } catch(SQLException expected) {
                    check(expected.getErrorCode()==1,"unexpected error code "+expected.getErrorCode());
                }
                check(count(a,table)==2,"Oracle statement failure should retain earlier pending insert");
                check(count(b,table)==1,"pending insert visible");
                a.rollback();
                check(count(b,table)==1,"rollback not preserved");
                // Intentional isolated Oracle DDL boundary demonstration, not production advice.
                execute(a,"INSERT INTO "+table+" VALUES(3,'ddl',30)");
                execute(a,"CREATE TABLE "+extra+"(id NUMBER PRIMARY KEY)");
                extraCreated=true;
                a.rollback();
                check(count(b,table)==2,"implicit DDL commit not observed");
                System.out.println("Oracle19c manual assertions passed; DB version "+a.getMetaData().getDatabaseProductVersion());
            } finally {
                // Both connections belong only to this lab. Do not execute DDL if rollback fails.
                a.rollback();
                b.rollback();
                if(extraCreated)execute(a,"DROP TABLE "+extra+" PURGE");
                if(created)execute(a,"DROP TABLE "+table+" PURGE");
            }
        }
    }
    private static void execute(Connection c,String sql)throws SQLException {
        try(var s=c.createStatement()){s.execute(sql);}
    }
    private static String value(Connection c,String sql)throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)){check(r.next(),"missing result");return r.getString(1);}
    }
    private static long count(Connection c,String table)throws SQLException{return Long.parseLong(value(c,"SELECT count(*) FROM "+table));}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
