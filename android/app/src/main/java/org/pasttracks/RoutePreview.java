package org.pasttracks;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

/** Lightweight route overview, not a navigation map. No map SDK or tiles required. */
final class RoutePreview extends View {
    private final Paint paint=new Paint(3);
    private final Path path=new Path();
    private List<RoutePlanner.Point> points=Collections.emptyList();
    private List<RoutePlanner.Match> markers=Collections.emptyList();
    private Set<String> selected=Collections.emptySet();
    private float[] dots=new float[0];
    private double minX,minY,maxX,maxY,cos;private float scale,left,top;
    RoutePreview(Context context) {super(context);setContentDescription("Driving route overview. Blue line: route. Red dots: selected historical markers.");setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
    void show(List<RoutePlanner.Point> route,List<RoutePlanner.Match> markers,Set<String> selected) {this.points=route;this.markers=markers;this.selected=new HashSet<>(selected);layoutPath();invalidate();}
    void selection(Set<String> selected) {this.selected=new HashSet<>(selected);invalidate();}
    private float x(double lon) {return left+(float)((lon*cos-minX)*scale);}
    private float y(double lat) {return top+(float)((maxY-lat)*scale);}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {layoutPath();}
    private void layoutPath() {
        path.reset();if(points.isEmpty())return;cos=Math.cos(Math.toRadians(points.get(0).lat));minX=minY=Double.POSITIVE_INFINITY;maxX=maxY=Double.NEGATIVE_INFINITY;
        for(RoutePlanner.Point p:points) {minX=Math.min(minX,p.lon*cos);maxX=Math.max(maxX,p.lon*cos);minY=Math.min(minY,p.lat);maxY=Math.max(maxY,p.lat);}
        for(RoutePlanner.Match m:markers) {minX=Math.min(minX,m.marker.lon*cos);maxX=Math.max(maxX,m.marker.lon*cos);minY=Math.min(minY,m.marker.lat);maxY=Math.max(maxY,m.marker.lat);}
        float pad=32*getResources().getDisplayMetrics().density;
        scale=(float)Math.min(Math.max(1,getWidth()-pad*2)/Math.max(.001,maxX-minX),Math.max(1,getHeight()-pad*2)/Math.max(.001,maxY-minY));
        left=(getWidth()-(float)((maxX-minX)*scale))/2;top=(getHeight()-(float)((maxY-minY)*scale))/2;
        boolean first=true;for(RoutePlanner.Point p:points) {if(first)path.moveTo(x(p.lon),y(p.lat));else path.lineTo(x(p.lon),y(p.lat));first=false;}
        dots=new float[markers.size()*2];for(int i=0;i<markers.size();i++){dots[i*2]=x(markers.get(i).marker.lon);dots[i*2+1]=y(markers.get(i).marker.lat);}
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);float d=getResources().getDisplayMetrics().density;
        canvas.drawColor(0xffe7f0fa);paint.setColor(0xff0f2744);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3*d);canvas.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);
        for(int i=0;i<markers.size();i++){paint.setColor(selected.contains(markers.get(i).marker.id)?0xffbc2736:0xff8799ad);canvas.drawCircle(dots[i*2],dots[i*2+1],5*d,paint);}
        if(points.isEmpty())return;paint.setTextSize(13*d);paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextAlign(Paint.Align.CENTER);
        RoutePlanner.Point a=points.get(0),b=points.get(points.size()-1);paint.setColor(0xff0f2744);canvas.drawCircle(x(a.lon),y(a.lat),11*d,paint);canvas.drawCircle(x(b.lon),y(b.lat),11*d,paint);
        paint.setColor(Color.WHITE);canvas.drawText("A",x(a.lon),y(a.lat)+4*d,paint);canvas.drawText("B",x(b.lon),y(b.lat)+4*d,paint);
    }
}
