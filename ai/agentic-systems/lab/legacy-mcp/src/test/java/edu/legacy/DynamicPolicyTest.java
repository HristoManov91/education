package edu.legacy;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DynamicPolicyTest {
    DynamicPolicy policy()throws Exception{
        try(var in=getClass().getResourceAsStream("/graphql/clinic.graphqls")){
            return new DynamicPolicy(new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8));
        }
    }
    @Test void exactAllowedQueryAndIndependentSyntaxAndPolicyDenials()throws Exception{
        var p=policy();assertNotNull(p.admit("{owners{id zone}}"));assertNotNull(p.admit("{owner(id:\"a\"){name}}"));
        for(String bad:List.of("mutation {addPet(ownerId:\"a\",name:\"x\",birthDate:\"2024-01-01\")}",
            "{owners{unknown}}","{__schema{types{name}}}","{owners{...X}} fragment X on Owner {id}",
            "query A{owners{id}} query B{owners{name}}","{a:owners{id} b:owners{id}}",
            "{owners{id name zone} owners{id name zone} owners{id name zone}}",
            "{owners(id:1){id}}","{owners{id @skip(if:true)}}","{owner{id}}","{owners{id{foo}}}","{owners{"))
            assertThrows(IllegalArgumentException.class,()->p.admit(bad),bad);
    }
    @Test void largeSyntheticCorpusRetrievesExpectedCoordinateWithinBudget(){
        List<DynamicPolicy.Entry> entries=new ArrayList<>();
        for(int i=0;i<274;i++)entries.add(new DynamicPolicy.Entry("Query.synthetic"+i,"unrelated catalog data "+i));
        entries.add(new DynamicPolicy.Entry("Owner.zone","dog walking area"));
        entries.add(new DynamicPolicy.Entry("Owner.name","registered owner name"));
        assertEquals(List.of("Owner.zone"),DynamicPolicy.search(entries,"dog walking area",3));
        assertEquals(List.of("Owner.name"),DynamicPolicy.search(entries,"owner name",3));
        assertEquals(List.of(),DynamicPolicy.search(entries,"unmatched",3));
        assertThrows(IllegalArgumentException.class,()->DynamicPolicy.search(entries,"dog",100));
    }
}
