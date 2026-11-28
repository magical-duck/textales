import org.pasttracks.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class RouteLiveCheck {
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args[0]);List<RoutePlanner.Point> points=new ArrayList<>();List<TourEngine.Marker> markers=new ArrayList<>();
        for(String line:Files.readAllLines(root.resolve("points.tsv"))) {String[] p=line.split("\t");points.add(new RoutePlanner.Point(Double.parseDouble(p[0]),Double.parseDouble(p[1]),Double.parseDouble(p[2])));}
        for(String line:Files.readAllLines(root.resolve("markers.tsv"),StandardCharsets.UTF_8)) {String[] p=line.split("\t");markers.add(new TourEngine.Marker(p[0],p[3],"Verified eligible record","",Double.parseDouble(p[1]),Double.parseDouble(p[2])));}
        List<String> report=new ArrayList<>();
        for(int spacing:RoutePlanner.SPACING) {
            List<RoutePlanner.Match> found=RoutePlanner.recommend(markers,points,spacing);Set<String> ids=new HashSet<>();double last=-1e10;
            if(found.isEmpty())throw new AssertionError("Expected Texas markers on live route");
            report.add("Spacing "+spacing+" minutes: "+found.size()+" stops");
            for(RoutePlanner.Match match:found) {
                if(match.offset>8046.72||match.offset<0||!ids.add(match.marker.id)||match.seconds-last<spacing*30)throw new AssertionError("Invalid recommendation");last=match.seconds;
                report.add(String.format(Locale.US,"  %s | %.1f min | %.3f miles off route | %s",match.marker.id,match.seconds/60,match.offset/1609.344,match.marker.title));
            }
            String maps=RoutePlanner.mapsUrl(points.get(0),points.get(points.size()-1),found.subList(0,Math.min(found.size(),9)));
            if(maps.length()>2048)throw new AssertionError("Google Maps URL too long");
        }
        Files.write(root.resolve("verification.txt"),report,StandardCharsets.UTF_8);System.out.println(String.join("\n",report));
    }
}
