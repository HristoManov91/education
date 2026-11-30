package bg.hristomanov.education.hperf;

import bg.hristomanov.education.springaudit.OperationMemo;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperationMemoTest {
    @Test void sameKeyReusesValueOnlyWithinOwnedScope() {
        var calls = new AtomicInteger();
        var first = new OperationMemo<String,Integer>();
        var next = new OperationMemo<String,Integer>();
        assertThat(first.get("tenant-a:42", k -> calls.incrementAndGet())).isEqualTo(1);
        assertThat(first.get("tenant-a:42", k -> calls.incrementAndGet())).isEqualTo(1);
        assertThat(first.get("tenant-b:42", k -> calls.incrementAndGet())).isEqualTo(2);
        assertThat(next.get("tenant-a:42", k -> calls.incrementAndGet())).isEqualTo(3);
    }

    @Test void nullResultIsCachedButFailureIsNot() {
        var memo = new OperationMemo<String,String>();
        var calls = new AtomicInteger();
        assertThat(memo.get("missing", k -> { calls.incrementAndGet(); return null; })).isNull();
        assertThat(memo.get("missing", k -> { calls.incrementAndGet(); return "unexpected"; })).isNull();
        assertThat(calls.get()).isEqualTo(1);
        assertThatThrownBy(() -> memo.get("failure", k -> { throw new IllegalStateException(); }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(memo.get("failure", k -> "recovered")).isEqualTo("recovered");
    }

    @Test void invalidationIsExplicitAfterWrite() {
        var memo = new OperationMemo<String,String>();
        assertThat(memo.get("k", k -> "old")).isEqualTo("old");
        assertThat(memo.get("k", k -> "new")).isEqualTo("old");
        memo.invalidate("k");
        assertThat(memo.get("k", k -> "new")).isEqualTo("new");
    }
}
