package bg.hristomanov.education.aig;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ToolEconomicsTest {
    static Set<Integer> all(){return IntStream.rangeClosed(1,24).boxed().collect(Collectors.toSet());}
    @Test void exactSameResultsWith25Vs2ActualInvocations(){
        var serial=ToolEconomics.serial(all());var batch=ToolEconomics.batched(all());
        assertEquals(24,serial.items().size());assertEquals(serial.items(),batch.items());
        assertEquals(25,serial.calls());assertEquals(2,batch.calls());
        assertEquals(41,serial.schemaBytes());assertEquals(60,batch.schemaBytes());
        assertEquals(8,batch.items().stream().filter(p->p.status().equals("ready")).count());
    }
    @Test void batchCannotSmuggleUnauthorizedItem(){
        var tools=new ToolEconomics();
        assertThrows(SecurityException.class,()->tools.batch(List.of(1,2),Set.of(1)));
        assertThrows(SecurityException.class,()->tools.detail(2,Set.of(1)));assertEquals(0,tools.calls());
    }
    @Test void emptyDuplicateAndOversizedBatchesDenied(){
        var tools=new ToolEconomics();
        for(var ids:List.of(List.<Integer>of(),List.of(1,1),IntStream.rangeClosed(1,25).boxed().toList()))
            assertThrows(SecurityException.class,()->tools.batch(ids,all()));
        assertEquals(0,tools.calls());
    }
    @Test void discoveryRespectsScopeAndDoesNotInventResults(){
        var result=ToolEconomics.batched(Set.of(2,7));
        assertEquals(List.of(2,7),result.items().stream().map(ToolEconomics.PullRequest::id).toList());
        assertEquals(2,result.calls());assertEquals(1,ToolEconomics.batched(Set.of()).calls());
    }
}
