package org.pasttracks;

import java.util.*;

/** Pure ranking logic shared by the offline catalog and its tests. */
public final class Suggestions {
    private Suggestions() {}
    public static List<TourEngine.Marker> nearest(List<TourEngine.Marker> catalog,double lat,double lon,int limit) {
        if(!Double.isFinite(lat)||Math.abs(lat)>90||!Double.isFinite(lon)||Math.abs(lon)>180||limit<=0) return Collections.emptyList();
        List<TourEngine.Marker> result=new ArrayList<>();
        for(TourEngine.Marker m:catalog) if(!m.id.startsWith("test:") && !m.text.trim().isEmpty()
            && Double.isFinite(m.lat) && Math.abs(m.lat)<=90 && Double.isFinite(m.lon) && Math.abs(m.lon)<=180) result.add(m);
        result.sort(Comparator.<TourEngine.Marker>comparingDouble(m->TourEngine.distance(lat,lon,m.lat,m.lon)).thenComparing(m->m.id));
        return new ArrayList<>(result.subList(0,Math.min(limit,result.size())));
    }
    public static String distance(double meters) {
        return meters<160.934?Math.round(meters*3.28084)+" ft":String.format(Locale.US,"%.1f mi",meters/1609.344);
    }
    public static String excerpt(String text) {
        String clean=text.replaceAll("\\s+"," ").trim();
        if(clean.length()<=240) return clean;
        // Preserve source wording and indicate omitted text rather than inventing facts.
        int sentence=clean.indexOf(". ",100);
        if(sentence>=0 && sentence<240) return clean.substring(0,sentence+1);
        int space=clean.lastIndexOf(' ',237);
        return clean.substring(0,space>0?space:237)+"…";
    }
}
