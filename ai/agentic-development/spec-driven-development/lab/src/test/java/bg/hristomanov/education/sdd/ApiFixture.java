package bg.hristomanov.education.sdd;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

abstract class ApiFixture {
    static PostgreSQLContainer pg;
    static ConfigurableApplicationContext app;
    static JdbcTemplate db;
    static int port;
    static final JsonMapper JSON=JsonMapper.builder().build();
    static final String ALICE="a-alice",BOB="a-bob",EVE="b-eve",START="2027-01-10",END="2027-01-12";
    static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    @BeforeAll static void start(){
        pg=new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));pg.start();
        app=new SpringApplicationBuilder(BookingApp.class).web(WebApplicationType.SERVLET).run(
            "--server.port=0","--server.address=127.0.0.1","--spring.main.banner-mode=off",
            "--spring.datasource.url="+pg.getJdbcUrl(),"--spring.datasource.username="+pg.getUsername(),"--spring.datasource.password="+pg.getPassword());
        port=((WebServerApplicationContext)app).getWebServer().getPort();db=new JdbcTemplate(app.getBean(DataSource.class));
        assertTrue(db.queryForObject("show server_version",String.class).startsWith("17."));
        assertEquals(1,db.queryForObject("select count(*) from flyway_schema_history where success and version='1'",Integer.class));
    }
    @AfterAll static void stop(){try{if(app!=null)app.close();}finally{if(pg!=null)pg.stop();}}
    @BeforeEach void fixture(){
        db.execute("TRUNCATE sd_booking,sd_room RESTART IDENTITY");
        db.update("INSERT INTO sd_room(room_id,tenant_id,capacity) VALUES ('A102','hotel-a',4),('B101','hotel-b',4),('A101','hotel-a',2)");
    }
    static long seed(String tenant,String owner,String room,String in,String out,String status){
        return db.queryForObject("INSERT INTO sd_booking(tenant_id,owner_id,room_id,check_in,check_out,guests,status) VALUES (?,?,?,?,?,1,?) RETURNING id",
            Long.class,tenant,owner,room,LocalDate.parse(in),LocalDate.parse(out),status);
    }
    static int count(){return db.queryForObject("SELECT count(*) FROM sd_booking",Integer.class);}
    static int confirmed(){return db.queryForObject("SELECT count(*) FROM sd_booking WHERE status='CONFIRMED'",Integer.class);}
    static String status(long id){return db.queryForObject("SELECT status FROM sd_booking WHERE id=?",String.class,id);}
    record Reply(int status,JsonNode json){}
    static Reply request(String actor,String method,String path,String body)throws Exception{
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(12));
        if(actor!=null)b.header("X-Fixture-Actor",actor);
        if("GET".equals(method))b.GET();else b.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body==null?"{}":body));
        var r=HTTP.send(b.build(),HttpResponse.BodyHandlers.ofString());
        return new Reply(r.statusCode(),JSON.readTree(r.body()));
    }
    static Reply search(String actor,String in,String out,int guests)throws Exception{
        return request(actor,"GET","/rooms?checkIn="+in+"&checkOut="+out+"&guests="+guests,null);
    }
    static Reply book(String actor,String room,String in,String out,int guests)throws Exception{
        return request(actor,"POST","/bookings",JSON.writeValueAsString(Map.of("roomId",room,"checkIn",in,"checkOut",out,"guests",guests)));
    }
    static Reply cancel(String actor,long id)throws Exception{return request(actor,"POST","/bookings/"+id+"/cancel","{}");}
    static void rooms(Reply r,String... ids){
        assertEquals(200,r.status(),r.json().toString());
        assertTrue(r.json().isArray());
        var actual=new ArrayList<String>();r.json().forEach(x->actual.add(x.asText()));assertEquals(List.of(ids),actual);
    }
    static long created(Reply r){assertEquals(201,r.status(),r.json().toString());assertEquals("CONFIRMED",r.json().path("status").asText());long id=r.json().path("id").asLong();assertTrue(id>0);return id;}
    static void failure(Reply r,int code,String reason){assertEquals(code,r.status(),r.json().toString());assertEquals(reason,r.json().path("reason").asText());}
}
