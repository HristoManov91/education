package bg.hristomanov.education.cleanai.adapterjdbc;

import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.in.RecipePublisher;
import java.util.Objects;
import java.util.UUID;
import org.springframework.transaction.support.TransactionTemplate;

/** Wire only the publish use case here. Do not wrap image decoding/model inference. */
public final class TransactionalRecipePublisher implements RecipePublisher {
    private final RecipePublisher publisher;
    private final TransactionTemplate transactions;

    public TransactionalRecipePublisher(RecipePublisher publisher, TransactionTemplate transactions) {
        this.publisher = Objects.requireNonNull(publisher);
        this.transactions = Objects.requireNonNull(transactions);
    }

    // tag::publish-transaction[]
    @Override public void publish(UUID id, Recipe reviewed) {
        transactions.executeWithoutResult(status -> publisher.publish(id, reviewed));
    }
    // end::publish-transaction[]
}
