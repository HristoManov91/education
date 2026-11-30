package bg.hristomanov.education.springaudit;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * An explicitly owned, single-threaded operation/request memo.
 * Never a singleton, shared transaction cache or authorization boundary.
 * Null results are cached, loader failures are not.
 */
public final class OperationMemo<K, V> {
    private final Map<K, V> values = new HashMap<>();

    public V get(K key, Function<? super K, ? extends V> loader) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(loader, "loader");
        if (values.containsKey(key)) return values.get(key);
        V loaded = loader.apply(key);
        values.put(key, loaded);
        return loaded;
    }

    public void invalidate(K key) { values.remove(Objects.requireNonNull(key)); }
}
