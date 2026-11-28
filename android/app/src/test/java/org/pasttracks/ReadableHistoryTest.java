package org.pasttracks;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReadableHistoryTest {
    @Test public void replacesJargonWithoutChangingDates() {
        String result=ReadableHistory.summary("School","Travis","The local school commenced classes in 1904 and subsequently moved to a larger building.","educational topics");
        assertTrue(result.contains("began classes in 1904"));assertTrue(result.contains("later moved"));assertFalse(result.contains("commenced"));
    }
    @Test public void avoidsTelegraphicFragmentsAndInitials() {
        String result=ReadableHistory.summary("House","Travis","Built 1877 by C. E. Jones. Recorded Texas Historic Landmark - 1969.","houses, residential buildings");
        assertTrue(result.startsWith("Learn about House"));assertFalse(result.contains("Built 1877"));
    }
    @Test public void avoidsPronounOnlyFactsAndDoesNotInventDates() {
        String result=ReadableHistory.summary("Site","Harris","He was born here in 1820.","");
        assertFalse(result.contains("1820"));assertTrue(result.contains("Harris County"));
    }
    @Test public void handlesEmptyAndAllCapsSources() {
        assertFalse(ReadableHistory.summary("Town","Travis","","cities and towns").isEmpty());
        assertFalse(ReadableHistory.summary("Town","Travis","THE TOWN WAS ESTABLISHED BY EARLY SETTLERS IN 1840.","cities and towns").contains("THE TOWN WAS"));
    }
    @Test public void timeDividedBySpacingDeterminesCount() {
        assertEquals(6,RoutePlanner.suggestedCount(7200,20));assertEquals(24,RoutePlanner.suggestedCount(7200,5));assertEquals(0,RoutePlanner.suggestedCount(120,20));
    }
}
