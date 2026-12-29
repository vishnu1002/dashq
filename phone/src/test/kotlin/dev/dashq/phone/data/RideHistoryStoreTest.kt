package dev.dashq.phone.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RideHistoryStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun ride(startedAt: Long) = RideRecord(
        startedAt = startedAt,
        endedAt = startedAt + 60_000,
        distanceKm = 1.5,
        movingSeconds = 45,
        averageSpeedKmh = 12.0,
        topSpeedKmh = 30,
        ecoKm = 1.0,
        powerKm = 0.5,
        batteryStart = 90,
        batteryEnd = 88,
    )

    @Test
    fun appendAndLoadRoundTrip() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))
        store.append(ride(2000))

        val rides = store.load()
        assertEquals(2, rides.size)
        assertEquals(ride(1000), rides[0])
        assertEquals(ride(2000), rides[1])
    }

    @Test
    fun loadsEmptyWhenFileMissing() {
        val store = RideHistoryStore(folder.root.resolve("missing.tsv"))
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun skipsMalformedLines() {
        val file = folder.newFile()
        file.writeText("garbage\n" + ride(5000).toLine() + "\nnot\ta\tvalid\tline\n")

        val rides = RideHistoryStore(file).load()
        assertEquals(1, rides.size)
        assertEquals(5000, rides[0].startedAt)
    }

    @Test
    fun sortedByStartTime() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(3000))
        store.append(ride(1000))
        store.append(ride(2000))

        assertEquals(listOf(1000L, 2000L, 3000L), store.load().map { it.startedAt })
    }

    @Test
    fun duplicateRidesAreIgnored() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))
        store.append(ride(1000))
        assertEquals(1, store.load().size)
    }

    @Test
    fun deleteRemovesOnlyThatRide() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))
        store.append(ride(2000))
        store.append(ride(3000))

        store.delete(2000)

        assertEquals(listOf(1000L, 3000L), store.load().map { it.startedAt })
    }

    @Test
    fun deleteMissingRideKeepsEverything() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))
        store.delete(9999)
        assertEquals(1, store.load().size)
    }

    @Test
    fun clearRemovesHistory() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))
        store.clear()
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun recordLineParsingRejectsBadInput() {
        assertNull(RideRecord.fromLine(""))
        assertNull(RideRecord.fromLine("1\t2\t3"))
        assertNull(RideRecord.fromLine("x\ty\tz\ta\tb\tc\td\te\tf\tg"))
    }

    @Test
    fun csvRoundTrip() {
        val record = ride(1000)
        assertEquals(record, RideRecord.parseCsv(record.toCsvLine()))
    }

    @Test
    fun speedSamplesRoundTripInLineAndCsv() {
        val record =
            ride(1000).copy(
                speedSamples = listOf(SpeedSample(0, 0), SpeedSample(5, 18), SpeedSample(60, 30)),
            )

        assertEquals(record, RideRecord.fromLine(record.toLine()))
        assertEquals(record, RideRecord.parseCsv(record.toCsvLine()))
    }

    @Test
    fun legacyTenFieldLinesLoadWithoutSamples() {
        val legacy = "1000\t2000\t1.5\t45\t12.0\t30\t1.0\t0.5\t90\t88"

        val record = RideRecord.fromLine(legacy)

        assertEquals(1000L, record?.startedAt)
        assertTrue(record!!.speedSamples.isEmpty())
    }

    @Test
    fun malformedSamplesDoNotDropTheRide() {
        val fields = ride(1000).toLine().split("\t")
        val line = (fields.take(10) + "0:20;bad;10:-").joinToString("\t")

        val record = RideRecord.fromLine(line)

        assertEquals(1000L, record?.startedAt)
        assertEquals(listOf(SpeedSample(0, 20)), record?.speedSamples)
    }

    @Test
    fun historyStoreKeepsSamples() {
        val store = RideHistoryStore(folder.newFile())
        val record = ride(1000).copy(speedSamples = listOf(SpeedSample(0, 10), SpeedSample(5, 20)))

        store.append(record)

        assertEquals(record, store.load().single())
    }

    @Test
    fun csvHeaderIsRejected() {
        assertNull(RideRecord.parseCsv(RideRecord.csvHeader()))
    }

    @Test
    fun importRidesAddsOnlyNewRecords() {
        val store = RideHistoryStore(folder.newFile())
        store.append(ride(1000))

        val added = store.importRides(listOf(ride(1000), ride(2000)))

        assertEquals(1, added)
        assertEquals(listOf(1000L, 2000L), store.load().map { it.startedAt })
    }

    @Test
    fun deleteIsAtomicAndLeavesNoTempFile() {
        val file = folder.newFile("rides.tsv")
        val store = RideHistoryStore(file)
        store.append(ride(1000))
        store.append(ride(2000))

        store.delete(1000)

        assertEquals(listOf(2000L), store.load().map { it.startedAt })
        assertTrue(!java.io.File(file.parentFile, "${file.name}.tmp").exists())
    }
}
