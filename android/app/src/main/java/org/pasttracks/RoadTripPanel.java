package org.pasttracks;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

final class RoadTripPanel extends LinearLayout implements AutoCloseable,LocationListener {
    private static final int NAVY=0xff0f2744,RED=0xffbc2736,BLUE=0xffe7f0fa,MUTED=0xff54687e;
    private final Activity activity;
    private final Runnable permission;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final EditText start,end;
    private Button spacing,plan,review,open;
    private TextView status,selection;
    private final LinearLayout results;
    private final RoutePreview preview;
    private final LocationManager locations;
    private RouteClient.Route route;
    private RoutePlanner.Point origin,destination;
    private List<TourEngine.Marker> catalog=Collections.emptyList();
    private List<RoutePlanner.Match> matches=Collections.emptyList();
    private final Set<String> chosen=new HashSet<>();
    private int interval=20,generation;
    private boolean closed,busy,locating;
    RoadTripPanel(Activity activity,Runnable permission,Bundle state) {
        super(activity);this.activity=activity;this.permission=permission;setOrientation(VERTICAL);locations=activity.getSystemService(LocationManager.class);
        TextView eyebrow=label(this,"TAKE THE SCENIC STORY",11,RED);eyebrow.setLetterSpacing(.16f);eyebrow.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        TextView hero=label(this,"History along\nthe way.",34,NAVY);hero.setTypeface(Typeface.create("serif",Typeface.NORMAL));
        label(this,"Start where you are, tell us where you're going, and choose the history stops along your drive.",16,MUTED);
        label(this,"Start",15,NAVY);start=entry("City, address, or latitude, longitude");
        button(this,"Use my location",this::useLocation);
        label(this,"Destination",15,NAVY);end=entry("Where are you heading?");
        if(state!=null) {start.setText(state.getString("tripStart",""));end.setText(state.getString("tripEnd",""));interval=state.getInt("tripSpacing",20);}
        spacing=button(this,"About every "+interval+" minutes  ▾",()->{
            String[] labels=new String[RoutePlanner.SPACING.length];int selected=0;
            for(int i=0;i<labels.length;i++) {labels[i]="Every "+RoutePlanner.SPACING[i]+" minutes";if(RoutePlanner.SPACING[i]==interval) selected=i;}
            new AlertDialog.Builder(activity).setTitle("Space your history stops").setSingleChoiceItems(labels,selected,(d,i)->{
                interval=RoutePlanner.SPACING[i];spacing.setText("About every "+interval+" minutes  ▾");d.dismiss();chosen.clear();open.setEnabled(false);if(route!=null) recommend();
            }).setNegativeButton("Cancel",null).show();
        });
        label(this,"Roadside markers come first. Every suggestion is within 5 miles of the original route, measured in a straight line. Spacing is approximate driving time before detours and visits; gaps are possible where there are no markers.",14,MUTED);
        plan=button(this,"Find history on my route",this::plan);plan.setTextColor(0xffffffff);plan.setBackground(surface(RED));
        status=label(this,"Free route planning · no billing account needed",15,NAVY);
        preview=new RoutePreview(activity);addView(preview,new LayoutParams(-1,dp(220)));preview.setVisibility(GONE);
        results=new LinearLayout(activity);results.setOrientation(VERTICAL);addView(results,new LayoutParams(-1,-2));
        selection=label(this,"Choose up to 9 stops in Google Maps, or 3 if it opens in a browser.",14,MUTED);
        review=button(this,"Review selected trip",this::review);review.setEnabled(false);
        open=button(this,"Open trip in Google Maps",this::openMaps);open.setEnabled(false);
        label(this,"Routes: OSRM / FOSSGIS · © OpenStreetMap contributors. Internet required. Times exclude live traffic and time spent visiting. Google Maps may choose different roads, so check its route before starting. Check safe access and opening hours for each stop.",12,MUTED);
        TextView privacy=label(this,"Your requested start, destination and selected stops are sent to the free routing service. Marker matching stays on your phone.",12,MUTED);
        button(this,"Routing service & privacy",()->browse("https://routing.openstreetmap.de/about.html"));
        button(this,"© OpenStreetMap · Fix the map",()->browse("https://www.openstreetmap.org/fixthemap"));
        TextWatcher edited=new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a) {}
            public void onTextChanged(CharSequence s,int st,int before,int count) {invalidateTrip();}
            public void afterTextChanged(Editable e) {}
        };start.addTextChangedListener(edited);end.addTextChangedListener(edited);
    }
    private int dp(int n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable surface(int color) {GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(18));return d;}
    private void font(TextView t,int size) {t.setTag((float)size);t.setTextSize(size*AudioPreferences.get(activity).getInt("font",100)/100f);}
    private TextView label(LinearLayout parent,String text,int size,int color) {TextView t=new TextView(activity);t.setText(text);font(t,size);t.setTextColor(color);t.setPadding(0,dp(7),0,dp(7));t.setLineSpacing(dp(2),1);parent.addView(t,new LayoutParams(-1,-2));return t;}
    private EditText entry(String hint) {EditText e=new EditText(activity);e.setHint(hint);font(e,17);e.setTextColor(NAVY);e.setSingleLine(false);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);e.setPadding(dp(12),dp(14),dp(12),dp(14));e.setBackground(surface(0xffffffff));addView(e,new LayoutParams(-1,-2));return e;}
    private Button button(LinearLayout parent,String text,Runnable action) {Button b=new Button(activity);b.setText(text);b.setAllCaps(false);b.setSingleLine(false);font(b,15);b.setTextColor(NAVY);b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setMinHeight(dp(48));b.setBackground(surface(BLUE));b.setOnClickListener(v->action.run());LayoutParams p=new LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(8));parent.addView(b,p);return b;}
    private void invalidateTrip() {
        generation++;route=null;chosen.clear();preview.setVisibility(GONE);results.removeAllViews();review.setEnabled(false);open.setEnabled(false);selection.setText("Choose up to 9 stops in Google Maps, or 3 if it opens in a browser.");status.setText("Tap Find history on my route to update the trip.");
    }
    private void setBusy(boolean value) {busy=value;start.setEnabled(!value);end.setEnabled(!value);spacing.setEnabled(!value);plan.setEnabled(!value);review.setEnabled(!value&&route!=null&&!chosen.isEmpty());}
    private void plan() {
        if(busy) return;
        if(start.getText().toString().trim().isEmpty()||end.getText().toString().trim().isEmpty()) {status.setText("Enter your starting place and destination, or use your location.");return;}
        stopLocation();invalidateTrip();setBusy(true);final int token=generation;
        resolve(start.getText().toString(),token,a->resolve(end.getText().toString(),token,b->{
            origin=a;destination=b;status.setText("Calculating your driving route…");
            worker.execute(()->{
                try {RouteClient.Route found=RouteClient.fetch(Arrays.asList(a,b));List<TourEngine.Marker> markers;
                    try(MarkerStore store=new MarkerStore(activity)) {markers=store.eligible();}
                    main.post(()->{if(closed||token!=generation)return;route=found;catalog=markers;recommend();});
                } catch(Exception e) {fail(token,e);}
            });
        }));
    }
    private void resolve(String text,int token,Consumer<RoutePlanner.Point> next) {
        status.setText("Finding "+text.trim()+"…");
        worker.execute(()->{
            try {
                String[] pair=text.trim().split(",");
                if(pair.length==2) try {RoutePlanner.Point p=new RoutePlanner.Point(Double.parseDouble(pair[0].trim()),Double.parseDouble(pair[1].trim()),0);main.post(()->{if(!closed&&token==generation)next.accept(p);});return;} catch(IllegalArgumentException ignored) {}
                if(!Geocoder.isPresent()) throw new java.io.IOException("Address lookup is unavailable. Enter latitude, longitude instead.");
                List<Address> addresses=new Geocoder(activity,Locale.US).getFromLocationName(text.trim(),5,25,-107,37,-93);
                if(addresses==null||addresses.isEmpty()) throw new java.io.IOException("Could not find that place. Include the city and state, then retry.");
                main.post(()->{
                    if(closed||token!=generation)return;
                    String[] names=new String[addresses.size()];for(int i=0;i<names.length;i++) {Address a=addresses.get(i);names[i]=a.getMaxAddressLineIndex()>=0?a.getAddressLine(0):a.getLatitude()+", "+a.getLongitude();}
                    new AlertDialog.Builder(activity).setTitle("Confirm "+text.trim()).setItems(names,(d,i)->{Address a=addresses.get(i);if(!closed&&token==generation)next.accept(new RoutePlanner.Point(a.getLatitude(),a.getLongitude(),0));})
                        .setNegativeButton("Cancel",(d,w)->setBusy(false)).setOnCancelListener(d->setBusy(false)).show();
                });
            } catch(Exception e) {fail(token,e);}
        });
    }
    private void recommend() {
        setBusy(true);status.setText("Finding markers within five miles of your route…");final int token=generation;final RouteClient.Route current=route;final int minutes=interval;
        worker.execute(()->{try {List<RoutePlanner.Match> found=RoutePlanner.recommend(catalog,current.points,minutes);main.post(()->{if(closed||token!=generation)return;matches=found;render();setBusy(false);});}catch(Exception e){fail(token,e);}});
    }
    private void render() {
        results.removeAllViews();open.setEnabled(false);
        preview.setVisibility(VISIBLE);preview.show(route.points,matches,chosen);
        label(results,"Route overview · A: start · B: destination\nBlue line: original drive · Red dots: selected stops",12,MUTED);
        int target=RoutePlanner.suggestedCount(route.seconds,interval),available=matches.size(),select=Math.min(9,Math.min(target,available));
        status.setText(String.format(Locale.US,"%d markers · about %d minutes · %.1f miles",available,Math.round(route.seconds/60),route.meters/1609.344));
        selection.setText("Choose "+select+" stops for this trip, or adjust the selection. Google Maps accepts up to 9 stops; the browser accepts 3.");
        if(select>0) button(results,"Select "+select+" stops across the trip",()->{chosen.clear();for(RoutePlanner.Match m:RoutePlanner.spread(matches,select,route.seconds))chosen.add(m.marker.id);render();review.setEnabled(!busy);});
        if(target>9) label(results,"Your interval suggests more than nine stops. This trip can send nine to Google Maps; choose a longer interval or plan a shorter section for fewer stops.",14,MUTED);
        if(matches.isEmpty()) label(results,"No eligible markers match this spacing within five miles. Try a shorter interval or a different destination.",16,NAVY);
        for(RoutePlanner.Match match:matches) {
            LinearLayout card=new LinearLayout(activity);card.setOrientation(VERTICAL);card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(surface(0xffffffff));LayoutParams p=new LayoutParams(-1,-2);p.topMargin=dp(14);results.addView(card,p);
            CheckBox choose=new CheckBox(activity);choose.setText(match.marker.title);choose.setChecked(chosen.contains(match.marker.id));font(choose,18);choose.setTextColor(NAVY);choose.setPadding(0,dp(8),0,dp(8));card.addView(choose,new LayoutParams(-1,-2));
            label(card,"About "+Math.round(match.seconds/60)+" min into the original drive\n"+(match.offset<100?"Near the route":String.format(Locale.US,"%.1f miles from the route",match.offset/1609.344)),13,RED);
            label(card,MarkerBlurbs.text(match.marker),15,NAVY);
            label(card,MarkerBlurbs.attribution(match.marker.id),11,MUTED);
            button(card,"Read original inscription",()->new AlertDialog.Builder(activity).setTitle(match.marker.title).setMessage(match.marker.text).setPositiveButton("Close",null).show());
            choose.setOnCheckedChangeListener((v,checked)->{
                if(checked&&chosen.size()>=9) {choose.setChecked(false);Toast.makeText(activity,"Choose up to nine stops.",Toast.LENGTH_SHORT).show();return;}
                if(checked) chosen.add(match.marker.id);else chosen.remove(match.marker.id);
                preview.selection(chosen);
                open.setEnabled(false);review.setEnabled(!busy&&!chosen.isEmpty());selection.setText(chosen.size()+" stops selected · review to update the drive time");
            });
        }
    }
    private List<RoutePlanner.Match> selected() {List<RoutePlanner.Match> out=new ArrayList<>();for(RoutePlanner.Match match:matches) if(chosen.contains(match.marker.id))out.add(match);return out;}
    private void review() {
        if(busy||route==null||chosen.isEmpty())return;
        List<RoutePlanner.Point> stops=new ArrayList<>();stops.add(origin);for(RoutePlanner.Match m:selected())stops.add(new RoutePlanner.Point(m.marker.lat,m.marker.lon,0));stops.add(destination);
        setBusy(true);open.setEnabled(false);final int token=generation;final Set<String> checked=new HashSet<>(chosen);status.setText("Calculating the drive with your selected stops…");
        worker.execute(()->{try {RouteClient.Route revised=RouteClient.fetch(stops);main.post(()->{
            if(closed||token!=generation)return;setBusy(false);
            if(!checked.equals(chosen)) {status.setText("Your selection changed. Review again to update the drive time.");return;}
            status.setText(String.format(Locale.US,"With stops: %.1f miles · about %d minutes driving\nAbout %d extra driving minutes. Time spent visiting is not included.",revised.meters/1609.344,Math.round(revised.seconds/60),Math.max(0,Math.round((revised.seconds-route.seconds)/60))));open.setEnabled(true);
        });}catch(Exception e){fail(token,e);}});
    }
    private void openMaps() {
        if(route==null||!open.isEnabled())return;
        Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(RoutePlanner.mapsUrl(origin,destination,selected()))).setPackage("com.google.android.apps.maps");
        try {activity.startActivity(intent);}catch(ActivityNotFoundException e) {
            if(chosen.size()>3) {status.setText("Google Maps is not installed. Select up to three stops for the browser, then review again.");return;}
            browse(RoutePlanner.mapsUrl(origin,destination,selected()));
        }
    }
    private void fail(int token,Exception e) {main.post(()->{if(closed||token!=generation)return;setBusy(false);String message=e instanceof java.io.IOException?e.getMessage():"Could not plan this trip. Please try again.";status.setText(message==null?"Check your internet connection and retry.":message);});}
    void useLocation() {
        if(busy)return;
        if(activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) {permission.run();return;}
        stopLocation();locating=true;status.setText("Finding your starting location…");
        try {for(String provider:locations.getProviders(true)) if(provider.equals("gps")||provider.equals("network")||provider.equals("fused")) {
            Location cached=locations.getLastKnownLocation(provider);if(cached!=null&&usable(cached)) {onLocationChanged(cached);return;}
            locations.requestLocationUpdates(provider,1000,0,this,Looper.getMainLooper());
        }}catch(SecurityException e){status.setText("Allow location access or enter a starting address.");}
        main.postDelayed(locationTimeout,20000);
    }
    void entered() {if(start.getText().toString().trim().isEmpty())useLocation();}
    private boolean usable(Location l) {return l.hasAccuracy()&&l.getAccuracy()<=1000&&SystemClock.elapsedRealtime()-l.getElapsedRealtimeNanos()/1000000>=0&&SystemClock.elapsedRealtime()-l.getElapsedRealtimeNanos()/1000000<=120000;}
    private final Runnable locationTimeout=()->{if(locating){stopLocation();status.setText("No fresh location yet. Try outdoors or enter a starting address.");}};
    @Override public void onLocationChanged(Location l) {if(!locating||!usable(l))return;stopLocation();start.setText(new RoutePlanner.Point(l.getLatitude(),l.getLongitude(),0).coordinate());status.setText("Starting location ready. Enter your destination.");}
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
    @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
    void stopLocation() {locating=false;main.removeCallbacks(locationTimeout);try{locations.removeUpdates(this);}catch(SecurityException ignored){}}
    private void browse(String url) {try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){Toast.makeText(activity,"No app available to open this link.",Toast.LENGTH_LONG).show();}}
    void save(Bundle state) {state.putString("tripStart",start.getText().toString());state.putString("tripEnd",end.getText().toString());state.putInt("tripSpacing",interval);}
    @Override public void close() {closed=true;stopLocation();worker.shutdownNow();main.removeCallbacksAndMessages(null);}
}
