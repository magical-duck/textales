package org.pasttracks;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class TourEngineTest {
    final TourEngine.Marker marker=new TourEngine.Marker("1","One","Some history","Travis",30,-97);
    TourEngine.Fix fix(double lat,long time,double speed,double bearing) {
        return new TourEngine.Fix(lat,-97,5,speed,bearing,time);
    }
    List<TourEngine.Marker> markers() { return Collections.singletonList(marker); }
    TourEngine ready() {
        TourEngine e=new TourEngine();
        e.update(fix(29.998,1000,10,0),markers(),1000);
        e.update(fix(29.9988,10000,10,0),markers(),10000);
        return e;
    }
    @Test public void haversineAndLongitude() {
        assertEquals(111195,TourEngine.distance(0,0,1,0),2);
        assertTrue(TourEngine.longitudeDelta(36,1000)>1000/111000.0);
        assertEquals(0,TourEngine.distance(30,-97,30,-97),0);
    }
    @Test public void approachingVersusReceding() {
        assertSame(marker,ready().poll(10000));
        TourEngine e=new TourEngine();
        e.update(fix(29.999,1000,10,180),markers(),1000);
        e.update(fix(29.9988,4000,10,180),markers(),4000);
        assertNull(e.poll(4000));
    }
    @Test public void rejectsWrongHeadingAndBadFixes() {
        TourEngine e=new TourEngine();
        e.update(fix(29.998,1000,10,180),markers(),1000);
        e.update(fix(29.9988,10000,10,180),markers(),10000);
        assertNull(e.poll(10000));
        assertFalse(e.update(new TourEngine.Fix(30,-97,100,0,0,11000),markers(),11000));
        assertFalse(e.update(fix(30,1000,0,0),markers(),30000));
        assertFalse(e.update(fix(31,11000,10,0),markers(),11000));
    }
    @Test public void staleQueuedMarkerDoesNotPlay() {
        TourEngine e=ready();
        assertNull(e.poll(30000));
    }
    @Test public void walkingStationaryRequiresSecondFix() {
        TourEngine e=new TourEngine();
        e.update(fix(30,1000,0,Double.NaN),markers(),1000);
        assertNull(e.poll(1000));
        e.update(fix(30,4000,0,Double.NaN),markers(),4000);
        assertSame(marker,e.poll(4000));
    }
    @Test public void gapCannotBeBypassedByGps() {
        TourEngine e=new TourEngine();
        TourEngine.Marker other=new TourEngine.Marker("2","Two","History","Travis",30,-97);
        List<TourEngine.Marker> pair=Arrays.asList(marker,other);
        e.update(fix(30,1000,0,0),pair,1000);
        e.update(fix(30,4000,0,0),pair,4000);
        assertNotNull(e.poll(4000));
        e.finish(5000,true);
        e.update(fix(30,6000,0,0),pair,6000);
        assertNull(e.poll(6000));
        assertSame(other,e.poll(8000));
    }
    @Test public void pauseResumeReplayAndCooldown() {
        TourEngine e=ready(); assertSame(marker,e.poll(10000));
        e.pause(); assertNull(e.poll(11000));
        e.resume(12000); assertSame(marker,e.poll(12000));
        e.finish(14000,true);
        e.update(fix(29.999,15000,10,0),markers(),15000);
        assertNull(e.poll(18000));
        e.replay(marker,19000); assertSame(marker,e.poll(19000));
        e.pause(); assertSame(marker,e.skip(20000)); assertFalse(e.paused());
    }
    @Test public void oversizedNarrationIsPreserved() {
        String text=String.join(" ",Collections.nCopies(500,"Historical marker sentence."));
        List<String> chunks=SpeechChunks.split(text,200);
        assertEquals(text,String.join(" ",chunks));
        assertTrue(chunks.stream().allMatch(c->c.length()<=200));
    }
    @Test public void manuallyPlayingTwoStoriesDoesNotRequireGps() {
        TourEngine e=new TourEngine();
        TourEngine.Marker one=new TourEngine.Marker("test:home:1","Home one","Test one","Home",29.7,-95.8);
        TourEngine.Marker two=new TourEngine.Marker("test:home:2","Home two","Test two","Home",29.7,-95.8);
        e.playNow(Arrays.asList(one,two),1000);
        e.invalidateLocation();
        assertSame(one,e.poll(1000));
        e.finish(2000,true);
        assertNull(e.poll(4000));
        assertSame(two,e.poll(5000));
        e.finish(6000,true);
        e.cooldowns.put("historical",6000L);
        assertEquals(3,e.cooldowns.size());
        assertTrue(e.cooldowns.containsKey("historical"));
    }
    @Test public void lossOfLocationDropsAutomaticButKeepsManualQueue() {
        TourEngine e=ready(); e.invalidateLocation(); assertNull(e.poll(10000));
        e.replay(marker,11000); e.invalidateLocation(); assertSame(marker,e.poll(11000));
    }
    @Test public void rapidProviderJitterDoesNotBecomeHighwaySpeed() {
        TourEngine e=new TourEngine();
        assertTrue(e.update(fix(30,1000,Double.NaN,Double.NaN),markers(),1000));
        assertTrue(e.update(fix(30.00003,1010,Double.NaN,Double.NaN),markers(),1010));
        assertEquals(0,e.speed,0);
    }
    @Test public void fixedFiveHundredFeetAtEverySpeed() {
        for(double speed:new double[]{1,10,27}) {
            TourEngine e=new TourEngine();
            e.update(fix(29.9982,1000,speed,0),markers(),1000);
            e.update(fix(29.99861,4000,speed,0),markers(),4000); // 507 feet
            assertNull(e.poll(4000));
            e.update(fix(29.99870,7000,speed,0),markers(),7000); // 474 feet
            assertSame(marker,e.poll(7000));
        }
    }
}
