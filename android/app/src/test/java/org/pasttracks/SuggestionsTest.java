package org.pasttracks;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class SuggestionsTest {
    private TourEngine.Marker marker(String id,double latitude) {return new TourEngine.Marker(id,id,"Real inscription","County",latitude,-96);}
    @Test public void movementChangesNearestAndLimitIsAppliedAfterSorting() {
        List<TourEngine.Marker> data=Arrays.asList(marker("north",31),marker("south",29),marker("middle",30));
        assertEquals("south",Suggestions.nearest(data,29,-96,1).get(0).id);
        assertEquals("north",Suggestions.nearest(data,31,-96,1).get(0).id);
        assertEquals(2,Suggestions.nearest(data,30,-96,2).size());
    }
    @Test public void rejectsFixturesInvalidCoordinatesAndMissingText() {
        List<TourEngine.Marker> data=Arrays.asList(marker("test:home",30),marker("invalid",Double.NaN),new TourEngine.Marker("empty",""," ","",30,-96),marker("real",31));
        assertEquals(1,Suggestions.nearest(data,30,-96,12).size());
        assertTrue(Suggestions.nearest(data,Double.NaN,-96,12).isEmpty());
    }
    @Test public void excerptNeverInventsOrSplitsWords() {
        String source="An authentic history. "+"Historical detail ".repeat(30);
        String excerpt=Suggestions.excerpt(source);
        assertTrue(excerpt.length()<=240);
        assertTrue(source.startsWith(excerpt.substring(0,excerpt.length()-1)));
        assertEquals("A complete sentence.",Suggestions.excerpt("A complete sentence."));
    }
    @Test public void photoParserIgnoresSiteLogoAndOtherMarkers() {
        assertNull(MarkerPhotos.photoUrl("<img src=\"https://atlas.thc.texas.gov/atlasimg/logo.jpg\">"));
        assertEquals("https://atlas.thc.texas.gov/atlasimg/Markers/5003000003_Andrews.jpg",MarkerPhotos.photoUrl("<div id=\"atlasDetailsImages\"><a href=\"https://atlas.thc.texas.gov/atlasimg/Markers/5003000003_Andrews.jpg\">Photo</a></div>"));
    }
}
