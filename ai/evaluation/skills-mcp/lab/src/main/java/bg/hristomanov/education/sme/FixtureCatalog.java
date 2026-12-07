package bg.hristomanov.education.sme;

import java.util.*;
import static bg.hristomanov.education.sme.ReferenceVersions.*;

public final class FixtureCatalog {
    private static final List<String> VERSIONS=parse(resource("/fixtures/maven-metadata.xml"));
    private static final Set<String> STABLE=Set.of("StableApi");
    private static final Set<String> PREVIEW=Set.of("StableApi","PreviewApi");
    private static final Map<String,Set<String>> METHODS=Map.of("StableApi",Set.of("read()"),"PreviewApi",Set.of("render()"));
    public static String lookup(String symbol,String channel,String member){
        if(symbol==null||member==null||!symbol.matches("[A-Za-z][A-Za-z0-9]{0,40}")||!member.matches("[A-Za-z][A-Za-z0-9]{0,40}\\(\\)"))
            throw new IllegalArgumentException("Invalid fixture request");
        String canonical=METHODS.keySet().stream().filter(k->k.equalsIgnoreCase(symbol)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown symbol"));
        String version=latest(VERSIONS,Channel.valueOf(channel));
        boolean available=(release(version)?STABLE:PREVIEW).contains(canonical)&&METHODS.get(canonical).contains(member);
        return "edu.fixture:docs:"+version+"|"+canonical+"|"+member+"|"+(available?"PRESENT":"ABSENT");
    }
    public static String listSymbols(String filter){
        if(filter==null||filter.length()>40)throw new IllegalArgumentException("Invalid filter");
        // Deliberately padded list models schema/payload bloat, not model token usage.
        var symbols=new ArrayList<>(List.of("StableApi","PreviewApi"));
        for(int i=0;i<200;i++)symbols.add("UnrelatedFixtureClass"+i);
        return symbols.stream().filter(v->v.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))).sorted().reduce((a,b)->a+"\n"+b).orElse("");
    }
}
