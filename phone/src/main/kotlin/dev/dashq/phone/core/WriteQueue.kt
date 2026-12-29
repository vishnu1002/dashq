package dev.dashq.phone.core

import java.util.ArrayDeque

/**
 * Bounded BLE write queue with retry accounting and coalescing for high-frequency repeats.
 *
 * Pure Kotlin so queue capping, dropping, and retry exhaustion can be unit tested on the JVM.
 */
class WriteQueue(
    private val maxSize: Int = DEFAULT_MAX_SIZE,
    private val maxRetries: Int = DEFAULT_MAX_RETRIES,
) {
    /**
     * One queued GATT write.
     *
     * @property label Human-readable tag used for logs and coalescing checks.
     * @property attempts Number of failed start attempts so far.
     */
    class Request(
        val data: ByteArray,
        val label: String,
        var attempts: Int = 0,
    )

    private val queue = ArrayDeque<Request>()

    val isEmpty: Boolean
        get() = queue.isEmpty()

    val size: Int
        get() = queue.size

    /**
     * Enqueues a write request.
     *
     * If a repeat-notification packet (`caller info`, `nav control`, `nav text`) with the same
     * label is already queued, it is replaced in place so stale repeats do not pile up behind a
     * slow link. If the queue is still at capacity, the oldest replaceable repeat is evicted; only
     * if none exists is the oldest entry dropped.
     */
    fun enqueue(data: ByteArray, label: String) {
        if (isReplaceableLabel(label)) {
            val iterator = queue.iterator()
            while (iterator.hasNext()) {
                val existing = iterator.next()
                if (existing.label == label) {
                    iterator.remove()
                    break
                }
            }
        }
        while (queue.size >= maxSize) {
            if (!evictOldestReplaceable()) {
                queue.pollFirst()
            }
        }
        queue.addLast(Request(data, label))
    }

    fun poll(): Request? = queue.pollFirst()

    /**
     * Re-queues a request at the front after a failed start attempt.
     *
     * @return `true` if the request was re-queued for retry, `false` if retries are exhausted.
     */
    fun requeueForRetry(request: Request): Boolean {
        request.attempts++
        if (request.attempts >= maxRetries) {
            return false
        }
        queue.addFirst(request)
        return true
    }

    fun clear() {
        queue.clear()
    }

    private fun evictOldestReplaceable(): Boolean {
        val iterator = queue.iterator()
        while (iterator.hasNext()) {
            val existing = iterator.next()
            if (isReplaceableLabel(existing.label)) {
                iterator.remove()
                return true
            }
        }
        return false
    }

    companion object {
        const val DEFAULT_MAX_SIZE = 16
        const val DEFAULT_MAX_RETRIES = 3

        private fun isReplaceableLabel(label: String): Boolean =
            label == "caller info" || label == "nav control" || label == "nav text"
    }
}
