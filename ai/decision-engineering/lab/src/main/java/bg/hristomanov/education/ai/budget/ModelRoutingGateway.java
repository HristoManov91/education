package bg.hristomanov.education.ai.budget;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import static bg.hristomanov.education.ai.budget.BudgetLedger.*;
import static bg.hristomanov.education.ai.budget.TokenPrice.Usage;

/** Admission and routing only; no real inference, network calls or provider credentials. */
public final class ModelRoutingGateway {
    public enum Complexity { SIMPLE, COMPLEX }
    public enum Classification { PUBLIC, INTERNAL, RESTRICTED }
    public enum Region { EU, OTHER, UNKNOWN }

    public record Model(String endpoint, String provider, Region region, boolean zeroRetention,
                        Set<Complexity> validatedFor, TokenPrice price) {
        public Model {
            requireText(endpoint);
            requireText(provider);
            Objects.requireNonNull(region);
            validatedFor = Set.copyOf(validatedFor);
            Objects.requireNonNull(price);
        }
    }

    /** Trusted task contract, not model-generated authorization or client-selected budget identity. */
    public record Task(String id, Subject subject, Complexity complexity,
                       Classification classification, Usage cap) {
        public Task {
            requireText(id);
            if (id.contains("/")) throw new IllegalArgumentException("Task ID contains slash");
            Objects.requireNonNull(subject);
            Objects.requireNonNull(complexity);
            Objects.requireNonNull(classification);
            Objects.requireNonNull(cap);
        }
    }

    public record Admission(String reservationId, Model model, long reservedMicros, int attempt) {}
    private record Quote(Model model, long cost, long reserveCost) {}
    private record History(Task task, Admission last) {}

    private final BudgetLedger ledger;
    private final List<Model> catalog;
    private final Set<String> allowedEndpoints;
    private final int maximumAttempts;
    private final Map<String, History> history = new HashMap<>();

    public ModelRoutingGateway(BudgetLedger ledger, List<Model> catalog,
                               Set<String> allowedEndpoints, int maximumAttempts) {
        this.ledger = Objects.requireNonNull(ledger);
        this.catalog = List.copyOf(catalog);
        this.allowedEndpoints = Set.copyOf(allowedEndpoints);
        if (maximumAttempts < 1) throw new IllegalArgumentException("Invalid attempt limit");
        this.maximumAttempts = maximumAttempts;
        Set<String> seen = new HashSet<>();
        for (Model model : this.catalog) {
            if (!seen.add(model.endpoint())) throw new IllegalArgumentException("Duplicate endpoint");
        }
    }

    public synchronized Optional<Admission> admit(Task task) {
        return admit(task, model -> {
            long cost = model.price().quote(task.cap());
            return Optional.of(new Quote(model, cost, cost));
        });
    }

    /** Trusted per-endpoint normalized estimates and tariffs; never assume predicted cache hits. */
    public synchronized Optional<Admission> admitCacheAware(Task task, Map<String, CacheTokenPrice.Plan> plans) {
        Map<String, CacheTokenPrice.Plan> snapshot = Map.copyOf(plans);
        return admit(task, model -> Optional.ofNullable(snapshot.get(model.endpoint()))
                .map(plan -> new Quote(model, plan.expectedCost(task.cap()), plan.reserveCost(task.cap()))));
    }

    private Optional<Admission> admit(Task task, Function<Model, Optional<Quote>> quoteForModel) {
        Objects.requireNonNull(task);
        History previous = history.get(task.id());
        int attempt = 1;
        if (previous != null) {
            if (!previous.task().equals(task)) throw new IllegalArgumentException("Task contract changed");
            State state = ledger.state(previous.last().reservationId());
            if (state != State.SETTLED && state != State.RELEASED) {
                throw new IllegalStateException("Previous attempt not reconciled");
            }
            if (previous.last().attempt() >= maximumAttempts) return Optional.empty();
            attempt = previous.last().attempt() + 1;
        }

        List<Quote> quotes = catalog.stream()
                .filter(model -> eligible(model, task))
                .flatMap(model -> quoteForModel.apply(model).stream())
                .sorted(Comparator.comparingLong(Quote::cost)
                        .thenComparing(quote -> quote.model().endpoint()))
                .toList();
        String id = task.id() + "/" + attempt;
        for (Quote quote : quotes) {
            if (ledger.reserve(id, task.subject(), quote.reserveCost())) {
                Admission admission = new Admission(id, quote.model(), quote.reserveCost(), attempt);
                history.put(task.id(), new History(task, admission));
                return Optional.of(admission);
            }
        }
        return Optional.empty();
    }

    private boolean eligible(Model model, Task task) {
        if (task.classification() == Classification.RESTRICTED) return false;
        if (!allowedEndpoints.contains(model.endpoint())
                || !model.validatedFor().contains(task.complexity())) return false;
        return task.classification() == Classification.PUBLIC
                || (model.region() == Region.EU && model.zeroRetention());
    }
}
