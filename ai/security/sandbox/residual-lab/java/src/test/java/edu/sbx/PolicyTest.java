package edu.sbx;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static edu.sbx.Admission.*;
import static org.junit.jupiter.api.Assertions.*;

class PolicyTest {
    static final String REV="fixture-reviewed-policy-v1";
    static Map<Layer,Strength> minimum() {
        var map=new EnumMap<Layer,Strength>(Layer.class);
        for(Layer l:Layer.values())map.put(l,Strength.SOFTWARE);
        map.put(Layer.COMPUTE,Strength.KERNEL);
        return map;
    }
    static Map<Layer,Observation> evidence() {
        var map=new EnumMap<Layer,Observation>(Layer.class);
        for(Layer l:Layer.values())map.put(l,new Observation(Strength.STRUCTURAL,"synthetic-observation-"+l,true));
        return map;
    }
    static Policy policy(Set<Capability> grant){return new Policy(REV,grant,minimum());}
    static RuntimeEvidence ready(){return new RuntimeEvidence(REV,true,evidence());}

    @Test void allEightCapabilityCombinationsAreClassifiedAndAdmittedOnlyWhenAllowed(){
        Capability[] caps=Capability.values();
        int dispatched=0;
        for(int mask=0;mask<8;mask++){
            Set<Capability> grants=EnumSet.noneOf(Capability.class);
            for(int i=0;i<caps.length;i++)if((mask&(1<<i))!=0)grants.add(caps[i]);
            assertEquals(mask==7,riskyCombination(grants));
            AtomicInteger effects=new AtomicInteger();
            assertEquals(mask==7?Result.DENIED_TRIAD:Result.DISPATCHED,
                dispatch(policy(grants),ready(),grants,effects::incrementAndGet));
            assertEquals(mask==7?0:1,effects.get());
            dispatched+=effects.get();
        }
        assertEquals(7,dispatched);
    }
    @Test void fullGrantNotNarrowRequestDeterminesTriadAndNoPrivilegeExpansion(){
        AtomicInteger effects=new AtomicInteger();
        assertEquals(Result.DENIED_TRIAD,dispatch(policy(EnumSet.allOf(Capability.class)),ready(),
            Set.of(Capability.UNTRUSTED_CONTENT),effects::incrementAndGet));
        assertEquals(Result.DENIED_CAPABILITY,dispatch(policy(Set.of(Capability.UNTRUSTED_CONTENT)),ready(),
            Set.of(Capability.EXTERNAL_ACTION),effects::incrementAndGet));
        assertEquals(0,effects.get());
    }
    @Test void missingLayerOrNonIndependentEvidenceCannotPass(){
        var evidence=evidence();evidence.remove(Layer.AUDIT);
        AtomicInteger effects=new AtomicInteger();var p=policy(Set.of());
        assertEquals(Result.DENIED_EVIDENCE,dispatch(p,new RuntimeEvidence(REV,true,evidence),Set.of(),effects::incrementAndGet));
        evidence.put(Layer.AUDIT,new Observation(Strength.STRUCTURAL,"agent-self-report",false));
        assertEquals(Result.DENIED_EVIDENCE,dispatch(p,new RuntimeEvidence(REV,true,evidence),Set.of(),effects::incrementAndGet));
        assertEquals(0,effects.get());
        var incomplete=minimum();incomplete.remove(Layer.NETWORK);
        assertThrows(IllegalArgumentException.class,()->new Policy(REV,Set.of(),incomplete));
    }
    @Test void strongOtherLayersNeverAverageAwayWeakNetworkOrCompute(){
        for(Layer layer:List.of(Layer.NETWORK,Layer.COMPUTE)){
            var observations=evidence();observations.put(layer,new Observation(Strength.COOPERATIVE,"synthetic-weak",true));
            AtomicInteger effects=new AtomicInteger();
            assertEquals(Result.DENIED_EVIDENCE,dispatch(policy(Set.of()),new RuntimeEvidence(REV,true,observations),
                Set.of(),effects::incrementAndGet));
            assertEquals(0,effects.get());
        }
    }
    @Test void unavailableSandboxOrChangedRevisionNeverDispatches(){
        AtomicInteger effects=new AtomicInteger();var p=policy(Set.of());
        assertEquals(Result.DENIED_RUNTIME,dispatch(p,new RuntimeEvidence(REV,false,evidence()),Set.of(),effects::incrementAndGet));
        assertEquals(Result.DENIED_REVISION,dispatch(p,new RuntimeEvidence("different-revision",true,evidence()),Set.of(),effects::incrementAndGet));
        assertEquals(0,effects.get());
        assertEquals(Result.DISPATCHED,dispatch(p,ready(),Set.of(),effects::incrementAndGet));assertEquals(1,effects.get());
    }
    @Test void trustedPolicyAndEvidenceAreImmutableSnapshots(){
        Set<Capability> capabilities=EnumSet.of(Capability.UNTRUSTED_CONTENT);
        var minimum=minimum();var evidence=evidence();
        Policy p=new Policy(REV,capabilities,minimum);
        RuntimeEvidence observed=new RuntimeEvidence(REV,true,evidence);
        capabilities.add(Capability.EXTERNAL_ACTION);minimum.clear();evidence.clear();
        assertEquals(7,p.minimum().size());assertEquals(7,observed.observations().size());
        assertEquals(Set.of(Capability.UNTRUSTED_CONTENT),p.granted());
        assertThrows(UnsupportedOperationException.class,()->p.granted().add(Capability.PRIVATE_DATA));
        assertThrows(UnsupportedOperationException.class,()->p.minimum().clear());
        assertThrows(UnsupportedOperationException.class,()->observed.observations().clear());
    }
}
