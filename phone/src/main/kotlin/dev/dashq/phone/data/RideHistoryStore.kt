package dev.dashq.phone.data

import java.io.File

/**
 * Append-only TSV ride history.
 *
 * Pure JVM (java.io.File only) so it can be unit tested without a device.
 */
class RideHistoryStore(private val file: File) {

    fun load(): List<RideRecord> {
        if (!file.exists()) return emptyList()
        return file.readLines()
            .mapNotNull { RideRecord.fromLine(it) }
            .sortedBy { it.startedAt }
    }

    fun append(record: RideRecord) {
        if (load().any { it.startedAt == record.startedAt }) return
        file.parentFile?.mkdirs()
        file.appendText(record.toLine() + "\n")
    }

    fun delete(startedAt: Long) {
        if (!file.exists()) return
        val kept = load().filterNot { it.startedAt == startedAt }
        val tmp = File(file.parentFile ?: File("."), "${file.name}.tmp")
        tmp.writeText(kept.joinToString("") { it.toLine() + "\n" })
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    /** Appends rides that are not already stored. Returns how many were added. */
    fun importRides(records: List<RideRecord>): Int {
        val existing = load().map { it.startedAt }.toHashSet()
        val toAdd = records.filter { existing.add(it.startedAt) }
        if (toAdd.isEmpty()) return 0
        file.parentFile?.mkdirs()
        file.appendText(toAdd.joinToString("") { it.toLine() + "\n" })
        return toAdd.size
    }

    fun clear() {
        file.delete()
    }
}
