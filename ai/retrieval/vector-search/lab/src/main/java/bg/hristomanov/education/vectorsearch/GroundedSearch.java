package bg.hristomanov.education.vectorsearch;

import java.util.*;
import java.util.function.Supplier;
import static bg.hristomanov.education.vectorsearch.CatalogRepository.Hit;

/** One instance per authorized turn. No writes or model-supplied scope. */
public final class GroundedSearch {
    private final Supplier<List<Hit>> retrieval;
    private List<Hit> evidence;
    public GroundedSearch(Supplier<List<Hit>> retrieval){this.retrieval=Objects.requireNonNull(retrieval);}
    public synchronized List<Hit> retrieve(){
        // Remove previous evidence before retry; failed retrieval cannot reuse an old result.
        evidence=null;var rows=List.copyOf(retrieval.get());
        if(rows.stream().map(Hit::id).distinct().count()!=rows.size())throw new IllegalStateException("Duplicate evidence");
        evidence=rows;return rows;
    }
    public synchronized List<Hit> select(List<Long> ids){
        if(evidence==null||ids==null||ids.isEmpty()||ids.size()>evidence.size()||new HashSet<>(ids).size()!=ids.size())
            return List.of();
        var rows=new ArrayList<Hit>();
        for(Long id:ids){
            if(id==null)return List.of();
            var hit=evidence.stream().filter(h->h.id()==id).findFirst();
            if(hit.isEmpty())return List.of();
            rows.add(hit.get());
        }
        return List.copyOf(rows);
    }
}
