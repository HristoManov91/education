package edu.migration.claims;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit probe: no clearing shared rows; modern writes, reverted legacy reads. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class CoexistenceProbe {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    private final ObjectMapper json=new ObjectMapper();
    @Test void newWriterAndOldReader()throws Exception{
        String mode=System.getProperty("migration.probe");
        assertTrue("write".equals(mode)||"read".equals(mode),"Explicit fixture probe mode required");
        if("write".equals(mode)){
            assertEquals(0,db.queryForObject("select count(*) from mig_claim",Integer.class).intValue());
            varWrite();
        }
        assertEquals(1,db.queryForObject("select count(*) from mig_claim",Integer.class).intValue());
        Map<String,Object> row=db.queryForMap("select id,amount_cents,partner,decision from mig_claim");
        long id=((Number)row.get("id")).longValue();
        assertEquals(31415L,((Number)row.get("amount_cents")).longValue());
        assertEquals(false,row.get("partner"));assertEquals("REVIEW",row.get("decision"));
        JsonNode answer=json.readTree(http.getForObject("/claims/"+id,String.class));
        assertEquals(4,answer.size());assertEquals(id,answer.get("id").asLong());
        assertEquals(31415L,answer.get("amountCents").asLong());
        assertTrue(answer.get("partner").isBoolean());assertFalse(answer.get("partner").asBoolean());
        assertEquals("REVIEW",answer.get("decision").asText());
        assertEquals(1,db.queryForObject("select count(*) from mig_claim",Integer.class).intValue());
        System.out.println("MIG36_COEXISTENCE_"+mode.toUpperCase(java.util.Locale.ROOT)+" id="+id);
    }
    private void varWrite()throws Exception{
        org.springframework.http.ResponseEntity<String> reply=http.postForEntity("/claims?cents=31415&partner=false",null,String.class);
        assertEquals(200,reply.getStatusCode().value());
        assertEquals("REVIEW",json.readTree(reply.getBody()).get("decision").asText());
    }
}
