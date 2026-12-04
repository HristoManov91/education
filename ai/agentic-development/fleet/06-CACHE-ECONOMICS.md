# AE-FLEET-06 · Prompt caching and cache-aware token economics

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 09:40–12:50, 36:22–44:40. Extend [AE-SCALE budget](../../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md) rather than create separate billing platform. Prompt-prefix caching reuses provider computations for eligible identical prefixes; it is not semantic result cache. Fresh input, cache read, cache write and output have different prices/normalization per provider. Cache invalidation can follow model/account/prefix/tools/history changes or TTL expiry; neither discounts nor TTL are universal. Context compaction may reduce future inputs but invalidate prefix cache. Never retain sensitive or stale context solely to preserve savings.

| Synthetic rates USD / million | Warm model | Half-price cold model |
| --- | ---: | ---: |
| Fresh input | 5 | 2.5 |
| Cache read | 0.5 | 0.25 |
| Cache write | 6 | 3 |
| Output | 30 | 15 |
| 100k cached vs fresh + 2k output | 0.11 | 0.28 |
| Conservative reservation (input max rate + output cap) | 0.66 | 0.33 |

Author's $2k and example discounts are case claims; use current provider docs before use. Our tariffs are synthetic. Input buckets are mutually exclusive normalized counts; provider may report nested cached tokens inside total prompt tokens or additional surcharge. Adapter must prevent double counting, incorporate all charges and validate actual invoice. Not an absolute hard limit.

[CacheTokenPrice](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/budget/CacheTokenPrice.java) and [existing routing gateway](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/budget/ModelRoutingGateway.java) retain eligible capability, allowlist, classification and shared budget/retry checks. Trusted cache plans choose expected cost; reserve worst case across fresh/read/write. No plan → skip endpoint, no price guess. Estimate validates scope/endpoint/prefix/expiry, no promised hit. One entry point per workflow; legacy admit still serves original pricing contract; runtime must select correct tariff policy, not let agent bypass. Verified actual settlement remains existing ledger.

<!-- education-snippet: ../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/budget/CacheTokenPrice.java#cache-cap -->
```java
public long worstCase(TokenPrice.Usage cap) {
    long maximumInputRate = Math.max(freshRate, Math.max(readRate, writeRate));
    return ceil(product(maximumInputRate, cap.inputTokens())
            .add(product(outputRate, cap.outputTokens())));
}
```

[8 tests](../../decision-engineering/lab/src/test/java/bg/hristomanov/education/ai/budget/CacheTokenPriceTest.java): exact costs, expiry/scope/version changes, overflow, cheaper expected but sufficient hold, fallback only eligible, restricted/missing plans, shared retries. No actual provider API. For adaptive routing, classify task complexity, quality, latency and cache; escalate only with new approved budget/permission. Automated multi-model orchestration and local models were presented as research/product features; no durable claims about availability or ranking.

## Decision contract
Кога: repeated long contexts and meaningful variable cost. Кога НЕ: sacrificing correctness/segregation for a few cents or assuming cached price guaranteed. Benefit: rational selection; cost: telemetry, normalization, conservative holds. Alternative: single approved model + measured per-accepted-task cost. [Claude prompt caching](https://platform.claude.com/docs/en/build-with-claude/prompt-caching), [OpenAI prompt caching](https://platform.openai.com/docs/guides/prompt-caching); check current terms at use.
