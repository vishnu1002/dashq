package dev.dashq.phone

import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

/**
 * Parsing of Google Maps navigation notification text.
 *
 * Examples seen on a real phone:
 * ```
 * title = "120 m · Turn right onto Ranga Layout 2"
 * sub   = "Arrive 3:50 pm"
 * ```
 */
object NavText {

    private val DISTANCE =
        Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(km|m|mi|ft)\\b", Pattern.CASE_INSENSITIVE)
    private val MINUTES =
        Pattern.compile("(\\d+)\\s*min", Pattern.CASE_INSENSITIVE)
    private val CLOCK =
        Pattern.compile("(\\d{1,2}):(\\d{2})\\s*([ap]m)?", Pattern.CASE_INSENSITIVE)

    /** All distances in the text, in meters, in order of appearance. */
    @JvmStatic
    fun distances(text: String?): List<Double> {
        val values = ArrayList<Double>()
        if (text == null) return values
        val matcher = DISTANCE.matcher(text)
        while (matcher.find()) {
            var value = matcher.group(1).toDoubleOrNull() ?: continue
            when (matcher.group(2).lowercase(Locale.ROOT)) {
                "km" -> value *= 1000
                "mi" -> value *= 1609
                "ft" -> value *= 0.3048
            }
            values.add(value)
        }
        return values
    }

    /** First "N min" in the text, or 0. */
    @JvmStatic
    fun minutes(text: String?): Int {
        if (text == null) return 0
        val matcher = MINUTES.matcher(text)
        if (!matcher.find()) return 0
        return matcher.group(1).toIntOrNull() ?: 0
    }

    /** "Arrive 3:50 pm" -> minutes from now until that clock time. */
    @JvmStatic
    fun arrivalMinutes(text: String?, nowMillis: Long): Int {
        if (text == null) return 0
        val matcher = CLOCK.matcher(text)
        if (!matcher.find()) return 0

        var hour = matcher.group(1).toIntOrNull() ?: return 0
        val minute = matcher.group(2).toIntOrNull() ?: return 0
        val ampm = matcher.group(3)
        if (ampm != null) {
            if (ampm.equals("pm", ignoreCase = true) && hour < 12) hour += 12
            if (ampm.equals("am", ignoreCase = true) && hour == 12) hour = 0
        }

        val now = Calendar.getInstance()
        now.timeInMillis = nowMillis
        val arrive = now.clone() as Calendar
        arrive.set(Calendar.HOUR_OF_DAY, hour)
        arrive.set(Calendar.MINUTE, minute)
        arrive.set(Calendar.SECOND, 0)
        arrive.set(Calendar.MILLISECOND, 0)
        if (arrive.before(now)) arrive.add(Calendar.DAY_OF_MONTH, 1)

        val diff = arrive.timeInMillis - now.timeInMillis
        return maxOf(0, (diff / 60000L).toInt())
    }

    /** "120 m · Turn right onto X" -> "Turn right onto X" */
    @JvmStatic
    fun cleanInstruction(text: String?): String {
        if (text == null) return ""
        val separator = text.indexOf('·')
        if (separator >= 0) return text.substring(separator + 1).trim()

        val matcher = DISTANCE.matcher(text)
        if (matcher.find() && matcher.start() == 0) {
            return text.substring(matcher.end()).replaceFirst("^[\\s·-]+".toRegex(), "").trim()
        }
        return text.trim()
    }

    /** Best-effort mapping of a maneuver to a cluster pictogram id. */
    @JvmStatic
    fun pictogram(instruction: String?): Int {
        if (instruction == null) return 0
        val text = instruction.lowercase(Locale.ROOT)
        if (text.contains("u-turn") || text.contains("uturn")) return 2
        if (text.contains("roundabout")) return 5
        if (text.contains("slight left") || text.contains("keep left") || text.contains("turn left")) return 8
        if (text.contains("slight right") || text.contains("keep right") || text.contains("turn right")) return 7
        if (text.contains("merge")) return 5
        if (text.contains("destination")) return 74
        return 0
    }
}
