package org.pasttracks;

/** Cached or approximate fixes can populate the picker without authorizing automatic audio. */
public final class LocationPolicy {
    private LocationPolicy() {}
    public static boolean browsable(TourEngine.Fix fix,long now) {
        return fix!=null && Double.isFinite(fix.lat) && Math.abs(fix.lat)<=90
            && Double.isFinite(fix.lon) && Math.abs(fix.lon)<=180
            && Double.isFinite(fix.accuracy) && fix.accuracy>=0 && fix.accuracy<=1000
            && now>=fix.time && now-fix.time<=120000;
    }
    public static boolean prefer(TourEngine.Fix candidate,TourEngine.Fix current,long now) {
        if(!browsable(candidate,now)) return false;
        if(!browsable(current,now)) return true;
        // A poorer network reading must not displace a still-fresh accurate fix.
        if(TourEngine.good(current,now) && !TourEngine.good(candidate,now)) return false;
        if(candidate.time<current.time) return candidate.accuracy<current.accuracy && now-candidate.time<=15000;
        return true;
    }
}
