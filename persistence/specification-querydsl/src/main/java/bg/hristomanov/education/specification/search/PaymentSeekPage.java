package bg.hristomanov.education.specification.search;

import bg.hristomanov.education.specification.domain.PaymentEntity;

import java.util.List;

/** Bounded content and optional next boundary; deliberately no total/page number. */
public record PaymentSeekPage(List<PaymentEntity> content, PaymentCursor nextCursor) {
    public PaymentSeekPage {
        content = List.copyOf(content);
    }

    public boolean hasNext() {
        return nextCursor != null;
    }
}
