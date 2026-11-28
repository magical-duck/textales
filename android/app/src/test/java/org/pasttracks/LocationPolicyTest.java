package org.pasttracks;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocationPolicyTest {
    private TourEngine.Fix fix(double accuracy,long time) { return new TourEngine.Fix(29.7,-95.8,accuracy,0,0,time); }
    @Test public void approximateFixEnablesBrowsingButNotAutomaticAudio() {
        TourEngine.Fix coarse=fix(200,9000);
        assertTrue(LocationPolicy.browsable(coarse,10000));
        assertFalse(TourEngine.good(coarse,10000));
    }
    @Test public void cachedAndExpiredLocationsAreDistinct() {
        assertTrue(LocationPolicy.browsable(fix(10,1000),60000));
        assertFalse(TourEngine.good(fix(10,1000),60000));
        assertFalse(LocationPolicy.browsable(fix(10,1000),122000));
        assertFalse(LocationPolicy.browsable(fix(10,2000),1000));
    }
    @Test public void poorNetworkFixDoesNotDisplaceGoodLiveFix() {
        assertFalse(LocationPolicy.prefer(fix(500,9500),fix(8,9000),10000));
        assertTrue(LocationPolicy.prefer(fix(8,9500),fix(500,9000),10000));
        assertTrue(LocationPolicy.prefer(fix(300,30000),fix(8,1000),30000));
    }
    @Test public void invalidFixIsNeverSelected() {
        assertFalse(LocationPolicy.browsable(fix(Double.NaN,1000),1000));
        assertFalse(LocationPolicy.browsable(fix(-1,1000),1000));
        assertFalse(LocationPolicy.prefer(fix(1001,1000),null,1000));
    }
    @Test public void diagnosticBufferIsBoundedAndOrdered() {
        DebugBuffer log=new DebugBuffer(2);
        log.add("first"); log.add("second"); log.add("third");
        assertEquals("second\nthird",log.snapshot());
    }
}
