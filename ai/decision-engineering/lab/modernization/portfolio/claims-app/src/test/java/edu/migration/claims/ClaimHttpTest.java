package edu.migration.claims;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class ClaimHttpTest {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    private final ObjectMapper json=new ObjectMapper();
    @BeforeEach void clear(){db.update("delete from mig_claim");}

    @Test void independentHttpAndPersistedRows()throws Exception{
        List<Map<String,Object>> report=new ArrayList<>();
        try(BufferedReader input=new BufferedReader(new InputStreamReader(
              Objects.requireNonNull(getClass().getResourceAsStream("/cases.csv")),StandardCharsets.UTF_8))){
            assertEquals("cents,partner,decision",input.readLine());
            String line;
            while((line=input.readLine())!=null){
                String[] fields=line.split(",");
                long cents=Long.parseLong(fields[0]);boolean partner=Boolean.parseBoolean(fields[1]);String expected=fields[2];
                ResponseEntity<String> response=http.postForEntity("/claims?cents="+cents+"&partner="+partner,null,String.class);
                assertEquals(200,response.getStatusCode().value());
                JsonNode body=json.readTree(response.getBody());
                assertEquals(4,body.size());
                assertTrue(body.get("id").isIntegralNumber());long id=body.get("id").asLong();assertTrue(id>0);
                assertTrue(body.get("amountCents").isIntegralNumber());assertEquals(cents,body.get("amountCents").asLong());
                assertTrue(body.get("partner").isBoolean());assertEquals(partner,body.get("partner").asBoolean());
                assertEquals(expected,body.get("decision").asText());
                assertEquals(body,json.readTree(http.getForObject("/claims/"+id,String.class)));
                Map<String,Object> persisted=db.queryForMap("select amount_cents,partner,decision from mig_claim where id=?",id);
                assertEquals(cents,((Number)persisted.get("amount_cents")).longValue());
                assertEquals(partner,persisted.get("partner"));assertEquals(expected,persisted.get("decision"));
                Map<String,Object> normalized=new LinkedHashMap<>();
                normalized.put("amountCents",body.get("amountCents").asLong());normalized.put("partner",body.get("partner").asBoolean());
                normalized.put("decision",body.get("decision").asText());normalized.put("stored",persisted);
                report.add(normalized);
            }
        }
        assertEquals(7,report.size());
        assertEquals(7,db.queryForObject("select count(*) from mig_claim",Integer.class).intValue());
        Files.createDirectories(Paths.get("target"));
        json.writeValue(Paths.get("target","parity.json").toFile(),report);
        System.out.println("MIGRATION_HTTP_PARITY "+json.writeValueAsString(report));
    }
    @Test void rejectedInputAndRollbackLeaveNoRows(){
        assertEquals(400,http.postForEntity("/claims?cents=-1&partner=false",null,String.class).getStatusCode().value());
        assertEquals(500,http.postForEntity("/claims?cents=10001&partner=false&fail=true",null,String.class).getStatusCode().value());
        assertEquals(404,http.getForEntity("/claims/999999999",String.class).getStatusCode().value());
        assertEquals(0,db.queryForObject("select count(*) from mig_claim",Integer.class).intValue());
    }
}
