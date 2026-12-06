package bg.hristomanov.education.vectorsearch;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.sql.*;
import javax.sql.DataSource;
import java.nio.file.*;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.junit.jupiter.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.annotation.Bean;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.annotation.Tool;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.service.AiServices;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.*;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.vectorsearch.CatalogRepository.*;

@Testcontainers
@Timeout(90)
class PostgresVectorIT {
    @Container static final PostgreSQLContainer PG=new PostgreSQLContainer(DockerImageName.parse("education-vs-pg:dev").asCompatibleSubstituteFor("postgres"));
    static PGSimpleDataSource ds;
    CatalogRepository repo;
    static final float[] QUERY={1,0,0};
    static final String MODEL="fixture-v1";
    @BeforeAll static void schema()throws Exception{
        ds=new PGSimpleDataSource();ds.setURL(PG.getJdbcUrl());ds.setUser(PG.getUsername());ds.setPassword(PG.getPassword());
        Flyway.configure().dataSource(ds).load().migrate();
        try(var c=ds.getConnection();var st=c.createStatement();var rs=st.executeQuery("SELECT current_setting('server_version'), (SELECT extversion FROM pg_extension WHERE extname='vector'), postgis_full_version()")){
            assertTrue(rs.next());assertTrue(rs.getString(1).startsWith("17."));assertEquals("0.8.7",rs.getString(2));
            System.out.println("VS_DATABASE "+rs.getString(1)+" pgvector="+rs.getString(2)+" "+rs.getString(3));
        }
    }
    @BeforeEach void fixture()throws Exception{
        sql("TRUNCATE vs_hotel,vs_ann,vs_orm");
        sql("DROP INDEX IF EXISTS vs_hnsw,vs_ivf");
        repo=new CatalogRepository(ds);
        add(1,"tenant-a",45000,true,8.01,47.0,MODEL,new float[]{1,0,0});
        add(2,"tenant-a",22000,true,8.0,47.4,MODEL,new float[]{1,.1f,0});
        add(3,"tenant-a",23000,true,8.0,47.05,MODEL,new float[]{1,.3f,0});
        add(4,"tenant-a",19000,true,8.0,47.1,MODEL,new float[]{1,.5f,0});
        add(5,"tenant-a",24000,true,8.0,47.02,MODEL,new float[]{1,.7f,0});
        add(6,"tenant-b",100,true,8.0,47.0,MODEL,QUERY);
        add(7,"tenant-a",100,false,8.0,47.0,MODEL,QUERY);
        add(8,"tenant-a",100,true,8.0,47.0,"fixture-v2",QUERY);
        add(9,"tenant-a",100,true,8.0,47.0,MODEL,null);
    }
    void add(long id,String tenant,int price,boolean active,Double lon,Double lat,String model,float[] v){
        repo.addPending(tenant,id,"Hotel "+id,"synthetic",price,active,lon,lat,model);
        if(v!=null)assertTrue(repo.publish(repo.ticket(tenant,id),v));
    }
    static void sql(String s)throws SQLException{try(var c=ds.getConnection();var st=c.createStatement()){st.execute(s);}}
    static Criteria criteria(){return new Criteria("tenant-a",MODEL,25000,8,47,15000,3,QUERY);}
    static List<Long> ids(List<Hit> rows){return rows.stream().map(Hit::id).toList();}
    static List<Long> ids(Connection c,String query)throws SQLException{
        try(var st=c.createStatement();var r=st.executeQuery(query)){var a=new ArrayList<Long>();while(r.next())a.add(r.getLong(1));return a;}
    }
    @Test void exactQueryUsesAllHardConstraintsBeforeRanking(){
        var rows=repo.search(criteria());
        assertEquals(List.of(3L,4L,5L),ids(rows));
        assertEquals(List.of(23000,19000,24000),rows.stream().map(Hit::priceCents).toList());
        assertTrue(rows.stream().allMatch(h->h.meters()<=15000&&h.priceCents()<=25000));
        assertEquals(Vectors.cosine(QUERY,new float[]{1,.3f,0}),rows.getFirst().distance(),1e-6);
    }
    @Test void globalTopKThenFilteringLosesEligibleRows()throws Exception{
        try(var c=ds.getConnection()){
            var wrong=ids(c,"""
                WITH global_top AS MATERIALIZED (
                    SELECT * FROM vs_hotel WHERE status='READY' ORDER BY embedding <=> '[1,0,0]'::vector,id LIMIT 3
                )
                SELECT id FROM global_top WHERE tenant_id='tenant-a' AND active AND desired_model='fixture-v1'
                  AND price_cents<=25000 AND ST_DWithin(location,ST_SetSRID(ST_MakePoint(8,47),4326)::geography,15000)
                """);
            assertTrue(wrong.size()<3);assertEquals(List.of(3L,4L,5L),ids(repo.search(criteria())));
        }
    }
    @Test void geographyUnitsAxisAndInclusivePriceAndRadius(){
        var q=new Criteria("tenant-a",MODEL,23000,8,47,15000,3,QUERY);
        assertEquals(List.of(3L,4L),ids(repo.search(q)));
        var swapped=new Criteria("tenant-a",MODEL,25000,47,8,15000,3,QUERY);
        assertTrue(repo.search(swapped).isEmpty());
        var radius=new Criteria("tenant-a",MODEL,25000,8,47,3000,3,QUERY);
        assertEquals(List.of(5L),ids(repo.search(radius)));
        var atAnchor=new Criteria("tenant-b",MODEL,100,8,47,0,3,QUERY);
        assertEquals(List.of(6L),ids(repo.search(atAnchor)));
    }
    @Test void missingLocationAndWrongModelAreExcluded(){
        add(10,"tenant-a",100,true,null,null,MODEL,QUERY);
        assertEquals(List.of(3L,4L,5L),ids(repo.search(criteria())));
        var q=new Criteria("tenant-a","fixture-v2",25000,8,47,15000,3,QUERY);
        assertEquals(List.of(8L),ids(repo.search(q)));
    }
    @Test void realDistanceOperatorsMatchIndependentMath()throws Exception{
        try(var c=ds.getConnection();var st=c.createStatement();var r=st.executeQuery("SELECT '[1,0,0]'::vector <=> '[0,2,0]'::vector, '[1,0,0]'::vector <-> '[0,2,0]'::vector, '[1,0,0]'::vector <#> '[2,0,0]'::vector")){
            assertTrue(r.next());assertEquals(1,r.getDouble(1),1e-6);assertEquals(Math.sqrt(5),r.getDouble(2),1e-6);assertEquals(-2,r.getDouble(3),1e-6);
        }
    }
    @Test void dynamicPriceDoesNotInvalidateEmbeddingButChangesEligibility(){
        assertEquals(1,repo.changePrice("tenant-a",3,26000));assertEquals(List.of(4L,5L),ids(repo.search(criteria())));
        assertEquals(1,repo.changePrice("tenant-a",3,23000));assertEquals(List.of(3L,4L,5L),ids(repo.search(criteria())));
        assertThrows(IllegalStateException.class,()->repo.ticket("tenant-a",3));
        assertEquals(0,repo.changePrice("tenant-b",3,0));
    }
    @Test void changedContentAndModelInvalidateAndRejectStalePublication(){
        var stale=repo.ticket("tenant-a",9);
        assertEquals(1,repo.changeSemantic("tenant-a",9,"Hotel 9","new text","fixture-v2"));
        assertFalse(repo.publish(stale,QUERY));var second=repo.ticket("tenant-a",9);assertNotEquals(stale.hash(),second.hash());
        assertEquals(1,repo.changeSemantic("tenant-a",9,"Hotel 9","new text",MODEL));
        assertFalse(repo.publish(second,QUERY));assertFalse(repo.publish(stale,QUERY));
        var fresh=repo.ticket("tenant-a",9);assertEquals(3,fresh.revision());assertTrue(repo.publish(fresh,QUERY));
        assertEquals(0,repo.changeSemantic("tenant-a",9,"Hotel 9","new text",MODEL));
        assertEquals(List.of(9L,3L,4L),ids(repo.search(criteria())));
    }
    @Test void twoConcurrentWorkersOnlyOnePublishes()throws Exception{
        var ticket=repo.ticket("tenant-a",9);var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var a=pool.submit(()->{gate.await();return repo.publish(ticket,new float[]{1,0,0});});
            var b=pool.submit(()->{gate.await();return repo.publish(ticket,new float[]{0,1,0});});
            gate.countDown();assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
        }
        assertFalse(repo.publish(ticket,QUERY));
    }
    @Test void databaseConstraintRejectsInconsistentReadyMetadata()throws Exception{
        assertThrows(SQLException.class,()->sql("UPDATE vs_hotel SET embedded_hash=NULL WHERE id=3"));
        assertThrows(SQLException.class,()->sql("UPDATE vs_hotel SET embedding='[0,0,0]'::vector WHERE id=3"));
        assertEquals(List.of(3L,4L,5L),ids(repo.search(criteria())));
    }
    static final String ANN="SELECT id FROM vs_ann WHERE tenant_id='eligible' ORDER BY embedding <=> '[1,0,0]'::vector LIMIT 5";
    static void annCorpus()throws SQLException{
        sql("INSERT INTO vs_ann SELECT n, CASE WHEN n<=150 THEN 'other' ELSE 'eligible' END, ARRAY[1.0::real,(0.1+n*0.002)::real,0.0::real]::vector FROM generate_series(1,600) n");
        sql("ANALYZE vs_ann");
    }
    static List<Long> exactAnn(Connection c)throws SQLException{
        return ids(c,"WITH eligible AS MATERIALIZED (SELECT * FROM vs_ann WHERE tenant_id='eligible') SELECT id FROM eligible ORDER BY embedding <=> '[1,0,0]'::vector,id LIMIT 5");
    }
    static String plan(Connection c,String q)throws SQLException{
        try(var st=c.createStatement();var r=st.executeQuery("EXPLAIN (ANALYZE, BUFFERS) "+q)){
            var b=new StringBuilder();while(r.next())b.append(r.getString(1)).append('\n');return b.toString();
        }
    }
    static void setting(Connection c,String s)throws SQLException{try(var st=c.createStatement()){st.execute(s);}}
    static double report(String label,List<Long> exact,List<Long> result,String plan){
        assertTrue(result.stream().allMatch(id->id>150&&id<=600));assertTrue(result.size()<=5);
        var m=Vectors.metrics(exact,result);double recall=m.recall().orElseThrow();
        System.out.println("VS_ANN "+label+" exact="+exact+" returned="+result+" recall="+recall+"\n"+plan);return recall;
    }
    @Test void realHnswIndexAndIterativeScanAgainstExactOracle()throws Exception{
        annCorpus();sql("CREATE INDEX vs_hnsw ON vs_ann USING hnsw(embedding vector_cosine_ops)");
        try(var c=ds.getConnection()){
            c.setAutoCommit(false);
            var expected=exactAnn(c);assertEquals(List.of(151L,152L,153L,154L,155L),expected);
            setting(c,"SET LOCAL enable_seqscan=off");setting(c,"SET LOCAL hnsw.ef_search=4");setting(c,"SET LOCAL hnsw.iterative_scan=off");
            var low=ids(c,ANN);var lowPlan=plan(c,ANN);assertTrue(lowPlan.contains("vs_hnsw"),lowPlan);
            assertTrue(low.size()<5);report("hnsw-low",expected,low,lowPlan);
            setting(c,"SET LOCAL hnsw.ef_search=1000");setting(c,"SET LOCAL hnsw.iterative_scan=strict_order");
            var high=ids(c,ANN);var highPlan=plan(c,ANN);assertTrue(highPlan.contains("vs_hnsw"),highPlan);
            assertEquals(1.0,report("hnsw-high-iterative",expected,high,highPlan),1e-12);
            c.rollback();
        }
    }
    @Test void realIvfflatIndexAndProbeSettingsAgainstExactOracle()throws Exception{
        annCorpus();sql("CREATE INDEX vs_ivf ON vs_ann USING ivfflat(embedding vector_cosine_ops) WITH (lists=10)");
        try(var c=ds.getConnection()){
            c.setAutoCommit(false);var expected=exactAnn(c);assertEquals(List.of(151L,152L,153L,154L,155L),expected);
            setting(c,"SET LOCAL enable_seqscan=off");setting(c,"SET LOCAL ivfflat.probes=1");setting(c,"SET LOCAL ivfflat.iterative_scan=off");
            var low=ids(c,ANN);var lowPlan=plan(c,ANN);assertTrue(lowPlan.contains("vs_ivf"),lowPlan);report("ivf-probe1",expected,low,lowPlan);
            setting(c,"SET LOCAL ivfflat.probes=5");setting(c,"SET LOCAL ivfflat.iterative_scan=relaxed_order");
            setting(c,"SET LOCAL ivfflat.max_probes=10");
            var high=ids(c,ANN);var highPlan=plan(c,ANN);assertTrue(highPlan.contains("vs_ivf"),highPlan);
            assertTrue(report("ivf-probe5-iterative",expected,high,highPlan)>0);
            c.rollback();
        }
    }
    @Entity(name="VectorRow") @Table(name="vs_orm")
    public static class VectorRow {
        @Id Long id;
        @JdbcTypeCode(SqlTypes.VECTOR) @Array(length=3) float[] embedding;
        public VectorRow(){}
        VectorRow(long id,float[] v){this.id=id;embedding=v;}
    }
    @Test void realHibernateVectorPersistLoadAndHqlCosine(){
        var cfg=new org.hibernate.cfg.Configuration().addAnnotatedClass(VectorRow.class)
            .setProperty("hibernate.connection.url",PG.getJdbcUrl())
            .setProperty("hibernate.connection.username",PG.getUsername())
            .setProperty("hibernate.connection.password",PG.getPassword())
            .setProperty("hibernate.hbm2ddl.auto","none");
        try(var sf=cfg.buildSessionFactory()){
            sf.inTransaction(s->{s.persist(new VectorRow(1,new float[]{1,0,0}));s.persist(new VectorRow(2,new float[]{0,1,0}));});
            sf.inTransaction(s->{
                assertArrayEquals(new float[]{1,0,0},s.find(VectorRow.class,1L).embedding);
                var rows=s.createSelectionQuery("select v.id from VectorRow v order by cosine_distance(v.embedding,cast('[1,0,0]' as vector)),v.id",Long.class).getResultList();
                assertEquals(List.of(1L,2L),rows);
            });
        }
    }
    @org.springframework.context.annotation.Configuration
    static class App {
        @Bean CatalogRepository catalog(){return new CatalogRepository(ds);}
    }
    @Test void actualBootContextRunsBoundRepository(){
        try(var ctx=new SpringApplicationBuilder(App.class).web(WebApplicationType.NONE).properties("spring.main.banner-mode=off").run()){
            assertEquals(List.of(3L,4L,5L),ids(ctx.getBean(CatalogRepository.class).search(criteria())));
        }
    }
    public static class SearchTool {
        final GroundedSearch search;
        SearchTool(GroundedSearch search){this.search=search;}
        @Tool(name="searchCatalog",description="Read current authorized catalog")
        @dev.langchain4j.agent.tool.Tool("Read current authorized catalog")
        public String searchCatalog(){
            return search.retrieve().stream().map(h->h.id()+":"+h.priceCents()).toList().toString();
        }
    }
    record ToolAware(ChatModel delegate) implements ChatModel{
        @Override public ToolCallingChatOptions getOptions(){return ToolCallingChatOptions.builder().build();}
        @Override public ChatResponse call(Prompt p){return delegate.call(p);}
    }
    static ChatResponse text(String answer){return new ChatResponse(List.of(new Generation(new AssistantMessage(answer))));}
    static ChatResponse toolCall(){
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("search1","function","searchCatalog","{}"))).build())));
    }
    public record Selected(List<Long> ids){}
    @Test void actualSpringAiToolAndVerifiedIds(){
        var turn=new GroundedSearch(()->repo.search(criteria()));var calls=new AtomicInteger();
        ChatModel model=p->{
            if(calls.incrementAndGet()==1)return toolCall();
            assertTrue(p.getInstructions().stream().filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast).flatMap(m->m.getResponses().stream())
                .anyMatch(r->r.id().equals("search1")&&r.responseData().contains("3:23000")&&!r.responseData().contains("6:100")));
            return text("{\"ids\":[3,4]}");
        };
        var client=ChatClient.builder(new ToolAware(model)).defaultTools(new SearchTool(turn)).defaultAdvisors(
            ToolCallingAdvisor.builder().toolCallingManager(ToolCallingManager.builder().resolutionFallbackEnabled(false).maxTotalToolCalls(2).build()).build()).build();
        var proposed=client.prompt("fixture").call().entity(Selected.class);
        assertEquals(List.of(3L,4L),ids(turn.select(proposed.ids())));assertEquals(2,calls.get());
        assertTrue(turn.select(List.of(6L)).isEmpty());
    }
    public interface Assistant {String select(String input);}
    @Test void actualLangChain4jToolResultCannotAuthorizeInventedCandidate(){
        var turn=new GroundedSearch(()->repo.search(criteria()));var calls=new AtomicInteger();
        var model=new dev.langchain4j.model.chat.ChatModel(){
            @Override public dev.langchain4j.model.chat.response.ChatResponse doChat(dev.langchain4j.model.chat.request.ChatRequest request){
                if(calls.incrementAndGet()==1)return dev.langchain4j.model.chat.response.ChatResponse.builder().aiMessage(AiMessage.from(
                    ToolExecutionRequest.builder().id("search1").name("searchCatalog").arguments("{}").build())).build();
                assertTrue(request.messages().stream().filter(ToolExecutionResultMessage.class::isInstance).anyMatch(m->m.toString().contains("3:23000")));
                return dev.langchain4j.model.chat.response.ChatResponse.builder().aiMessage(AiMessage.from("6")).build();
            }
        };
        var assistant=AiServices.builder(Assistant.class).chatModel(model).tools(new SearchTool(turn)).build();
        assertEquals("6",assistant.select("fixture"));assertEquals(2,calls.get());
        assertTrue(turn.select(List.of(6L)).isEmpty());assertEquals(List.of(3L),ids(turn.select(List.of(3L))));
    }
    @Test void actualRetrieverSpansContainOnlyApprovedEvidenceAndExportToPhoenixWhenConfigured()throws Exception{
        var exporter=InMemorySpanExporter.create();
        var builder=SdkTracerProvider.builder()
                .setResource(Resource.create(Attributes.of(AttributeKey.stringKey("openinference.project.name"),"education-vs")))
                .addSpanProcessor(SimpleSpanProcessor.create(exporter));
        String endpoint=System.getenv("VS_PHOENIX_ENDPOINT");
        if(endpoint!=null&&!endpoint.isBlank())builder.addSpanProcessor(SimpleSpanProcessor.create(
            OtlpHttpSpanExporter.builder().setEndpoint(endpoint).build()));
        try(var provider=builder.build()){
            var tracer=provider.get("vs");
            Span agent=tracer.spanBuilder("vs.agent").startSpan();agent.setAttribute("openinference.span.kind","AGENT");
            try(Scope a=agent.makeCurrent()){
                Span tool=tracer.spanBuilder("vs.tool").startSpan();tool.setAttribute("openinference.span.kind","TOOL");
                try(Scope t=tool.makeCurrent()){
                    Span retrieval=tracer.spanBuilder("vs.retrieve").startSpan();retrieval.setAttribute("openinference.span.kind","RETRIEVER");
                    try{
                        var rows=repo.search(criteria());assertEquals(List.of(3L,4L,5L),ids(rows));
                        retrieval.setAttribute("vs.result_count",rows.size());
                        for(int i=0;i<rows.size();i++){
                            var h=rows.get(i);String prefix="retrieval.documents."+i+".document.";
                            retrieval.setAttribute(prefix+"id",Long.toString(h.id()));
                            retrieval.setAttribute(prefix+"score",1-h.distance());
                            retrieval.setAttribute("vs.distance."+i,h.distance());
                        }
                        retrieval.setStatus(StatusCode.OK);
                    }finally{retrieval.end();}
                }finally{tool.end();}
            }finally{agent.end();}
            var spans=exporter.getFinishedSpanItems();
            assertEquals(3,spans.size());assertEquals(1,spans.stream().map(s->s.getTraceId()).distinct().count());
            var read=spans.stream().filter(s->s.getName().equals("vs.retrieve")).findFirst().orElseThrow();
            var tool=spans.stream().filter(s->s.getName().equals("vs.tool")).findFirst().orElseThrow();
            assertEquals(tool.getSpanId(),read.getParentSpanId());assertEquals(agent.getSpanContext().getSpanId(),tool.getParentSpanId());
            assertEquals(11,read.getAttributes().size());
            assertEquals("3",read.getAttributes().get(AttributeKey.stringKey("retrieval.documents.0.document.id")));
            if(endpoint!=null&&!endpoint.isBlank()){
                assertTrue(provider.forceFlush().join(10,TimeUnit.SECONDS).isSuccess());
                Files.writeString(Path.of("target/phoenix-trace-id.txt"),read.getTraceId());
            }
        }
    }
}
