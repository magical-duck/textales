package org.pasttracks;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Foreground-only browsing: opening Suggestions never starts tour audio. */
final class SuggestionsPanel extends LinearLayout implements LocationListener, AutoCloseable {
    private static final int NAVY=0xff0f2744, RED=0xffbc2736, MUTED=0xff54687e, BLUE=0xffe7f0fa;
    private final Activity activity;
    private final Runnable permission;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor(), images=Executors.newSingleThreadExecutor();
    private final MarkerPhotos photos;
    private final LocationManager manager;
    private final TextView state;
    private final LinearLayout cards;
    private TourEngine.Fix fix, rankedFix;
    private boolean active, closed, busy;
    private int generation;
    private long queried;
    SuggestionsPanel(Activity activity,Runnable permission) {
        super(activity); this.activity=activity; this.permission=permission; setOrientation(VERTICAL);
        manager=activity.getSystemService(LocationManager.class); photos=new MarkerPhotos(activity);
        TextView eyebrow=text(this,"A LITTLE CLOSER TO HISTORY",11,RED);eyebrow.setLetterSpacing(.16f);eyebrow.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        TextView title=text(this,"Worth a stop.",34,NAVY); title.setTypeface(Typeface.create("serif",Typeface.NORMAL));
        text(this,"Discover the 12 historical markers closest to you, with stories from the Texas Historical Commission.",16,MUTED);
        state=text(this,"Use your location to find your next stop.",14,NAVY); state.setPadding(dp(14),dp(14),dp(14),dp(14)); state.setBackground(surface(BLUE));
        action(this,"Find markers near me",()->{
            if(!hasPermission()) permission.run(); else {queried=0; stop(); start();}
        });
        cards=new LinearLayout(activity); cards.setOrientation(VERTICAL); addView(cards,new LayoutParams(-1,-2));
        text(this,"Distances are straight-line estimates, not driving routes. Check access and visiting hours before setting out. Catalog: August 2026. Photos: Texas Historical Commission and Harris County Historical Commission. Additional Atlas photos load when online; saved photos work offline.",12,MUTED);
    }
    private int dp(int n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable surface(int color) {GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(18)); return d;}
    private TextView text(LinearLayout parent,String value,int size,int color) {
        TextView t=new TextView(activity); t.setText(value); t.setTag((float)size); t.setTextSize(size*AudioPreferences.get(activity).getInt("font",100)/100f); t.setTextColor(color); t.setPadding(0,dp(6),0,dp(6)); t.setLineSpacing(dp(2),1); parent.addView(t,new LayoutParams(-1,-2)); return t;
    }
    private void action(LinearLayout parent,String label,Runnable click) {
        Button b=new Button(activity); b.setText(label); b.setAllCaps(false); b.setTag(15f); b.setTextSize(15*AudioPreferences.get(activity).getInt("font",100)/100f); b.setTextColor(NAVY); b.setBackground(surface(BLUE)); b.setPadding(dp(12),dp(12),dp(12),dp(12)); b.setMinHeight(dp(48)); b.setOnClickListener(v->click.run());
        LayoutParams p=new LayoutParams(-1,-2); p.setMargins(0,dp(8),0,dp(8)); parent.addView(b,p);
    }
    private boolean hasPermission() {return activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    void start() {
        if(closed || active) return; active=true;
        if(!hasPermission()) {state.setText("Allow location to discover nearby historical markers. No tour audio will start."); return;}
        state.setText("Finding your location…");
        try {
            for(String provider:manager.getProviders(true)) if(provider.equals(LocationManager.GPS_PROVIDER)||provider.equals(LocationManager.NETWORK_PROVIDER)||provider.equals("fused")) {
                manager.requestLocationUpdates(provider,5000,10,this,Looper.getMainLooper());
                Location cached=manager.getLastKnownLocation(provider); if(cached!=null) onLocationChanged(cached);
            }
            if(!manager.isProviderEnabled(LocationManager.GPS_PROVIDER) && !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) state.setText("Location is off. Enable it in your phone's Location settings.");
        } catch(SecurityException error) {state.setText("Location access changed. Tap Find markers near me to retry.");}
        handler.post(tick);
    }
    private final Runnable tick=new Runnable() {public void run() {
        if(!active || closed) return;
        if(LocationPolicy.prefer(TourService.displayFix,fix,SystemClock.elapsedRealtime())) fix=TourService.displayFix;
        if(LocationPolicy.browsable(fix,SystemClock.elapsedRealtime())) query();
        else {state.setText(cards.getChildCount()==0?"Waiting for a location fix. Try outdoors, or check Location settings.":"Location is out of date. These results use your last position; waiting for a fresh fix.");}
        handler.postDelayed(this,5000);
    }};
    @Override public void onLocationChanged(Location location) {
        TourEngine.Fix candidate=new TourEngine.Fix(location.getLatitude(),location.getLongitude(),location.hasAccuracy()?location.getAccuracy():Double.NaN,Double.NaN,Double.NaN,location.getElapsedRealtimeNanos()/1000000);
        if(LocationPolicy.prefer(candidate,fix,SystemClock.elapsedRealtime())) {fix=candidate; query();}
    }
    @Override public void onProviderDisabled(String provider) {state.setText("Location provider unavailable. Check Location settings.");}
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
    private void query() {
        long now=SystemClock.elapsedRealtime();
        if(!active||closed||busy||!LocationPolicy.browsable(fix,now)) return;
        if(rankedFix!=null && now-queried<30000 && TourEngine.distance(fix.lat,fix.lon,rankedFix.lat,rankedFix.lon)<100) return;
        busy=true; TourEngine.Fix origin=fix; queried=now;
        worker.execute(()->{
            try(MarkerStore store=new MarkerStore(activity)) {
                java.util.List<TourEngine.Marker> result=store.nearest(origin.lat,origin.lon,12);
                handler.post(()->{busy=false; if(closed||!active) return; rankedFix=origin; render(result,origin);});
            } catch(Exception error) {handler.post(()->{busy=false; if(!closed) state.setText("Could not read the marker catalog. Tap Find markers near me to retry.");});}
        });
    }
    private void render(java.util.List<TourEngine.Marker> markers,TourEngine.Fix origin) {
        state.setText(markers.size()+" closest markers · nearest first\nLocation accuracy ±"+Math.round(origin.accuracy)+" m");
        String key=""; for(TourEngine.Marker marker:markers) key+=marker.id+":"+Suggestions.distance(TourEngine.distance(origin.lat,origin.lon,marker.lat,marker.lon))+";";
        if(key.equals(cards.getTag())) return;
        cards.setTag(key); cards.removeAllViews(); final int token=++generation;
        for(TourEngine.Marker marker:markers) {
            LinearLayout card=new LinearLayout(activity); card.setOrientation(VERTICAL); card.setPadding(dp(12),dp(14),dp(12),dp(14)); card.setBackground(surface(Color.WHITE));
            LayoutParams cp=new LayoutParams(-1,-2); cp.topMargin=dp(14); cards.addView(card,cp);
            LinearLayout row=new LinearLayout(activity); row.setGravity(Gravity.TOP); card.addView(row,new LayoutParams(-1,-2));
            LinearLayout left=new LinearLayout(activity); left.setOrientation(VERTICAL); LayoutParams lp=new LayoutParams(dp(104),-2); lp.rightMargin=dp(12); row.addView(left,lp);
            ImageView picture=new ImageView(activity); picture.setImageResource(R.drawable.ic_marker_placeholder); picture.setBackground(surface(BLUE)); picture.setScaleType(ImageView.ScaleType.FIT_CENTER); picture.setPadding(dp(8),dp(8),dp(8),dp(8)); picture.setContentDescription("Photo loading for "+marker.title); left.addView(picture,new LayoutParams(-1,dp(138)));
            TextView credit=text(left,"Loading photo…",11,MUTED);
            LinearLayout right=new LinearLayout(activity); right.setOrientation(VERTICAL); row.addView(right,new LayoutParams(0,-2,1));
            text(right,Suggestions.distance(TourEngine.distance(origin.lat,origin.lon,marker.lat,marker.lon))+" away",13,RED);
            TextView name=text(right,marker.title,19,NAVY); name.setTypeface(null,Typeface.BOLD);
            text(right,marker.county+" County",12,MUTED);
            text(right,MarkerBlurbs.text(marker),15,NAVY);
            text(right,MarkerBlurbs.attribution(marker.id),11,MUTED);
            action(card,"Read story & plan a visit",()->details(marker,origin));
            images.execute(()->{
                if(closed || token!=generation) return;
                Bitmap bitmap=photos.load(marker.id);
                handler.post(()->{if(closed||token!=generation) return;
                    if(bitmap!=null) {picture.setImageBitmap(bitmap); picture.setPadding(0,0,0,0); picture.setContentDescription("Historical commission photograph for "+marker.title); credit.setText(MarkerPhotos.bundled(marker.id)?"Photo: Harris County\nTap to enlarge":"Photo: THC Atlas\nTap to enlarge"); picture.setOnClickListener(v->showPhoto(marker,bitmap));}
                    else {picture.setContentDescription("No archive photo available for "+marker.title); credit.setText("Photo unavailable");}
                });
            });
        }
    }
    private void showPhoto(TourEngine.Marker marker,Bitmap bitmap) {
        ImageView full=new ImageView(activity); full.setImageBitmap(bitmap); full.setAdjustViewBounds(true); full.setScaleType(ImageView.ScaleType.FIT_CENTER); full.setContentDescription(marker.title);
        ScrollView scroll=new ScrollView(activity); scroll.addView(full,new ScrollView.LayoutParams(-1,-2));
        new AlertDialog.Builder(activity).setTitle(marker.title).setView(scroll).setNegativeButton("Close",null).setPositiveButton("Photo source",(d,w)->open(MarkerPhotos.source(marker.id))).show();
    }
    private void details(TourEngine.Marker marker,TourEngine.Fix origin) {
        ScrollView scroll=new ScrollView(activity); LinearLayout body=new LinearLayout(activity); body.setOrientation(VERTICAL); body.setPadding(dp(20),dp(8),dp(20),dp(20)); scroll.addView(body);
        text(body,marker.county+" County · "+Suggestions.distance(TourEngine.distance(origin.lat,origin.lon,marker.lat,marker.lon))+" from the listed position",14,MUTED);
        TextView inscription=text(body,marker.text,17,NAVY); inscription.setTextIsSelectable(true);
        text(body,"Source: Texas Historical Commission · Atlas "+marker.id,12,MUTED);
        new AlertDialog.Builder(activity).setTitle(marker.title).setView(scroll).setNegativeButton("Close",null)
            .setNeutralButton("Official record",(d,w)->open("https://atlas.thc.texas.gov/Details/"+marker.id))
            .setPositiveButton("View on map",(d,w)->open("geo:"+marker.lat+","+marker.lon+"?q="+marker.lat+","+marker.lon+"("+Uri.encode(marker.title)+")")).show();
    }
    private void open(String uri) {try {activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(uri)));} catch(ActivityNotFoundException e) {Toast.makeText(activity,"No app is installed to open this link.",Toast.LENGTH_LONG).show();}}
    void stop() {active=false; handler.removeCallbacks(tick); try {manager.removeUpdates(this);} catch(SecurityException ignored) {}}
    @Override public void close() {closed=true; stop(); worker.shutdown(); images.shutdownNow(); handler.removeCallbacksAndMessages(null);}
}
