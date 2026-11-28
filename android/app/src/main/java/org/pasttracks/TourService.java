package org.pasttracks;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.util.*;
import java.util.concurrent.*;

public final class TourService extends Service implements LocationListener {
    public static final String START="start", PAUSE="pause", RESUME="resume", SKIP="skip", REPLAY="replay", STOP="stop";
    public static final String RETRY_GPS="retry_gps", PLAY="play";
    // UI snapshots are accessed only on the main thread.
    public static boolean running=false, paused=false, playbackReady=false;
    public static String status="Ready to explore", currentTitle="Texas history, along the way";
    public static String currentText="Start a tour to hear the real history around you.";
    public static String locationDetail="Location has not started.", nearbyText="Start a tour to find nearby markers.";
    public static List<TourEngine.Marker> nearbyMarkers=Collections.emptyList();
    public static TourEngine.Fix displayFix;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final TourEngine engine=new TourEngine();
    private final List<CancellationSignal> locationRequests=new ArrayList<>();
    private MarkerStore store;
    private LocationManager locations;
    private TextToSpeech tts;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private boolean databaseReady, voiceReady, tracking, destroyed, queryBusy, queryPending, cachedFix, gnssRegistered;
    private String fixProvider="";
    private int satellitesSeen, satellitesUsed;
    private long acquisitionStarted;
    private boolean firstBrowseLogged, firstAccurateLogged, tenSecondLogged;
    private long lastSatelliteLog;
    private TourEngine.Marker lastMarker;
    private List<String> chunks=Collections.emptyList();
    private int chunkIndex, generation;
    private long speechDeadline;
    private String expectedUtterance="";
    private MediaPlayer chime;
    private final GnssStatus.Callback satelliteCallback=new GnssStatus.Callback() {
        @Override public void onSatelliteStatusChanged(GnssStatus value) {
            satellitesSeen=value.getSatelliteCount(); satellitesUsed=0;
            for(int i=0;i<satellitesSeen;i++) if(value.usedInFix(i)) satellitesUsed++;
            long now=SystemClock.elapsedRealtime();
            if(now-lastSatelliteLog>=5000) {
                DebugLog.event("GNSS","seen="+satellitesSeen+" used="+satellitesUsed); lastSatelliteLog=now;
            }
            updateLocationDetail();
        }
    };
    private final BroadcastReceiver noisy=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) { pauseTour("Audio output changed. Tap Resume when ready."); }
    };
    private final Runnable heartbeat=new Runnable() {
        public void run() {
            if(destroyed) return;
            long now=SystemClock.elapsedRealtime();
            if(!tenSecondLogged && now-acquisitionStarted>=10000) {
                tenSecondLogged=true;
                DebugLog.event("LOCATION_10S_CHECK","browsable="+firstBrowseLogged+" accurate_live="+firstAccurateLogged);
            }
            if(engine.active()!=null && now>speechDeadline) { fail("Speech timed out. Start the tour again to retry."); return; }
            if(engine.stale(now)) engine.invalidateLocation();
            updateLocationDetail(); drain(); main.postDelayed(this,1000);
        }
    };
    private Notification notification() {
        PendingIntent content=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,TourService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,"tour").setContentTitle("Your Texas tour is active")
            .setContentText("Listening for nearby historical markers").setSmallIcon(R.drawable.ic_brand_notification)
            .setContentIntent(content).setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop tour",stop).build()).build();
    }
    @Override public void onCreate() {
        super.onCreate(); running=true; paused=false; playbackReady=false; displayFix=null;
        DebugLog.initialize(this); DebugLog.event("TOUR_START","location starts before database and TTS");
        nearbyMarkers=Collections.emptyList();
        nearbyText="Finding nearby markers…"; status="Preparing offline audio…";
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("tour","Active tours",NotificationManager.IMPORTANCE_LOW));
        startForeground(1,notification());
        locations=getSystemService(LocationManager.class); audio=getSystemService(AudioManager.class);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        AudioAttributes attributes=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes).setOnAudioFocusChangeListener(change->{
            if(change==AudioManager.AUDIOFOCUS_LOSS || change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) pauseTour("Paused for other audio. Tap Resume when ready.");
        },main).build();
        // Start location immediately, in parallel with database and voice initialization.
        startLocation(); restoreCooldowns();
        worker.execute(()->{
            try {
                store=new MarkerStore(this);
                main.post(()->{ if(!destroyed) {
                    databaseReady=true;
                    DebugLog.event("DATABASE_READY","spreadsheet catalog"); updateReady(); queryNearby();
                } });
            } catch(Exception e) { main.post(()->fail("Cannot open the bundled marker database. Reinstall the app.")); }
        });
        tts=new TextToSpeech(this,result->main.post(()->{
            if(destroyed) return;
            if(result!=TextToSpeech.SUCCESS) { fail("Speech engine unavailable. Install an offline English voice in Android settings."); return; }
            if(!AudioPreferences.applyVoice(this,tts)) { fail("No installed offline English voice. Use Voice settings to install one, then retry."); return; }
            tts.setAudioAttributes(attributes); tts.setSpeechRate(0.95f);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { main.post(()->speechDone(id)); }
                @Override public void onError(String id) { main.post(()->speechError(id)); }
                @Override public void onError(String id,int code) { main.post(()->speechError(id)); }
            });
            voiceReady=true; DebugLog.event("VOICE_READY","offline=true voice="+tts.getVoice().getName()); updateReady();
        }));
        main.post(heartbeat);
    }
    private void updateReady() {
        playbackReady=databaseReady && voiceReady;
        if(playbackReady && !engine.paused() && engine.active()==null) status="Audio ready · automatic tour or tap a marker to listen";
        drain();
    }
    private void startLocation() {
        if(destroyed) return;
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) { fail("Precise location permission is required. Enable it and start again."); return; }
        stopLocation(); engine.invalidateLocation();
        acquisitionStarted=SystemClock.elapsedRealtime(); satellitesSeen=0; satellitesUsed=0;
        firstBrowseLogged=false; firstAccurateLogged=false; tenSecondLogged=false;
        List<String> requested=new ArrayList<>();
        if(Build.VERSION.SDK_INT>=31) requested.add(LocationManager.FUSED_PROVIDER);
        requested.add(LocationManager.NETWORK_PROVIDER); requested.add(LocationManager.GPS_PROVIDER);
        DebugLog.event("LOCATION_REQUEST","providers="+requested+" interval_ms=1000 target_first_fix_ms=10000");
        for(String provider:requested) {
            if(!locations.getAllProviders().contains(provider)) continue;
            try {
                if(Build.VERSION.SDK_INT>=31) {
                    LocationRequest request=new LocationRequest.Builder(1000).setMinUpdateIntervalMillis(1000).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).build();
                    locations.requestLocationUpdates(provider,request,getMainExecutor(),this);
                } else locations.requestLocationUpdates(provider,1000,0,this,Looper.getMainLooper());
                tracking=true;
                DebugLog.event("PROVIDER_REGISTERED",provider+" enabled="+locations.isProviderEnabled(provider));
                Location last=locations.getLastKnownLocation(provider);
                if(last!=null) acceptLocation(last,true);
                if(Build.VERSION.SDK_INT>=30 && locations.isProviderEnabled(provider)) {
                    CancellationSignal cancel=new CancellationSignal(); locationRequests.add(cancel);
                    java.util.function.Consumer<Location> result=location->{
                        if(destroyed || cancel.isCanceled()) return;
                        if(location!=null) acceptLocation(location,false);
                        else DebugLog.event("CURRENT_LOCATION_EMPTY",provider);
                    };
                    if(Build.VERSION.SDK_INT>=31) {
                        LocationRequest initial=new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).setDurationMillis(10000).build();
                        locations.getCurrentLocation(provider,initial,cancel,getMainExecutor(),result);
                    } else locations.getCurrentLocation(provider,cancel,getMainExecutor(),result);
                }
            } catch(SecurityException | IllegalArgumentException error) { DebugLog.event("PROVIDER_ERROR",provider+" "+error.getClass().getSimpleName()); }
        }
        try { gnssRegistered=locations.registerGnssStatusCallback(satelliteCallback,main); }
        catch(SecurityException | UnsupportedOperationException ignored) { gnssRegistered=false; }
        updateLocationDetail();
    }
    private void stopLocation() {
        for(CancellationSignal request:locationRequests) request.cancel();
        locationRequests.clear();
        if(locations!=null) {
            locations.removeUpdates(this);
            if(gnssRegistered) locations.unregisterGnssStatusCallback(satelliteCallback);
        }
        gnssRegistered=false; tracking=false;
    }
    private boolean anyProviderEnabled() {
        for(String provider:locations.getAllProviders()) {
            if(LocationManager.PASSIVE_PROVIDER.equals(provider)) continue;
            try { if(locations.isProviderEnabled(provider)) return true; } catch(IllegalArgumentException ignored) {}
        }
        return false;
    }
    private void updateLocationDetail() {
        if(destroyed) return;
        long now=SystemClock.elapsedRealtime(), seconds=Math.max(0,(now-acquisitionStarted)/1000);
        if(!anyProviderEnabled()) { locationDetail="Location is off. Tap GPS settings to enable it."; return; }
        if(!tracking) { locationDetail="Location provider unavailable. Tap Retry location or GPS settings."; return; }
        if(LocationPolicy.browsable(displayFix,now)) {
            boolean accurate=TourEngine.good(displayFix,now) && !cachedFix;
            locationDetail=String.format(Locale.US,"%s · %s · ±%.0f m · %ds old%s",accurate?"Location ready":"Approximate / recent location",fixProvider,displayFix.accuracy,(now-displayFix.time)/1000,
                accurate?"":"\nBrowse and play markers now; automatic alerts await an accurate live fix.");
            if(!accurate && seconds>=10) locationDetail+="\nStill improving accuracy. Try outdoors or Retry location.";
        } else {
            locationDetail="Acquiring location · "+seconds+"s · satellites "+satellitesUsed+" used / "+satellitesSeen+" seen";
            if(seconds>=10) locationDetail+="\nNo usable fix yet. Try outdoors, GPS settings, or Retry location.";
        }
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        String action=intent==null ? STOP : intent.getAction();
        DebugLog.event("CONTROL",String.valueOf(action));
        if(STOP.equals(action)) { status="Tour stopped"; stopSelf(); }
        else if(RETRY_GPS.equals(action)) startLocation();
        else if(PAUSE.equals(action)) pauseTour("Tour paused");
        else if(RESUME.equals(action)) { engine.resume(SystemClock.elapsedRealtime()); paused=false; status="Tour resumed"; drain(); }
        else if(SKIP.equals(action)) { paused=false; cancelSpeech(); remember(engine.skip(SystemClock.elapsedRealtime())); status="Skipped. Listening for the next marker."; }
        else if(REPLAY.equals(action) && lastMarker!=null) playNow(Collections.singletonList(lastMarker));
        else if(PLAY.equals(action)) {
            String id=intent.getStringExtra("marker_id");
            List<TourEngine.Marker> available=new ArrayList<>(nearbyMarkers);
            for(TourEngine.Marker marker:available) if(marker.id.equals(id)) { playNow(Collections.singletonList(marker)); break; }
        }
        return START_NOT_STICKY;
    }
    @Override public void onLocationChanged(Location location) { acceptLocation(location,false); }
    private void acceptLocation(Location location,boolean cached) {
        if(destroyed) return;
        long now=SystemClock.elapsedRealtime();
        TourEngine.Fix fix=new TourEngine.Fix(location.getLatitude(),location.getLongitude(),location.hasAccuracy()?location.getAccuracy():Double.NaN,
            location.hasSpeed()?location.getSpeed():Double.NaN,location.hasBearing()?location.getBearing():Double.NaN,location.getElapsedRealtimeNanos()/1000000);
        boolean usable=LocationPolicy.browsable(fix,now);
        boolean accurate=TourEngine.good(fix,now) && !cached;
        DebugLog.event("LOCATION_FIX",String.format(Locale.US,"provider=%s cached=%s age_ms=%d accuracy_m=%.1f browse=%s auto_quality=%s since_request_ms=%d",location.getProvider(),cached,now-fix.time,fix.accuracy,usable,accurate,now-acquisitionStarted));
        if(usable && !firstBrowseLogged) { firstBrowseLogged=true; DebugLog.event("FIRST_BROWSABLE_FIX","ms="+(now-acquisitionStarted)+" cached="+cached); }
        if(accurate && !firstAccurateLogged) { firstAccurateLogged=true; DebugLog.event("FIRST_ACCURATE_LIVE_FIX","ms="+(now-acquisitionStarted)); }
        if(!LocationPolicy.prefer(fix,displayFix,now) || (cached && !cachedFix && displayFix!=null && fix.time<=displayFix.time)) {
            DebugLog.event("LOCATION_IGNORED","kept better/fresher selected fix"); updateLocationDetail(); return;
        }
        displayFix=fix; cachedFix=cached; fixProvider=location.getProvider()==null?"device":location.getProvider();
        updateLocationDetail(); queryNearby();
    }
    private void queryNearby() {
        if(destroyed || !databaseReady || !LocationPolicy.browsable(displayFix,SystemClock.elapsedRealtime())) return;
        if(queryBusy) { queryPending=true; return; }
        queryBusy=true; queryPending=false;
        TourEngine.Fix fix=displayFix; boolean cached=cachedFix;
        worker.execute(()->{
            try {
                List<TourEngine.Marker> nearby=store.nearby(fix.lat,fix.lon,1500);
                main.post(()->{
                    queryBusy=false; if(destroyed) return;
                    boolean accepted=false;
                    if(!cached && TourEngine.good(fix,SystemClock.elapsedRealtime())) accepted=engine.update(fix,nearby,SystemClock.elapsedRealtime());
                    DebugLog.event("NEARBY_RESULT","count="+nearby.size()+" automatic_scan_accepted="+accepted);
                    nearbyMarkers=Collections.unmodifiableList(new ArrayList<>(nearby));
                    nearbyText=nearby.isEmpty()?"No eligible markers within 1.5 km.":nearby.size()+" nearby · tap Nearby markers to choose and listen";
                    drain(); if(queryPending) queryNearby();
                });
            } catch(Exception e) { main.post(()->{queryBusy=false; fail("Could not read nearby markers. Stop and restart the tour.");}); }
        });
    }
    private void playNow(List<TourEngine.Marker> markers) {
        if(!playbackReady || markers.isEmpty()) { status="Audio is preparing. Try again in a moment."; return; }
        cancelSpeech(); engine.playNow(markers,SystemClock.elapsedRealtime()); paused=false; drain();
    }
    private void drain() {
        if(!voiceReady || !databaseReady || destroyed) return;
        TourEngine.Marker marker=engine.poll(SystemClock.elapsedRealtime()); if(marker==null) return;
        if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { pauseTour("Audio is busy. Tap Resume to try again."); return; }
        lastMarker=marker; currentTitle=marker.title; currentText=marker.text;
        DebugLog.event("PLAY_START","marker_id="+marker.id);
        status="Narrating · "+marker.county+" County";
        String introduction="Texas historical marker: ";
        chunks=SpeechChunks.split(introduction+marker.title+". "+marker.text,Math.min(3000,TextToSpeech.getMaxSpeechInputLength()-1));
        chunkIndex=0; generation++; playChime();
    }
    private void releaseChime() {
        if(chime!=null) { chime.release(); chime=null; }
    }
    private void playChime() {
        final int token=generation;
        speechDeadline=SystemClock.elapsedRealtime()+240000;
        try {
            chime=new MediaPlayer();
            chime.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            android.content.res.AssetFileDescriptor sound=getResources().openRawResourceFd(AudioPreferences.sound(this));
            try { chime.setDataSource(sound.getFileDescriptor(),sound.getStartOffset(),sound.getLength()); } finally { sound.close(); }
            chime.setOnCompletionListener(player->{releaseChime(); if(token==generation && !destroyed) speakChunk();});
            chime.setOnErrorListener((player,what,extra)->{releaseChime(); if(token==generation && !destroyed) speakChunk(); return true;});
            float volume=AudioPreferences.volume(this,"chime_volume"); chime.setVolume(volume,volume);
            chime.prepare(); chime.start(); DebugLog.event("CHIME_START","two-note marker alert");
        } catch(Exception error) { releaseChime(); DebugLog.event("CHIME_ERROR",error.getClass().getSimpleName()); speakChunk(); }
    }
    private void speakChunk() {
        if(destroyed || engine.active()==null) return;
        expectedUtterance=generation+":"+chunkIndex; speechDeadline=SystemClock.elapsedRealtime()+240000;
        AudioPreferences.applyVoice(this,tts);
        Bundle speechParams=new Bundle(); speechParams.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,AudioPreferences.volume(this,"voice_volume"));
        if(tts.speak(chunks.get(chunkIndex),TextToSpeech.QUEUE_FLUSH,speechParams,expectedUtterance)!=TextToSpeech.SUCCESS) speechError(expectedUtterance);
    }
    private void speechDone(String id) {
        if(destroyed || !id.equals(expectedUtterance) || engine.active()==null) return;
        if(++chunkIndex<chunks.size()) { speakChunk(); return; }
        DebugLog.event("PLAY_COMPLETE","marker_id="+engine.active().id);
        expectedUtterance=""; remember(engine.finish(SystemClock.elapsedRealtime(),true));
        audio.abandonAudioFocusRequest(focus); status="Listening for the next marker";
    }
    private void speechError(String id) { if(!destroyed && id.equals(expectedUtterance)) fail("Offline speech failed. Check the installed voice in Android settings, then restart."); }
    private void cancelSpeech() {
        generation++; expectedUtterance="";
        releaseChime();
        if(tts!=null) tts.stop(); if(audio!=null && focus!=null) audio.abandonAudioFocusRequest(focus);
    }
    private void pauseTour(String message) {
        if(destroyed || engine.paused()) return;
        engine.pause(); paused=true; cancelSpeech(); status=message;
    }
    private void remember(TourEngine.Marker marker) {
        if(marker!=null) getSharedPreferences("history",MODE_PRIVATE).edit().putLong(marker.id,System.currentTimeMillis()).apply();
    }
    private void restoreCooldowns() {
        long wall=System.currentTimeMillis(),mono=SystemClock.elapsedRealtime();
        SharedPreferences prefs=getSharedPreferences("history",MODE_PRIVATE); SharedPreferences.Editor edits=prefs.edit();
        for(Map.Entry<String,?> entry:prefs.getAll().entrySet()) if(entry.getValue() instanceof Long) {
            long age=wall-(Long)entry.getValue();
            if(age>=0 && age<TourEngine.COOLDOWN_MS) engine.cooldowns.put(entry.getKey(),mono-age); else edits.remove(entry.getKey());
        }
        edits.apply();
    }
    private void fail(String message) { if(!destroyed) { DebugLog.event("ERROR",message); status=message; stopSelf(); } }
    @Override public void onProviderDisabled(String provider) { DebugLog.event("PROVIDER_DISABLED",provider); if(!anyProviderEnabled()) engine.invalidateLocation(); updateLocationDetail(); }
    @Override public void onProviderEnabled(String provider) { DebugLog.event("PROVIDER_ENABLED",provider); updateLocationDetail(); }
    @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() {
        destroyed=true; running=false; paused=false; playbackReady=false;
        DebugLog.event("TOUR_STOP","location and speech shut down");
        main.removeCallbacksAndMessages(null); cancelSpeech(); stopLocation();
        if(tts!=null) tts.shutdown(); unregisterReceiver(noisy);
        worker.execute(()->{if(store!=null) store.close();}); worker.shutdown(); stopForeground(STOP_FOREGROUND_REMOVE);
        locationDetail="Tour stopped · location tracking is off."; super.onDestroy();
    }
}
