package org.pasttracks;

import org.json.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** User-requested OSRM routes only. No API key, paid fallback, or polling. */
final class RouteClient {
    static final class Route {
        final List<RoutePlanner.Point> points;
        final double seconds,meters;
        Route(List<RoutePlanner.Point> points,double seconds,double meters) {this.points=points;this.seconds=seconds;this.meters=meters;}
    }
    private static long lastRequest;
    static synchronized Route fetch(List<RoutePlanner.Point> stops) throws Exception {
        long wait=1100-(System.nanoTime()/1000000-lastRequest); if(wait>0) Thread.sleep(wait);
        StringBuilder coordinates=new StringBuilder();
        for(RoutePlanner.Point point:stops) {if(coordinates.length()>0) coordinates.append(';'); coordinates.append(String.format(Locale.US,"%.6f,%.6f",point.lon,point.lat));}
        URL url=new URL("https://routing.openstreetmap.de/routed-car/route/v1/driving/"+coordinates+"?steps=true&overview=false&geometries=geojson&alternatives=false&generate_hints=false");
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        connection.setConnectTimeout(15000);connection.setReadTimeout(25000);connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent","textales/0.8 Android (personal historical road-trip planner)");
        lastRequest=System.nanoTime()/1000000;
        try {
            int code=connection.getResponseCode();
            if(code==429) throw new IOException("The free routing service is busy. Please wait a minute and retry.");
            if(code!=200) throw new IOException("Could not calculate this driving route. Check the places or try later.");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1) {if(out.size()+n>12000000) throw new IOException("This trip is too long. Try a shorter section.");out.write(buffer,0,n);}
                return parse(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        } finally {connection.disconnect();}
    }
    static Route parse(String text) throws Exception {
        JSONObject response=new JSONObject(text);
        if(!"Ok".equals(response.optString("code"))) throw new IOException("No driving route found between those places.");
        JSONObject route=response.getJSONArray("routes").getJSONObject(0);
        List<RoutePlanner.Point> points=new ArrayList<>();double time=0;
        JSONArray legs=route.getJSONArray("legs");
        for(int l=0;l<legs.length();l++) {
            JSONArray steps=legs.getJSONObject(l).getJSONArray("steps");
            for(int s=0;s<steps.length();s++) {
                JSONObject step=steps.getJSONObject(s);JSONArray geometry=step.getJSONObject("geometry").getJSONArray("coordinates");
                double duration=step.getDouble("duration"),total=0;double[] lengths=new double[geometry.length()];
                for(int i=1;i<geometry.length();i++) {JSONArray a=geometry.getJSONArray(i-1),b=geometry.getJSONArray(i);lengths[i]=TourEngine.distance(a.getDouble(1),a.getDouble(0),b.getDouble(1),b.getDouble(0));total+=lengths[i];}
                double distance=0;
                for(int i=0;i<geometry.length();i++) {distance+=lengths[i];JSONArray p=geometry.getJSONArray(i);points.add(new RoutePlanner.Point(p.getDouble(1),p.getDouble(0),time+(total>0?duration*distance/total:0)));}
                time+=duration;
            }
        }
        if(points.size()<2||time<=0) throw new IOException("The places are too close to plan a road trip.");
        return new Route(points,route.getDouble("duration"),route.getDouble("distance"));
    }
}
