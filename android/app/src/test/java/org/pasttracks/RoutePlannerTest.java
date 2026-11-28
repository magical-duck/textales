package org.pasttracks;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class RoutePlannerTest {
    private TourEngine.Marker marker(String id,double lat,double lon) {return new TourEngine.Marker(id,id,"History","Texas",lat,lon);}
    private List<RoutePlanner.Point> route() {return Arrays.asList(new RoutePlanner.Point(30,-96,0),new RoutePlanner.Point(31,-96,3600));}
    @Test public void fiveMileBoundaryIsEnforced() {
        double longitude=RoutePlanner.MAX_OFFSET/(111195*Math.cos(Math.toRadians(30.5)));
        assertNotNull(RoutePlanner.match(marker("inside",30.5,-96+longitude*.999),route()));
        assertNull(RoutePlanner.match(marker("outside",30.5,-96+longitude*1.001),route()));
    }
    @Test public void checksSegmentsRatherThanOnlyVertices() {
        RoutePlanner.Match m=RoutePlanner.match(marker("middle",30.5,-96),route());
        assertNotNull(m);assertEquals(0,m.offset,.01);assertEquals(1800,m.seconds,.1);
    }
    @Test public void doesNotExtendRouteBeyondEndpoints() {
        assertNull(RoutePlanner.match(marker("too far beyond",31.1,-96),route()));
        RoutePlanner.Match m=RoutePlanner.match(marker("near endpoint",31.01,-96),route());
        assertEquals(3600,m.seconds,.01);assertTrue(m.offset>1000);
    }
    @Test public void roadsideWinsWithinSpacingWindow() {
        TourEngine.Marker road=marker("road",30.35,-96),detour=marker("detour",30.3333,-95.96);
        List<RoutePlanner.Match> found=RoutePlanner.recommend(Arrays.asList(detour,road),route(),20);
        assertEquals(1,found.size());assertEquals("road",found.get(0).marker.id);
    }
    @Test public void spacingChangesResultsAndPreventsClustering() {
        List<TourEngine.Marker> markers=new ArrayList<>();for(int i=1;i<=12;i++)markers.add(marker("m"+i,30+i/12.0,-96));
        List<RoutePlanner.Match> five=RoutePlanner.recommend(markers,route(),5),twenty=RoutePlanner.recommend(markers,route(),20);
        assertEquals(12,five.size());assertEquals(3,twenty.size());
        for(int i=1;i<twenty.size();i++)assertTrue(twenty.get(i).seconds-twenty.get(i-1).seconds>=600);
    }
    @Test public void mapsLinkOrdersStopsAndKeepsDestination() {
        RoutePlanner.Match a=RoutePlanner.match(marker("first",30.2,-96),route()),b=RoutePlanner.match(marker("second",30.8,-96),route());
        String url=RoutePlanner.mapsUrl(route().get(0),route().get(1),Arrays.asList(b,a));
        assertTrue(url.contains("destination=31.000000%2C-96.000000"));
        assertTrue(url.contains("waypoints=30.200000%2C-96.000000%7C30.800000%2C-96.000000"));
    }
    @Test(expected=IllegalArgumentException.class) public void refusesToSilentlyDropStops() {
        RoutePlanner.mapsUrl(route().get(0),route().get(1),Collections.nCopies(10,RoutePlanner.match(marker("m",30.5,-96),route())));
    }
    @Test public void duplicatePointsAndNoMatchesAreHandled() {
        List<RoutePlanner.Point> points=Arrays.asList(new RoutePlanner.Point(30,-96,0),new RoutePlanner.Point(30,-96,0),new RoutePlanner.Point(31,-96,3600));
        assertNotNull(RoutePlanner.match(marker("m",30.5,-96),points));
        assertTrue(RoutePlanner.recommend(Arrays.asList(marker("far",35,-100)),points,5).isEmpty());
    }
}
