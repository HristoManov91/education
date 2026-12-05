package bg.hristomanov.education.afp;

import java.util.*;
import static bg.hristomanov.education.afp.MealWorkflow.Actor;

/** Call remember/forget only from explicit authenticated user action, never model tools. */
public final class PreferenceStore {
    private final Set<String> known;
    private final Map<Actor,Set<String>> store=new HashMap<>();
    public PreferenceStore(Set<String> known){this.known=Set.copyOf(known);}
    public synchronized void remember(Actor actor,String id){
        Objects.requireNonNull(actor);
        if(!known.contains(id)) throw new IllegalArgumentException("Unknown restaurant");
        store.computeIfAbsent(actor,k->new TreeSet<>()).add(id);
    }
    public synchronized void forget(Actor actor,String id){
        Objects.requireNonNull(actor);
        var values=store.get(actor);if(values!=null) values.remove(id);
    }
    public synchronized List<String> favorites(Actor actor){
        return store.getOrDefault(Objects.requireNonNull(actor),Set.of()).stream().sorted().toList();
    }
}
