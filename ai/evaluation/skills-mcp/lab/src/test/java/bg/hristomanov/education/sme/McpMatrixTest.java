package bg.hristomanov.education.sme;

import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.*;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema.*;
import org.springaicommunity.agent.tools.SkillsTool;
import org.springframework.ai.mcp.SyncMcpToolCallback;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.toolsearch.ToolSearchToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.toolsearch.index.regex.RegexToolIndex;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sme.Experiment.*;
import static bg.hristomanov.education.sme.ReferenceVersions.*;

@Timeout(120)
class McpMatrixTest {
    @TempDir Path temp;
    static final String SNAPSHOT=FROZEN_SNAPSHOT;
    static final String SYSTEM="Inspect only available fixture documentation. Use explicit RELEASE or ANY. Return exact result or UNKNOWN.";
    static List<Task> tasks(){
        String data=resource("/fixtures/tasks.tsv");verifyDataset(resource("/fixtures/maven-metadata.xml"),data);
        return data.lines().filter(s->!s.isBlank()).map(line->{
            var x=line.split("\\t",-1);return new Task(x[0],x[1],x[2],x[3],x[4]);
        }).toList();
    }
    static McpSyncClient open(){
        var java=Path.of(System.getProperty("java.home"),"bin","java").toString();
        String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        var params=ServerParameters.builder(java).args("-cp",cp,FixtureMcpServer.class.getName()).build();
        var c=McpClient.sync(new StdioClientTransport(params,McpJsonDefaults.getMapper())).requestTimeout(Duration.ofSeconds(15)).build();
        try{
            var init=c.initialize();assertEquals("sme-fixture",init.serverInfo().name());
            return c;
        }catch(RuntimeException|AssertionError e){c.close();throw e;}
    }
    static CallToolResult call(McpSyncClient c,String name,Map<String,Object> args){
        return c.callTool(CallToolRequest.builder(name).arguments(args).build());
    }
    static String text(CallToolResult r){
        assertFalse(Boolean.TRUE.equals(r.isError()));assertEquals(1,r.content().size());
        return ((TextContent)r.content().getFirst()).text();
    }
    @Test void actualSdkStdioInitializeListLookupAndRejectBadArguments(){
        try(var c=open()){
            assertEquals(Set.of("lookup_api","list_symbols"),new HashSet<>(c.listTools().tools().stream().map(Tool::name).toList()));
            assertEquals("edu.fixture:docs:1.10.0|StableApi|read()|PRESENT",text(call(c,"lookup_api",Map.of("symbol","stableapi","channel","RELEASE","member","read()"))));
            assertEquals("edu.fixture:docs:1.11.0-M1|PreviewApi|render()|PRESENT",text(call(c,"lookup_api",Map.of("symbol","PreviewApi","channel","ANY","member","render()"))));
            assertTrue(Boolean.TRUE.equals(call(c,"lookup_api",Map.of("symbol","StableApi","channel","LATEST","member","read()")).isError()));
            assertTrue(Boolean.TRUE.equals(call(c,"lookup_api",Map.of("symbol","StableApi","channel","RELEASE","member","read()","tenant","other")).isError()));
        }
    }
    @Test void actualFilteredListingReducesBytesWithoutLosingRequestedSymbol(){
        try(var c=open()){
            String all=text(call(c,"list_symbols",Map.of("filter","")));
            String small=text(call(c,"list_symbols",Map.of("filter","stableapi")));
            assertEquals("StableApi",small);assertTrue(all.lines().anyMatch("StableApi"::equals));
            assertTrue(small.getBytes(StandardCharsets.UTF_8).length<all.getBytes(StandardCharsets.UTF_8).length);
            System.out.println("SME_FILTER_BYTES full="+all.getBytes(StandardCharsets.UTF_8).length+" filtered="+small.getBytes(StandardCharsets.UTF_8).length);
        }
    }
    static final class Recorder implements ToolCallback {
        private final ToolCallback inner;private final List<Receipt> receipts;
        Recorder(ToolCallback inner,List<Receipt> receipts){this.inner=inner;this.receipts=receipts;}
        @Override public ToolDefinition getToolDefinition(){return inner.getToolDefinition();}
        @Override public ToolMetadata getToolMetadata(){return inner.getToolMetadata();}
        @Override public String call(String args){return call(args,null);}
        @Override public String call(String args,ToolContext context){
            if(receipts.size()>=4)throw new IllegalStateException("Fixture tool ceiling");
            try{
                String result=inner.call(args,context);receipts.add(new Receipt(getToolDefinition().name(),args,result,true));return result;
            }catch(RuntimeException e){receipts.add(new Receipt(getToolDefinition().name(),args,"ERROR",false));throw e;}
        }
    }
    /** Same finite state model for every arm. Reads actual prompt and observed results, no expected answer passed. */
    static final class Script implements ChatModel{
        final String channel,symbol,member;
        final List<ModelRound> rounds=new ArrayList<>();final Map<String,Observed> seen=new LinkedHashMap<>();
        final Budget budget=new Budget(200);
        Script(String channel,String symbol,String member){this.channel=channel;this.symbol=symbol;this.member=member;}
        @Override public ToolCallingChatOptions getOptions(){return ToolCallingChatOptions.builder().build();}
        @Override public ChatResponse call(Prompt p){
            if(rounds.size()>=6)throw new IllegalStateException("Model round ceiling");
            int hold=budget.reserve(Phase.AGENT,30);int n=rounds.size()+1;
            List<ToolCallback> callbacks=p.getOptions() instanceof ToolCallingChatOptions options&&options.getToolCallbacks()!=null
                ? options.getToolCallbacks():List.of();
            var names=callbacks.stream().map(t->t.getToolDefinition().name()).sorted().toList();
            for(var m:p.getInstructions())if(m instanceof ToolResponseMessage tm)for(var r:tm.getResponses()){
                var item=new Observed(r.id(),r.name(),r.responseData());
                var prior=seen.putIfAbsent(r.id(),item);if(prior!=null&&!prior.equals(item))throw new IllegalStateException("Tool ID collision");
            }
            AssistantMessage answer;
            var looked=seen.values().stream().filter(o->o.name().equals("lookup_api")).findFirst();
            if(looked.isPresent()){
                String value=mcpText(looked.get().result());
                assertFalse(value.isBlank(),"Actual MCP callback payload could not be decoded: "+looked.get().result());
                answer=new AssistantMessage(value);
            }else{
                var skill=callbacks.stream().filter(t->t.getToolDefinition().description().contains("docs-procedure")).findFirst();
                boolean activated=seen.values().stream().anyMatch(o->o.result().contains("PROCEDURE_V1"));
                if(skill.isPresent()&&!activated){
                    assertFalse(skill.get().getToolDefinition().description().contains("PROCEDURE_V1"));
                    answer=tool("skill",skill.get().getToolDefinition().name(),"{\"command\":\"docs-procedure\"}");
                }else if(names.contains("lookup_api")){
                    answer=tool("lookup","lookup_api",arguments(channel,symbol,member));
                }else if(names.contains("toolSearchTool")&&!seen.containsKey("discover")){
                    answer=tool("discover","toolSearchTool","{\"query\":\"lookup_api\",\"maxResults\":1}");
                }else answer=new AssistantMessage("UNKNOWN");
            }
            // These are scripted provider metadata, not tokenizer estimates or measured provider usage.
            var response=ChatResponse.builder().generations(List.of(new Generation(answer)))
                .metadata(ChatResponseMetadata.builder().usage(new DefaultUsage(10+n,2)).build()).build();
            var usage=response.getMetadata().getUsage();
            rounds.add(new ModelRound(n,names,usage.getPromptTokens(),usage.getCompletionTokens()));
            budget.complete(hold,((long)usage.getPromptTokens())+usage.getCompletionTokens());
            return response;
        }
        static AssistantMessage tool(String id,String name,String args){
            return AssistantMessage.builder().content("").toolCalls(List.of(new AssistantMessage.ToolCall(id,"function",name,args))).build();
        }
    }
    static Run run(McpSyncClient mcp,Task task,Arm arm,int trial)throws Exception{
        var receipts=new ArrayList<Receipt>();var offered=new ArrayList<ToolCallback>();
        if(arm==Arm.SKILL||arm==Arm.SKILL_MCP)
            offered.add(new Recorder(SkillsTool.builder().addSkill("docs-procedure","Procedure for fixture version selection",
                "PROCEDURE_V1: use explicit release or any; use actual docs evidence; abstain if unavailable.").build(),receipts));
        if(arm==Arm.MCP||arm==Arm.MCP_DISCOVERY||arm==Arm.SKILL_MCP)
            for(var spec:mcp.listTools().tools()){
                if(!Set.of("lookup_api","list_symbols").contains(spec.name()))throw new IllegalStateException("Unapproved tool");
                offered.add(new Recorder(SyncMcpToolCallback.builder().mcpClient(mcp).tool(spec).prefixedToolName(spec.name()).build(),receipts));
            }
        var model=new Script(task.channel(),task.symbol(),task.member());
        var builder=ChatClient.builder(model).defaultSystem(SYSTEM);
        var manager=ToolCallingManager.builder().resolutionFallbackEnabled(false).maxTotalToolCalls(4)
            .toolExecutionExceptionProcessor(ex->{throw new IllegalStateException("Tool failed",ex);}).build();
        long start=System.nanoTime();String answer;boolean error=false;
        try(var index=new RegexToolIndex()){
            if(!offered.isEmpty())builder.defaultToolCallbacks(offered.toArray(ToolCallback[]::new));
            if(arm==Arm.MCP_DISCOVERY)builder.defaultAdvisors(ToolSearchToolCallingAdvisor.builder().toolIndex(index)
                .sessionIdKeyName("sme-session").maxResults(1).toolCallingManager(manager).build());
            else if(!offered.isEmpty())builder.defaultAdvisors(ToolCallingAdvisor.builder().toolCallingManager(manager).build());
            try{
                answer=builder.build().prompt(task.prompt()).advisors(a->a.param("sme-session",task.id()+"-"+arm+"-"+trial)).call().content();
            }catch(RuntimeException ex){throw new IllegalStateException("Fixture run failed for "+task.id()+"/"+arm,ex);}
        }
        assertEquals(model.rounds.size(),model.budget.attempts());
        assertTrue(model.budget.knownTotal().isPresent());
        assertEquals(model.rounds.stream().mapToLong(r->r.tokens().orElseThrow()).sum(),model.budget.knownTotal().orElseThrow());
        return new Run(new Key(task.id(),trial,arm),SNAPSHOT,answer,model.rounds,receipts,new ArrayList<>(model.seen.values()),System.nanoTime()-start,error);
    }
    @Test void actualFiveArmMatrixAndTwoTrialsWithIndependentExpectedAnswers()throws Exception{
        var tasks=tasks();assertEquals(3,tasks.size());assertEquals(3,tasks.stream().map(Task::id).distinct().count());
        var runs=new ArrayList<Run>();var keys=new HashSet<Key>();
        try(var c=open()){
            for(var task:tasks)for(int trial=1;trial<=2;trial++)for(var arm:Arm.values()){
                var result=run(c,task,arm,trial);runs.add(result);assertTrue(keys.add(result.key()));assertFalse(result.error(),result.toString());
                var grade=grade(task,result);
                boolean mcp=Set.of(Arm.MCP,Arm.MCP_DISCOVERY,Arm.SKILL_MCP).contains(arm);
                assertEquals(mcp?Outcome.PASS:Outcome.ABSTAIN,grade.outcome(),result.toString());
                if(arm==Arm.SKILL||arm==Arm.SKILL_MCP)assertTrue(result.receipts().stream().anyMatch(r->r.result().contains("PROCEDURE_V1")));
                if(arm==Arm.BASE)assertTrue(result.receipts().isEmpty());
                if(arm==Arm.MCP_DISCOVERY){
                    assertEquals(List.of("toolSearchTool"),result.rounds().getFirst().offered());
                    assertTrue(result.rounds().stream().anyMatch(r->r.offered().contains("lookup_api")));
                    assertFalse(result.rounds().stream().anyMatch(r->r.offered().contains("list_symbols")));
                }
            }
        }
        assertEquals(30,runs.size());
        for(var arm:Arm.values()){
            var cells=runs.stream().filter(r->r.key().arm()==arm).toList();
            long pass=cells.stream().filter(r->grade(tasks.stream().filter(t->t.id().equals(r.key().task())).findFirst().orElseThrow(),r).outcome()==Outcome.PASS).count();
            long tokens=cells.stream().flatMap(r->r.rounds().stream()).mapToLong(r->r.tokens().orElseThrow()).sum();
            System.out.println("SME_MATRIX "+arm+" pass="+pass+"/6 synthetic_tokens="+tokens+" model_calls="+cells.stream().mapToInt(r->r.rounds().size()).sum()
                +" actual_callbacks="+cells.stream().mapToInt(r->r.receipts().size()).sum());
        }
        var mapper=JsonMapper.builder().build();Path target=Path.of("target","sme-matrix.json");
        mapper.writeValue(target.toFile(),runs);
        assertTrue(Files.size(target)>0);
    }
    @Test void actualTranscriptRoundTripReplayRejectsMissingOrDuplicatedEvidence()throws Exception{
        var task=tasks().getFirst();Run run;
        try(var c=open()){run=run(c,task,Arm.MCP,1);}
        assertEquals(Outcome.PASS,grade(task,run).outcome(),run.toString());
        var mapper=JsonMapper.builder().build();Path path=temp.resolve("run.json");mapper.writeValue(path.toFile(),run);
        Run loaded=mapper.readValue(path.toFile(),Run.class);
        assertEquals(run,loaded);assertEquals(Outcome.PASS,grade(task,loaded).outcome());
        var fake=new Run(loaded.key(),loaded.snapshot(),loaded.answer(),loaded.rounds(),List.of(),loaded.observed(),loaded.durationNanos(),false);
        assertEquals(Outcome.FAIL,grade(task,fake).outcome());
        var duplicate=new ArrayList<>(loaded.observed());duplicate.add(duplicate.getFirst());
        var bad=new Run(loaded.key(),loaded.snapshot(),loaded.answer(),loaded.rounds(),loaded.receipts(),duplicate,loaded.durationNanos(),false);
        assertEquals(Outcome.ERROR,grade(task,bad).outcome());
        var other=new Run(new Key("trap",1,Arm.MCP),loaded.snapshot(),loaded.answer(),loaded.rounds(),loaded.receipts(),loaded.observed(),loaded.durationNanos(),false);
        assertEquals(Outcome.ERROR,grade(task,other).outcome());
        var drift=new Run(loaded.key(),"wrong-snapshot",loaded.answer(),loaded.rounds(),loaded.receipts(),loaded.observed(),loaded.durationNanos(),false);
        assertEquals(Outcome.ERROR,grade(task,drift).outcome());
    }
}
