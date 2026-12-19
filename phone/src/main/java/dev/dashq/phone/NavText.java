package dev.dashq.phone;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsing of Google Maps navigation notification text.
 *
 * Examples seen on a real phone:
 *   title = "120 m · Turn right onto Ranga Layout 2"
 *   sub   = "Arrive 3:50 pm"
 */
public final class NavText {

    private static final Pattern DISTANCE =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(km|m|mi|ft)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINUTES =
            Pattern.compile("(\\d+)\\s*min", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOCK =
            Pattern.compile("(\\d{1,2}):(\\d{2})\\s*([ap]m)?", Pattern.CASE_INSENSITIVE);

    private NavText() {
    }

    /** All distances in the text, in meters, in order of appearance. */
    public static List<Double> distances(String text) {
        List<Double> values = new ArrayList<>();
        if (text == null) return values;
        Matcher matcher = DISTANCE.matcher(text);
        while (matcher.find()) {
            double value;
            try {
                value = Double.parseDouble(matcher.group(1));
            } catch (NumberFormatException e) {
                continue;
            }
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);
            switch (unit) {
                case "km":
                    value *= 1000;
                    break;
                case "mi":
                    value *= 1609;
                    break;
                case "ft":
                    value *= 0.3048;
                    break;
                default:
                    break;
            }
            values.add(value);
        }
        return values;
    }

    /** First "N min" in the text, or 0. */
    public static int minutes(String text) {
        if (text == null) return 0;
        Matcher matcher = MINUTES.matcher(text);
        if (!matcher.find()) return 0;
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** "Arrive 3:50 pm" -> minutes from now until that clock time. */
    public static int arrivalMinutes(String text, long nowMillis) {
        if (text == null) return 0;
        Matcher matcher = CLOCK.matcher(text);
        if (!matcher.find()) return 0;
        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        String ampm = matcher.group(3);
        if (ampm != null) {
            if (ampm.equalsIgnoreCase("pm") && hour < 12) hour += 12;
            if (ampm.equalsIgnoreCase("am") && hour == 12) hour = 0;
        }
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);
        Calendar arrive = (Calendar) now.clone();
        arrive.set(Calendar.HOUR_OF_DAY, hour);
        arrive.set(Calendar.MINUTE, minute);
        arrive.set(Calendar.SECOND, 0);
        arrive.set(Calendar.MILLISECOND, 0);
        if (arrive.before(now)) arrive.add(Calendar.DAY_OF_MONTH, 1);
        long diff = arrive.getTimeInMillis() - now.getTimeInMillis();
        return (int) Math.max(0, diff / 60000L);
    }

    /** "120 m · Turn right onto X" -> "Turn right onto X" */
    public static String cleanInstruction(String text) {
        if (text == null) return "";
        int separator = text.indexOf('·');
        if (separator >= 0) return text.substring(separator + 1).trim();
        Matcher matcher = DISTANCE.matcher(text);
        if (matcher.find() && matcher.start() == 0) {
            return text.substring(matcher.end()).replaceFirst("^[\\s·-]+", "").trim();
        }
        return text.trim();
    }

    /** Best-effort mapping of a maneuver to a cluster pictogram id. */
    public static int pictogram(String instruction) {
        if (instruction == null) return 0;
        String text = instruction.toLowerCase(Locale.ROOT);
        if (text.contains("u-turn") || text.contains("uturn")) return 2;
        if (text.contains("roundabout")) return 5;
        if (text.contains("slight left") || text.contains("keep left") || text.contains("turn left")) return 8;
        if (text.contains("slight right") || text.contains("keep right") || text.contains("turn right")) return 7;
        if (text.contains("merge")) return 5;
        if (text.contains("destination")) return 74;
        return 0;
    }
}
