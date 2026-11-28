package org.pasttracks;

import java.util.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Route matching is local; no marker catalog or location history is uploaded. */
public final class RoutePlanner {
    public static final double MAX_OFFSET=8046.72, EARTH=6371000;
    public static final int[] SPACING={5,10,15,20,30,60};
    public static final class Point {
        public final double lat,lon,seconds;
        public Point(double lat,double lon,double seconds) {
            if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180||!Double.isFinite(seconds)||seconds<0) throw new IllegalArgumentException("Invalid route point");
            this.lat=lat; this.lon=lon; this.seconds=seconds;
        }
        public String coordinate() {return String.format(Locale.US,"%.6f,%.6f",lat,lon);}
    }
    public static final class Match {
        public final TourEngine.Marker marker;
        public final double offset,seconds;
        Match(TourEngine.Marker marker,double offset,double seconds) {this.marker=marker;this.offset=offset;this.seconds=seconds;}
    }
    private static double bearing(double a,double b,double c,double d) {
        double x=Math.toRadians(a),y=Math.toRadians(c),delta=Math.toRadians(d-b);
        return Math.atan2(Math.sin(delta)*Math.cos(y),Math.cos(x)*Math.sin(y)-Math.sin(x)*Math.cos(y)*Math.cos(delta));
    }
    public static int suggestedCount(double seconds,int intervalMinutes) {
        return !Double.isFinite(seconds)||seconds<0||intervalMinutes<=0?0:(int)Math.floor(seconds/(intervalMinutes*60.0));
    }
    public static List<Match> spread(List<Match> candidates,int count,double seconds) {
        count=Math.min(Math.min(count,9),candidates.size());List<Match> selected=new ArrayList<>();
        for(int i=1;i<=count;i++) {
            double target=seconds*i/(count+1);Match best=null;
            for(Match m:candidates) if(!selected.contains(m)&&(best==null||Math.abs(m.seconds-target)<Math.abs(best.seconds-target)))best=m;
            if(best!=null)selected.add(best);
        }
        selected.sort(Comparator.comparingDouble(m->m.seconds));return selected;
    }
    public static Match match(TourEngine.Marker marker,List<Point> route) {
        double best=Double.POSITIVE_INFINITY,seconds=0;
        for(int i=1;i<route.size();i++) {
            Point a=route.get(i-1),b=route.get(i);
            // Generous bounding screen for the Texas catalog; final check uses spherical distance.
            if(marker.lat<Math.min(a.lat,b.lat)-.075 || marker.lat>Math.max(a.lat,b.lat)+.075
                || marker.lon<Math.min(a.lon,b.lon)-.11 || marker.lon>Math.max(a.lon,b.lon)+.11) continue;
            double length=TourEngine.distance(a.lat,a.lon,b.lat,b.lon),fromA=TourEngine.distance(a.lat,a.lon,marker.lat,marker.lon);
            double delta=bearing(a.lat,a.lon,marker.lat,marker.lon)-bearing(a.lat,a.lon,b.lat,b.lon);
            double along=EARTH*Math.atan2(Math.sin(fromA/EARTH)*Math.cos(delta),Math.cos(fromA/EARTH));
            double offset,fraction;
            if(length<.001 || along<=0) {offset=fromA; fraction=0;}
            else if(along>=length) {offset=TourEngine.distance(b.lat,b.lon,marker.lat,marker.lon); fraction=1;}
            else {offset=Math.abs(EARTH*Math.asin(Math.max(-1,Math.min(1,Math.sin(fromA/EARTH)*Math.sin(delta)))));fraction=along/length;}
            if(offset<best) {best=offset; seconds=a.seconds+fraction*(b.seconds-a.seconds);}
        }
        return best<=MAX_OFFSET?new Match(marker,best,seconds):null;
    }
    public static List<Match> recommend(List<TourEngine.Marker> markers,List<Point> route,int minutes) {
        if(route.size()<2||minutes<=0) return Collections.emptyList();
        double interval=minutes*60.0;
        Map<Integer,Match> slots=new TreeMap<>();
        for(TourEngine.Marker marker:markers) {
            if(marker.id.startsWith("test:")||marker.text.trim().isEmpty()) continue;
            Match m=match(marker,route); if(m==null) continue;
            int slot=(int)Math.floor(m.seconds/interval+.5); if(slot<1) continue;
            Match old=slots.get(slot);
            // Favor the road itself. Within the same 100 m corridor, favor the desired time.
            double score=Math.floor(m.offset/100)*interval+Math.abs(m.seconds-slot*interval);
            double oldScore=old==null?Double.POSITIVE_INFINITY:Math.floor(old.offset/100)*interval+Math.abs(old.seconds-slot*interval);
            if(score<oldScore || score==oldScore && m.marker.id.compareTo(old.marker.id)<0) slots.put(slot,m);
        }
        List<Match> result=new ArrayList<>(slots.values()); result.sort(Comparator.comparingDouble(m->m.seconds));
        // Do not put two stops almost together at opposite edges of adjacent windows.
        List<Match> spaced=new ArrayList<>(); Set<String> ids=new HashSet<>();
        for(Match m:result) if(ids.add(m.marker.id) && (spaced.isEmpty()||m.seconds-spaced.get(spaced.size()-1).seconds>=interval*.5)) spaced.add(m);
        return spaced;
    }
    public static String mapsUrl(Point origin,Point destination,List<Match> stops) {
        if(stops.size()>9) throw new IllegalArgumentException("Choose no more than nine stops");
        List<Match> ordered=new ArrayList<>(stops); ordered.sort(Comparator.comparingDouble(m->m.seconds));
        StringBuilder waypoints=new StringBuilder();
        for(Match m:ordered) {if(waypoints.length()>0) waypoints.append('|');waypoints.append(new Point(m.marker.lat,m.marker.lon,0).coordinate());}
        return "https://www.google.com/maps/dir/?api=1&travelmode=driving&origin="+encode(origin.coordinate())+"&destination="+encode(destination.coordinate())+(ordered.isEmpty()?"":"&waypoints="+encode(waypoints.toString()));
    }
    private static String encode(String value) {try{return URLEncoder.encode(value,"UTF-8");}catch(java.io.UnsupportedEncodingException e){throw new AssertionError(e);}}
}
