package bg.hristomanov.education.rhe;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.rhe.EventContract.*;
class EventContractTest {
    static final Actor A=new Actor("tenant-a");
    static final String VALID="{\"eventId\":\"e1\",\"version\":1,\"type\":\"FUNDS_INVESTED\",\"tenant\":\"tenant-a\",\"account\":\"a1\",\"cents\":15000}";
    @Test void explicitWireContractAndPositiveIntegerCents(){
        assertEquals(new Event("e1",1,Type.FUNDS_INVESTED,"tenant-a","a1",15000),decode(A,VALID));
        assertEquals(0,decode(A,VALID.replace("FUNDS_INVESTED","ACCOUNT_OPENED").replace("15000","0")).cents());
    }
    @Test void invalidVersionTypeAmountAndUnknownOrDuplicateFieldsRejected(){
        for(String bad:new String[]{VALID.replace("\"version\":1","\"version\":2"),VALID.replace("FUNDS_INVESTED","UNKNOWN"),
            VALID.replace("15000","0"),VALID.replace("15000","-1"),VALID.replace("15000","1.5"),VALID.replace("15000","\"15000\""),
            VALID.replace("\"cents\":15000","\"cents\":15000,\"extra\":1"),VALID.replace("\"cents\":15000","\"cents\":15000,\"cents\":2"),
            VALID+" {}",VALID.replace("\"account\":\"a1\",","")})
            assertThrows(RuntimeException.class,()->decode(A,bad),bad);
    }
    @Test void scopeComesFromTrustedIngressNotEventText(){
        assertThrows(SecurityException.class,()->decode(A,VALID.replace("tenant-a","tenant-b")));
    }
}