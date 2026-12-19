package dev.dashq.phone;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;

public class NavTextTest {

    @Test
    public void distancesFromRealTitle() {
        List<Double> values = NavText.distances("120 m · Turn right onto Ranga Layout 2");
        assertEquals(1, values.size());
        assertEquals(120.0, values.get(0), 0.001);
    }

    @Test
    public void distancesWithKm() {
        List<Double> values = NavText.distances("In 1.5 km, turn left");
        assertEquals(1, values.size());
        assertEquals(1500.0, values.get(0), 0.001);
    }

    @Test
    public void cleanInstructionFromRealTitle() {
        assertEquals("Turn right onto Ranga Layout 2",
                NavText.cleanInstruction("120 m · Turn right onto Ranga Layout 2"));
    }

    @Test
    public void cleanInstructionWithoutSeparator() {
        assertEquals("Turn left toward",
                NavText.cleanInstruction("90 m Turn left toward"));
    }

    @Test
    public void minutesFromText() {
        assertEquals(12, NavText.minutes("12 min · 5 km"));
        assertEquals(0, NavText.minutes("Arrive 3:50 pm"));
    }

    @Test
    public void arrivalMinutesSameHour() {
        Calendar now = Calendar.getInstance();
        now.set(2026, Calendar.DECEMBER, 19, 15, 49, 0);
        now.set(Calendar.MILLISECOND, 0);
        assertEquals(1, NavText.arrivalMinutes("Arrive 3:50 pm", now.getTimeInMillis()));
    }

    @Test
    public void arrivalMinutesNextDay() {
        Calendar now = Calendar.getInstance();
        now.set(2026, Calendar.DECEMBER, 19, 23, 50, 0);
        now.set(Calendar.MILLISECOND, 0);
        assertEquals(20, NavText.arrivalMinutes("Arrive 12:10 am", now.getTimeInMillis()));
    }

    @Test
    public void pictograms() {
        assertEquals(7, NavText.pictogram("Turn right onto X"));
        assertEquals(8, NavText.pictogram("Turn left onto X"));
        assertEquals(5, NavText.pictogram("At the roundabout take the 2nd exit"));
        assertEquals(2, NavText.pictogram("Make a U-turn"));
        assertEquals(0, NavText.pictogram("Head north"));
    }
}
