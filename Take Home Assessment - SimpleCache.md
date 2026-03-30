## Code Review

You are reviewing the following code submitted as part of a task to implement an item cache in a highly concurrent application. The anticipated load includes: thousands of reads per second, hundreds of writes per second, tens of concurrent threads.
Your objective is to identify and explain the issues in the implementation that must be addressed before deploying the code to production. Please provide a clear explanation of each issue and its potential impact on production behaviour.

```kotlin
import java.util.concurrent.ConcurrentHashMap

class SimpleCache<K, V> {
    private val cache = ConcurrentHashMap<K, CacheEntry<V>>()
    private val ttlMs = 60000 // 1 minute
    
    data class CacheEntry<V>(val value: V, val timestamp: Long)
    
    fun put(key: K, value: V) {
        cache[key] = CacheEntry(value, System.currentTimeMillis())
    }
    
    fun get(key: K): V? {
        val entry = cache[key]
        if (entry != null) {
            if (System.currentTimeMillis() - entry.timestamp < ttlMs) {
                return entry.value
            }
        }
        return null
    }
    
    fun size(): Int {
        return cache.size
    }
}
```



Code Review Comments.
-----------------------

This cache is functionally correct in simple cases, but has several issues for a highly concurrent, high‑throughput production system.

1. Expired entries were never removed
get(key) method returns null for expired entries but never removes them from cache, so expired entries accumulate indefinitely and can cause unbounded memory growth.
Under sustained traffic this can lead to increased GC pressure, latency spikes, and eventual OutOfMemoryError in a long‑running service.

2. size() method returns cache size, which includes expired entries that get will never return.
​Callers relying on size() for capacity control, monitoring, or eviction decisions will see inflated numbers and may take incorrect actions (e.g., scale up unnecessarily or misjudge hit ratio).

3. No concurrency back‑pressure or atomic “compute”
put (key, value) method simply overwrites existing entries with no coordination with concurrent get/put operations beyond what Concurrent Hash Map provides at the map level.
​For expensive value creation, multiple threads can race and all compute the same value, defeating caching benefits and potentially overloading downstream dependencies; lack of computeIfAbsent or similar makes this worse under high write concurrency.

4. Incorrect Time source and TTL handling
Using System.currentTimeMillis() directly makes behaviour sensitive to system clock changes (manual system time change), which can cause entries to appear instantly expired or live far longer than configured.
A single hard‑coded ttlMs limits flexibility; different value types might need different TTLs and the code cannot support per‑entry TTL or dynamic configuration without modification.
​

5. No eviction/cleanup or max capacity policy
The cache lacks any maximum size or eviction strategy configured.
Given “thousands of reads per second” and “hundreds of writes per second,” absence of background cleanup or opportunistic removal in get/put means expired keys linger until the process restarts.
​

6. No observability / metrics
The implementation exposes no metrics such as hits, misses, evictions, or load times, which are critical to understand cache effectiveness and diagnose production issues.
Without these, operations teams cannot safely tune TTL, capacity, or decide when to roll back or adjust configuration after deployment.
