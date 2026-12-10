package edu.embeddedai.nucleo;
import ai.redouble.nucleo.harness.*;
import ai.redouble.nucleo.harness.errors.InvalidInputException;
import ai.redouble.nucleo.harness.errors.LLMReadableCheckedException;
import ai.redouble.nucleo.tools.*;
import org.junit.jupiter.api.*;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class NucleoSmokeTest {
    private static final JobDispatcher DISPATCHER = JobDispatcher.getInstance();
    @BeforeAll static void start(){DISPATCHER.start();}
    @AfterAll static void stop(){DISPATCHER.shutdown(3000);}
    public record Input(int item){}
    public record Result(int item,String status,boolean virtual,String user,String workflow,String parent,Long step){}
    private static final Map<Integer,String> FIXTURE=Map.of(17,"WARN",23,"INFO");

    @ToolName("incident_status_fixture")
    @ToolDescription(value="Read one fixed synthetic incident status",readOnly=true)
    public static final class StatusTool extends AbstractTool<Input,Result>{
        final AtomicInteger reads=new AtomicInteger();
        public StatusTool(Identifiable parent){super(parent);}
        @Override public JobRequirements getRequirements(){
            var r=new JobRequirements();
            r.setReadOnly(true);
            r.setRequiresTransaction(false);
            return r;
        }
        @Override public Result execute(JobResources resources, JobContext<Result> context) throws LLMReadableCheckedException {
            int id=getInput()==null?0:getInput().item();
            if(!FIXTURE.containsKey(id))throw new InvalidInputException("item","<fixture>","choose 17 or 23");
            reads.incrementAndGet();
            Object step=context.getMetadata(AbstractOrchestrator.META_ITERATION);
            return new Result(id,FIXTURE.get(id),Thread.currentThread().isVirtual(),context.getUserId(),context.getWorkflowId(),context.getParentJobId(),step instanceof Number n?n.longValue():null);
        }
    }

    @ToolName("incident_pair_fixture")
    @ToolDescription(value="Read two fixed incidents in application-selected order",readOnly=true)
    public static final class PairDoer extends AbstractDoer<Input,List<Result>>{
        public PairDoer(Identifiable parent){super(parent);}
        @Override public List<Result> execute(JobContext<List<Result>> context) throws LLMReadableCheckedException{
            try {
                var one=new StatusTool(this);one.setInput(new Input(17));
                var first=submitInStep(one).get(5,TimeUnit.SECONDS);
                var two=new StatusTool(this);two.setInput(new Input(23));
                var second=submitInStep(two).get(5,TimeUnit.SECONDS);
                return List.of(first,second);
            } catch(Exception e){throw LLMReadableCheckedException.unwrap(e);}
        }
    }
    @Test void testDirectReadUsesActualVirtualThread() throws Exception{
        var workflow=Job.workflow("fixture-operator","incident");
        var tool=new StatusTool(workflow);tool.setInput(new Input(17));
        assertFalse(tool.getRequirements().requiresResources());
        var r=DISPATCHER.submit(tool).get(10,TimeUnit.SECONDS);
        assertEquals(17,r.item());
        assertEquals("WARN",r.status());
        assertTrue(r.virtual());
        assertEquals("fixture-operator",r.user());
        assertEquals(workflow.getWorkflowId(),r.workflow());
        assertEquals(1,tool.reads.get());
    }
    @Test void testDoerOwnsStepsAndChildLineage() throws Exception{
        var workflow=Job.workflow("fixture-operator","pair");
        var d=new PairDoer(workflow);d.setInput(new Input(17));
        assertNull(d.getRequirements());
        var rows=DISPATCHER.submit(d).get(15,TimeUnit.SECONDS);
        assertEquals(List.of(17,23),rows.stream().map(Result::item).toList());
        assertEquals(List.of("WARN","INFO"),rows.stream().map(Result::status).toList());
        assertEquals(List.of(1L,2L),rows.stream().map(Result::step).toList());
        for(var row:rows){
            assertTrue(row.virtual());
            assertEquals(workflow.getWorkflowId(),row.workflow());
            assertEquals(d.getId(),row.parent());
            assertEquals("fixture-operator",row.user());
        }
    }
    @Test void testTypedInvalidInputDoesNotRead() throws Exception {
        var tool=new StatusTool(Job.workflow("fixture-operator","invalid"));tool.setInput(new Input(99));
        var error=assertThrows(ExecutionException.class,()->DISPATCHER.submit(tool).get(10,TimeUnit.SECONDS));
        Throwable cause=error;
        while(cause!=null&&!(cause instanceof InvalidInputException))cause=cause.getCause();
        assertNotNull(cause);
        assertEquals("item",((InvalidInputException)cause).getParameterName());
        assertEquals(0,tool.reads.get());
    }
}
