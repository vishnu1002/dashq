package dev.dashq.phone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteQueueTest {

    @Test
    fun preservesFifoOrder() {
        val queue = WriteQueue(maxSize = 4, maxRetries = 2)
        queue.enqueue(byteArrayOf(1), "phone status")
        queue.enqueue(byteArrayOf(2), "rider name")

        assertEquals(2, queue.size)
        assertEquals("phone status", queue.poll()?.label)
        assertEquals("rider name", queue.poll()?.label)
        assertNull(queue.poll())
        assertTrue(queue.isEmpty)
    }

    @Test
    fun coalescesRepeatedCallerAndNavPacketsInPlace() {
        val queue = WriteQueue(maxSize = 4, maxRetries = 2)
        queue.enqueue(byteArrayOf(1), "caller info")
        queue.enqueue(byteArrayOf(2), "phone status")
        queue.enqueue(byteArrayOf(3), "caller info")

        assertEquals(2, queue.size)
        val first = queue.poll()
        val second = queue.poll()
        assertEquals("phone status", first?.label)
        assertEquals("caller info", second?.label)
        assertEquals(3.toByte(), second?.data?.get(0))
    }

    @Test
    fun evictsOldestReplaceablePacketBeforeCriticalWriteWhenFull() {
        val queue = WriteQueue(maxSize = 3, maxRetries = 2)
        queue.enqueue(byteArrayOf(1), "phone status")
        queue.enqueue(byteArrayOf(2), "nav text")
        queue.enqueue(byteArrayOf(3), "reset trip A")
        queue.enqueue(byteArrayOf(4), "rider name")

        assertEquals(3, queue.size)
        assertEquals("phone status", queue.poll()?.label)
        assertEquals("reset trip A", queue.poll()?.label)
        assertEquals("rider name", queue.poll()?.label)
    }

    @Test
    fun retryStopsAfterMaxRetries() {
        val queue = WriteQueue(maxSize = 4, maxRetries = 3)
        queue.enqueue(byteArrayOf(9), "caller info")

        val req = queue.poll()!!
        assertTrue(queue.requeueForRetry(req)) // attempt 1
        assertEquals(1, queue.size)

        val retry1 = queue.poll()!!
        assertTrue(queue.requeueForRetry(retry1)) // attempt 2

        val retry2 = queue.poll()!!
        assertFalse(queue.requeueForRetry(retry2)) // attempt 3 -> dropped
        assertTrue(queue.isEmpty)
    }
}
