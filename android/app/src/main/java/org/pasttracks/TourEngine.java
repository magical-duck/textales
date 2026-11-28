package org.pasttracks;

import java.util.*;

/** Platform-independent proximity and playback state. Times are monotonic milliseconds. */
public final class TourEngine {
    public static final long COOLDOWN_MS = 30 * 60 * 1000L;
    public static final class Marker {
        public final String id, title, text, county, categories;
        public final double lat, lon;
        public Marker(String id, String title, String text, String county, double lat, double lon) {
            this(id,title,text,county,lat,lon,"");
        }
        public Marker(String id, String title, String text, String county, double lat, double lon,String categories) {
            this.id=id; this.title=title; this.text=text; this.county=county; this.lat=lat; this.lon=lon;
            this.categories=categories;
        }
    }
    public static final class Fix {
        public final double lat, lon, accuracy, speed, bearing;
        public final long time;
        public Fix(double lat, double lon, double accuracy, double speed, double bearing, long time) {
            this.lat=lat; this.lon=lon; this.accuracy=accuracy; this.speed=speed; this.bearing=bearing; this.time=time;
        }
    }
    private static final class Item {
        final Marker marker; final long time; final boolean manual;
        Item(Marker marker, long time, boolean manual) { this.marker=marker; this.time=time; this.manual=manual; }
    }
    private final List<Item> queue = new ArrayList<>();
    public final Map<String, Long> cooldowns = new HashMap<>();
    private Fix fix;
    private Marker active, interrupted;
    private long gapUntil;
    private boolean paused, driving;
    public double speed;

    public static double distance(double a, double b, double c, double d) {
        double dl=Math.toRadians(c-a), dn=Math.toRadians(d-b);
        double h=Math.sin(dl/2)*Math.sin(dl/2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(c))*Math.sin(dn/2)*Math.sin(dn/2);
        return 6371000 * 2 * Math.asin(Math.sqrt(Math.max(0, Math.min(1,h))));
    }
    public static double longitudeDelta(double lat, double meters) {
        return meters / (111000 * Math.max(0.01, Math.cos(Math.toRadians(lat))));
    }
    public static boolean good(Fix f, long now) {
        return Double.isFinite(f.lat) && Double.isFinite(f.lon) && Math.abs(f.lat)<=90 && Math.abs(f.lon)<=180
            && Double.isFinite(f.accuracy) && f.accuracy>=0 && f.accuracy<=50 && now>=f.time && now-f.time<=15000;
    }
    public double radius() { return 152.4; } // 500 feet, at every speed.
    private static double bearing(Fix f, Marker m) {
        double delta=Math.toRadians(m.lon-f.lon), a=Math.toRadians(f.lat), b=Math.toRadians(m.lat);
        return (Math.toDegrees(Math.atan2(Math.sin(delta)*Math.cos(b),Math.cos(a)*Math.sin(b)-Math.sin(a)*Math.cos(b)*Math.cos(delta)))+360)%360;
    }
    public boolean update(Fix next, List<Marker> nearby, long now) {
        if (!good(next,now)) return false;
        Fix previous=fix;
        if (previous!=null && next.time<=previous.time) return false;
        double seconds=previous==null?0:(next.time-previous.time)/1000.0;
        double moved=previous==null?0:distance(previous.lat,previous.lon,next.lat,next.lon);
        double estimated=previous==null || seconds<1 || seconds>15 || moved<=previous.accuracy+next.accuracy ? 0 : moved/seconds;
        // Reject large jumps only when they exceed the combined reported uncertainty.
        if (previous!=null && next.time-previous.time<15000 && estimated>70 && distance(previous.lat,previous.lon,next.lat,next.lon)>previous.accuracy+next.accuracy+100) return false;
        speed=Double.isFinite(next.speed) && next.speed>=0 ? next.speed : estimated;
        if (speed>70) return false;
        if (speed>=3) driving=true; else if(speed<1.5) driving=false;
        fix=next;
        if (paused) return true;
        queue.removeIf(i -> !i.manual && (now-i.time>60000 || distance(fix.lat,fix.lon,i.marker.lat,i.marker.lon)>radius()));
        List<Marker> sorted=new ArrayList<>(nearby);
        sorted.sort(Comparator.comparingDouble(m -> distance(next.lat,next.lon,m.lat,m.lon)));
        for (Marker marker:sorted) {
            if (queue.size()>=3) break;
            if (marker.text.trim().isEmpty() || (active!=null && active.id.equals(marker.id)) || queue.stream().anyMatch(i->i.marker.id.equals(marker.id))) continue;
            Long played=cooldowns.get(marker.id);
            if (played!=null && now-played<COOLDOWN_MS) continue;
            double dist=distance(next.lat,next.lon,marker.lat,marker.lon);
            if (dist>radius()) continue;
            boolean approaching=previous!=null && next.time-previous.time<=15000 && distance(previous.lat,previous.lon,marker.lat,marker.lon)-dist>=5;
            if (!approaching && !(previous!=null && !driving && speed<1 && dist<=30)) continue;
            if (driving && Double.isFinite(next.bearing)) {
                double angle=Math.abs((bearing(next,marker)-next.bearing+540)%360-180);
                if (angle>70) continue;
            }
            queue.add(new Item(marker,now,false));
        }
        queue.sort(Comparator.comparingDouble(i -> i.manual ? -1 : distance(next.lat,next.lon,i.marker.lat,i.marker.lon)));
        return true;
    }
    public Marker poll(long now) {
        if (paused || active!=null || now<gapUntil) return null;
        while (!queue.isEmpty()) {
            Item i=queue.remove(0);
            if (!i.manual && (fix==null || !good(fix,now) || now-i.time>60000 || distance(fix.lat,fix.lon,i.marker.lat,i.marker.lon)>radius())) continue;
            active=i.marker;
            return active;
        }
        return null;
    }
    public Marker finish(long now, boolean remember) {
        Marker result=active;
        if (result!=null && remember) cooldowns.put(result.id,now);
        active=null; gapUntil=now+3000;
        return result;
    }
    public Marker skip(long now) {
        if(active==null && interrupted!=null) active=interrupted;
        interrupted=null; paused=false;
        return finish(now,true);
    }
    public void pause() { paused=true; interrupted=active; active=null; queue.clear(); }
    public void resume(long now) {
        paused=false;
        if(interrupted!=null) queue.add(new Item(interrupted,now,true));
        interrupted=null;
    }
    public void replay(Marker marker,long now) {
        if(marker==null) return;
        playNow(Collections.singletonList(marker),now);
    }
    public void playNow(List<Marker> markers,long now) {
        active=null; interrupted=null; paused=false; queue.clear(); gapUntil=now;
        for(Marker marker:markers) {
            if(queue.size()==3) break;
            if(!marker.text.trim().isEmpty() && queue.stream().noneMatch(i->i.marker.id.equals(marker.id))) queue.add(new Item(marker,now,true));
        }
    }
    public void invalidateLocation() {
        fix=null;
        queue.removeIf(i->!i.manual);
    }
    public Marker active() { return active; }
    public boolean paused() { return paused; }
    public boolean stale(long now) { return fix==null || !good(fix,now); }
}
