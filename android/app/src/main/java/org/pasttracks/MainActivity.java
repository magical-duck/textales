package org.pasttracks;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.media.MediaPlayer;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int NAVY=Color.rgb(15,39,68), RED=Color.rgb(188,39,54), INK=Color.rgb(31,48,67),
        MUTED=Color.rgb(84,104,126), BLUE=Color.rgb(231,240,250), PAPER=Color.rgb(246,248,252);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView status,title,text,nearby,location,galleryCaption,galleryPlace,galleryDescription;
    private Button start,pause,stop,tourTab,settingsTab,rotateButton;
    private LinearLayout shell,activeControls,nowPlaying;
    private ScrollView tourPage,settingsPage,suggestionsPage;
    private SuggestionsPanel suggestions;
    private RoadTripPanel roadTrip;
    private ScrollView roadTripPage;
    private Button roadTripTab;
    private Button suggestionsTab;
    private int selectedTab;
    private ImageView galleryImage;
    private int pendingPicker,photoIndex;
    private boolean galleryPaused,showingSettings,voiceReady,activityDestroyed,settingsOpened;
    private TextToSpeech previewVoice;
    private MediaPlayer previewSound;
    private final int[] photos={R.drawable.alamo_photo,R.drawable.san_jacinto_photo,R.drawable.capitol_photo,R.drawable.mission_photo,R.drawable.reunion_photo,R.drawable.canyon_photo};
    private final String[] photoNames={"The Alamo","San Jacinto Monument","Texas State Capitol","Mission San José","Reunion Tower","Santa Elena Canyon"};
    private final String[] photoPlaces={"SAN ANTONIO","LA PORTE","AUSTIN","SAN ANTONIO","DALLAS","BIG BEND NATIONAL PARK"};
    private final String[] photoDescriptions={
        "An unmistakable limestone façade. A place at the heart of Texas history.",
        "A lone star above the battlefield, seen from the road that leads to its base.",
        "Pink granite, a soaring dome, and a commanding presence in the state capital.",
        "Carved stone and a sunlit bell tower tell the story of a historic mission.",
        "The city's signature sphere rises beside the glass towers of downtown Dallas.",
        "The Rio Grande winds between towering canyon walls in far West Texas."
    };
    private final String[] photoCredits={"Cqui - CC BY-SA 2.5","Daniel Schwen - CC BY-SA 4.0","Daniel Mayer - CC BY-SA 3.0","Michael Barera - CC BY-SA 4.0","Farragutful - CC BY-SA 4.0","R Hensley from US - CC BY 2.0"};
    private final String[] photoSources={"https://commons.wikimedia.org/wiki/File:Mission_San_Antonio_aka_Alamo.jpg","https://commons.wikimedia.org/wiki/File:San_Jacinto_monument.jpg","https://commons.wikimedia.org/wiki/File:Texas_State_Capitol_building-front_left_front_oblique_view.JPG","https://commons.wikimedia.org/wiki/File:Mission_San_Jos%C3%A9_July_2017_1.jpg","https://commons.wikimedia.org/wiki/File:Reunion_Tower_-_Hyatt_Regency.jpg","https://commons.wikimedia.org/wiki/File:Santa_Elena_Canyon_BIBE.jpg"};
    private final String[] photoLicenses={"https://creativecommons.org/licenses/by-sa/2.5","https://creativecommons.org/licenses/by-sa/4.0","http://creativecommons.org/licenses/by-sa/3.0/","https://creativecommons.org/licenses/by-sa/4.0","https://creativecommons.org/licenses/by-sa/4.0","https://creativecommons.org/licenses/by/2.0"};
    private final Runnable rotateGallery=new Runnable() {
        public void run() {
            if(!galleryPaused && selectedTab==0 && !getSystemService(android.view.accessibility.AccessibilityManager.class).isTouchExplorationEnabled()) showPhoto(photoIndex+1);
            handler.postDelayed(this,7000);
        }
    };
    private final Runnable refresh=new Runnable() {
        public void run() {
            String tourStatus=TourService.status;
            updateText(status,!TourService.running && ("Ready to explore".equals(tourStatus) || "Tour stopped".equals(tourStatus))?"Your next story is out there.":tourStatus);
            updateText(location,TourService.running?TourService.locationDetail:"Start a tour to hear the history around you.");
            updateText(title,TourService.currentTitle); updateText(text,TourService.currentText); updateText(nearby,TourService.nearbyText);
            start.setVisibility(TourService.running?View.GONE:View.VISIBLE);
            activeControls.setVisibility(TourService.running?View.VISIBLE:View.GONE);
            nowPlaying.setVisibility(TourService.running?View.VISIBLE:View.GONE);
            updateText(pause,TourService.paused?"Resume tour":"Pause tour");
            if(pendingPicker!=0 && TourService.playbackReady) {int picker=pendingPicker; pendingPicker=0; showMarkerPicker();}
            handler.postDelayed(this,500);
        }
    };
    private void updateText(TextView view,String value) {if(!view.getText().toString().equals(value)) view.setText(value);}
    private int dp(int value) {return Math.round(value*getResources().getDisplayMetrics().density);}
    private float fontScale() {return AudioPreferences.get(this).getInt("font",100)/100f;}
    private void scaleText(TextView view,float size) {view.setTag(size); view.setTextSize(size*fontScale()); view.setIncludeFontPadding(true);}
    private void rescale(View view) {
        if(view instanceof TextView && view.getTag() instanceof Float) ((TextView)view).setTextSize((Float)view.getTag()*fontScale());
        if(view instanceof ViewGroup) for(int i=0;i<((ViewGroup)view).getChildCount();i++) rescale(((ViewGroup)view).getChildAt(i));
    }
    private GradientDrawable surface(int color) {GradientDrawable shape=new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(dp(20)); return shape;}
    private LinearLayout column() {LinearLayout layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); return layout;}
    private LinearLayout row(LinearLayout parent) {LinearLayout layout=new LinearLayout(this); parent.addView(layout,new LinearLayout.LayoutParams(-1,-2)); return layout;}
    private TextView label(LinearLayout parent,String value,int size,int color) {
        TextView view=new TextView(this); view.setText(value); scaleText(view,size); view.setTextColor(color);
        view.setPadding(0,dp(6),0,dp(6)); view.setLineSpacing(dp(2),1); parent.addView(view,new LinearLayout.LayoutParams(-1,-2)); return view;
    }
    private void logo(LinearLayout parent) {
        BrandView brand=new BrandView(this); LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(210),dp(50));
        params.setMargins(0,dp(4),0,dp(18)); parent.addView(brand,params);
    }
    private void eyebrow(LinearLayout parent,String text,int color) {TextView view=label(parent,text,11,color); view.setLetterSpacing(.16f); view.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));}
    private LinearLayout card(LinearLayout root,String heading) {
        LinearLayout panel=column(); panel.setPadding(dp(18),dp(18),dp(18),dp(20)); panel.setBackground(surface(Color.WHITE));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2); params.setMargins(0,dp(18),0,0); root.addView(panel,params);
        TextView h=label(panel,heading,21,NAVY); h.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        h.setPadding(dp(14),dp(11),dp(14),dp(11)); h.setBackground(surface(BLUE));
        if(Build.VERSION.SDK_INT>=28) h.setAccessibilityHeading(true); return panel;
    }
    private ColorStateList colors(int enabled,int disabled) {return new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{disabled,enabled});}
    private Button button(LinearLayout parent,String text,Runnable action) {
        Button button=new Button(this); button.setText(text); button.setAllCaps(false); scaleText(button,16); button.setMinHeight(dp(54));
        button.setPadding(dp(14),dp(12),dp(14),dp(12)); button.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); button.setStateListAnimator(null); button.setElevation(0);
        styleButton(button,NAVY,false); LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1); params.setMargins(dp(3),dp(8),dp(3),0);
        parent.addView(button,params); button.setOnClickListener(v->action.run()); return button;
    }
    private void styleButton(Button button,int accent,boolean filled) {
        button.setBackgroundTintList(null); GradientDrawable shape=surface(filled?accent:BLUE);
        shape.setColor(colors(filled?accent:BLUE,Color.rgb(237,241,245)));
        button.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(Color.argb(45,100,140,185)),shape,null));
        button.setTextColor(colors(filled?Color.WHITE:accent,MUTED));
    }
    private void addPhotoGallery(LinearLayout root) {
        eyebrow(root,"SIX LANDMARKS. COUNTLESS STORIES.",MUTED);
        LinearLayout gallery=column(); gallery.setBackground(surface(NAVY)); gallery.setClipToOutline(true);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2); params.setMargins(0,dp(10),0,0); root.addView(gallery,params);
        galleryImage=new ImageView(this); galleryImage.setScaleType(ImageView.ScaleType.FIT_CENTER); galleryImage.setBackgroundColor(NAVY);
        int widthDp=getResources().getConfiguration().screenWidthDp-36;
        gallery.addView(galleryImage,new LinearLayout.LayoutParams(-1,dp(Math.min(380,Math.max(250,widthDp*3/4)))));
        galleryImage.setOnClickListener(v->showPhotoDetail());
        LinearLayout caption=column(); caption.setPadding(dp(20),dp(14),dp(20),dp(18)); gallery.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        galleryPlace=label(caption,"",11,Color.rgb(169,197,228)); galleryPlace.setLetterSpacing(.14f);
        galleryCaption=label(caption,"",24,Color.WHITE); galleryCaption.setTypeface(Typeface.create("serif",Typeface.BOLD));
        galleryDescription=label(caption,"",15,Color.rgb(223,232,245));
        LinearLayout controls=row(caption);
        Button previous=button(controls,"←",()->manualPhoto(-1)); previous.setContentDescription("Previous landmark");
        rotateButton=button(controls,"Pause",()->{galleryPaused=!galleryPaused; rotateButton.setText(galleryPaused?"Auto-play":"Pause");}); rotateButton.setContentDescription("Pause or resume the photo gallery");
        Button next=button(controls,"→",()->manualPhoto(1)); next.setContentDescription("Next landmark");
        for(Button control:new Button[]{previous,rotateButton,next}) {styleButton(control,Color.rgb(36,65,98),true); scaleText(control,14);}
        showPhoto(photoIndex);
    }
    private void manualPhoto(int direction) {showPhoto(photoIndex+direction); handler.removeCallbacks(rotateGallery); handler.postDelayed(rotateGallery,7000);}
    private void showPhoto(int index) {
        photoIndex=Math.floorMod(index,photos.length); galleryImage.setImageResource(photos[photoIndex]);
        galleryImage.setContentDescription(photoNames[photoIndex]+". Tap for the full photograph and credits.");
        galleryPlace.setText(photoPlaces[photoIndex]); galleryCaption.setText(photoNames[photoIndex]); galleryDescription.setText(photoDescriptions[photoIndex]);
    }
    private void showPhotoDetail() {
        final int index=photoIndex; handler.removeCallbacks(rotateGallery);
        LinearLayout detail=column(); detail.setPadding(dp(16),0,dp(16),dp(16));
        ImageView image=new ImageView(this); image.setImageResource(photos[index]); image.setScaleType(ImageView.ScaleType.FIT_CENTER); image.setAdjustViewBounds(true); image.setContentDescription(photoNames[index]);
        detail.addView(image,new LinearLayout.LayoutParams(-1,-2));
        TextView credit=label(detail,photoCredits[index]+((index==0 || index==4)?"\nAI-assisted perspective correction to straighten the landmark.\n":"\nFull photograph, scaled to fit.\n")+photoSources[index]+"\n"+photoLicenses[index],13,INK);
        android.text.util.Linkify.addLinks(credit,android.text.util.Linkify.WEB_URLS);
        ScrollView scroll=new ScrollView(this); scroll.addView(detail);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(photoNames[index]).setView(scroll).setPositiveButton("Close",null).create();
        dialog.setOnDismissListener(v->{handler.removeCallbacks(rotateGallery); handler.postDelayed(rotateGallery,7000);}); dialog.show();
    }
    private void showTab(int tab) {
        selectedTab=tab; showingSettings=tab==3;
        tourPage.setVisibility(tab==0?View.VISIBLE:View.GONE);
        suggestionsPage.setVisibility(tab==1?View.VISIBLE:View.GONE);
        roadTripPage.setVisibility(tab==2?View.VISIBLE:View.GONE);
        settingsPage.setVisibility(tab==3?View.VISIBLE:View.GONE);
        if(tab==3 && !settingsOpened) {settingsOpened=true; settingsPage.post(()->settingsPage.scrollTo(0,0));}
        if(tab!=2) roadTrip.stopLocation();else roadTrip.entered();
        Button[] tabs={tourTab,suggestionsTab,roadTripTab,settingsTab};
        for(int i=0;i<tabs.length;i++) {tabs[i].setSelected(i==tab); tabs[i].setTextColor(i==tab?NAVY:MUTED); tabs[i].setBackground(surface(i==tab?BLUE:Color.WHITE));}
        if(tab==1) suggestions.start(); else suggestions.stop();
        handler.removeCallbacks(rotateGallery); if(tab==0) handler.postDelayed(rotateGallery,7000);
    }
    private void slider(LinearLayout parent,String title,String key,int defaultValue,int min,int max,java.util.function.IntConsumer changed) {
        int value=AudioPreferences.get(this).getInt(key,defaultValue); TextView caption=label(parent,title+" · "+value+"%",17,INK);
        SeekBar slider=new SeekBar(this); slider.setMax(max-min); slider.setProgress(value-min); slider.setContentDescription(title);
        slider.setProgressTintList(ColorStateList.valueOf(NAVY)); slider.setThumbTintList(ColorStateList.valueOf(RED)); parent.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar,int progress,boolean user) {if(!user) return; int value=progress+min; AudioPreferences.get(MainActivity.this).edit().putInt(key,value).apply(); caption.setText(title+" · "+value+"%"); changed.accept(value);}
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
    }
    /** Dialog rows wrap naturally instead of inheriting the platform spinner's fixed height. */
    private Button choices(LinearLayout parent,String heading,String[] values,int selected,java.util.function.IntConsumer change) {
        final int[] selection={Math.max(0,Math.min(values.length-1,selected))};
        Button picker=button(row(parent),values[selection[0]]+"  ▾",()->{}); picker.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        picker.setSingleLine(false); picker.setMaxLines(Integer.MAX_VALUE); picker.setContentDescription(heading+": "+values[selection[0]]);
        picker.setOnClickListener(v->{
            ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_single_choice,values) {
                @Override public View getView(int position,View convert,ViewGroup group) {
                    CheckedTextView item=new CheckedTextView(MainActivity.this); item.setId(android.R.id.text1);
                    item.setLayoutParams(new AbsListView.LayoutParams(-1,-2)); item.setSingleLine(false); item.setMaxLines(Integer.MAX_VALUE); item.setEllipsize(null);
                    item.setText(values[position]); scaleText(item,17); item.setTextColor(INK); item.setGravity(Gravity.CENTER_VERTICAL);
                    item.setPadding(dp(20),dp(18),dp(20),dp(18)); item.setMinHeight(dp(64)); item.setCheckMarkDrawable(android.R.drawable.btn_radio);
                    item.setCheckMarkTintList(ColorStateList.valueOf(NAVY)); item.setChecked(position==selection[0]); return item;
                }
            };
            new AlertDialog.Builder(this).setTitle(heading).setSingleChoiceItems(adapter,selection[0],(dialog,index)->{
                selection[0]=index; picker.setText(values[index]+"  ▾"); picker.setContentDescription(heading+": "+values[index]); change.accept(index); dialog.dismiss();
            }).setNegativeButton("Cancel",null).show();
        }); return picker;
    }
    private void buildSettings(LinearLayout root) {
        logo(root); eyebrow(root,"YOUR JOURNEY, YOUR WAY",RED);
        TextView heading=label(root,"Make yourself\nat home.",34,NAVY); heading.setTypeface(Typeface.create("serif",Typeface.NORMAL));
        label(root,"A familiar voice. Just the right sound.\nSettle in for the stories ahead.",16,MUTED);
        LinearLayout voices=card(root,"The storyteller"); TextView voiceStatus=label(voices,"Finding your offline voices…",15,MUTED);
        LinearLayout voiceOptions=column(); voices.addView(voiceOptions);
        previewVoice=new TextToSpeech(this,result->handler.post(()->{
            if(activityDestroyed) return;
            if(result!=TextToSpeech.SUCCESS) {voiceStatus.setText("Open Android voice settings below to set up speech."); return;}
            java.util.List<Voice> available=AudioPreferences.voices(previewVoice);
            if(available.isEmpty()) {voiceStatus.setText("Install an offline English voice in Android voice settings below."); return;}
            voiceReady=true; voiceStatus.setText("Choose an installed offline voice");
            String[] names=new String[available.size()+1]; names[0]="Automatic · best available"; int selected=0;
            Map<String,Integer> counts=new HashMap<>();
            for(int i=0;i<available.size();i++) {
                Voice voice=available.get(i); String locale=voice.getLocale().getDisplayName(Locale.ENGLISH); int number=counts.getOrDefault(locale,0)+1; counts.put(locale,number);
                names[i+1]=locale+"\nVoice "+number;
                if(voice.getName().equals(AudioPreferences.get(this).getString("voice",""))) selected=i+1;
            }
            choices(voiceOptions,"Choose a narrator",names,selected,index->AudioPreferences.get(this).edit().putString("voice",index==0?"":available.get(index-1).getName()).apply());
        }));
        slider(voices,"Narration volume","voice_volume",100,0,100,value->{});
        button(row(voices),"Hear this voice",()->{
            if(!voiceReady) {Toast.makeText(this,"Offline voices are not ready yet",Toast.LENGTH_SHORT).show(); return;}
            if(TourService.running) command(TourService.PAUSE); stopPreview(); AudioPreferences.applyVoice(this,previewVoice); previewVoice.setSpeechRate(.95f);
            Bundle params=new Bundle(); params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,AudioPreferences.volume(this,"voice_volume"));
            previewVoice.speak("Every mile has a story. Discover Texas with textales.",TextToSpeech.QUEUE_FLUSH,params,"preview");
        });
        label(voices,"Voice and volume changes apply to the next passage. Your phone's media volume also controls what you hear.",13,MUTED);
        LinearLayout sounds=card(root,"The arrival chime"); label(sounds,"A little sound before a new story.",16,MUTED);
        choices(sounds,"Choose an arrival chime",new String[]{"Classic chime","Soft bell","Bright chime"},AudioPreferences.get(this).getInt("sound",0),index->AudioPreferences.get(this).edit().putInt("sound",index).apply());
        slider(sounds,"Chime volume","chime_volume",100,0,100,value->{});
        button(row(sounds),"Hear this chime",()->{
            if(TourService.running) command(TourService.PAUSE); stopPreview(); previewSound=MediaPlayer.create(this,AudioPreferences.sound(this));
            if(previewSound!=null) {float volume=AudioPreferences.volume(this,"chime_volume"); previewSound.setVolume(volume,volume); previewSound.setOnCompletionListener(player->{player.release(); if(previewSound==player) previewSound=null;}); previewSound.setOnErrorListener((player,what,extra)->{player.release(); if(previewSound==player) previewSound=null; return true;}); previewSound.start();}
        });
        label(sounds,"Sound previews pause an active tour. Return to Tour and tap Resume tour when you're ready. New chime settings apply at the next marker.",13,MUTED);
        LinearLayout display=card(root,"Room to read"); slider(display,"Font size","font",100,85,150,value->rescale(shell));
        label(display,"Every mile has a story.\nYour preferences are saved automatically.",17,INK);
        LinearLayout device=card(root,"A few essentials");
        button(row(device),"Android voice settings  ↗",()->{try {startActivity(new Intent("com.android.settings.TTS_SETTINGS"));} catch(ActivityNotFoundException e) {startActivity(new Intent(Settings.ACTION_SETTINGS));}});
        button(row(device),"Location settings  ↗",()->startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        button(row(device),"Retry location",()->{if(TourService.running) command(TourService.RETRY_GPS); else requestStart();});
        if(BuildConfig.DEBUG) button(row(device),"Diagnostics",this::showDiagnostics);
        label(root,"Made for Texas roads · Version "+BuildConfig.VERSION_NAME,12,MUTED);
    }
    private void stopPreview() {if(previewVoice!=null) previewVoice.stop(); if(previewSound!=null) {previewSound.release(); previewSound=null;}}
    private LinearLayout page(ScrollView scroll) {
        scroll.setFillViewport(true); scroll.setBackgroundColor(PAPER); scroll.setFocusableInTouchMode(true); scroll.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        LinearLayout content=column(); content.setPadding(dp(18),dp(16),dp(18),dp(28)); scroll.addView(content); shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); return content;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); DebugLog.initialize(this); DebugLog.event("UI_CREATE","main");
        if(state!=null) {photoIndex=state.getInt("photo",0); galleryPaused=state.getBoolean("galleryPaused",false); selectedTab=state.getInt("tab",0);}
        shell=column(); shell.setBackgroundColor(Color.WHITE); setContentView(shell);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        shell.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(0,insets.getSystemWindowInsetTop(),0,insets.getSystemWindowInsetBottom()); return insets;});
        tourPage=new ScrollView(this); LinearLayout root=page(tourPage); logo(root);
        eyebrow(root,"EXPLORE TEXAS HISTORY",RED);
        TextView hero=label(root,"Every mile has\na story.",37,NAVY); hero.setTypeface(Typeface.create("serif",Typeface.NORMAL)); hero.setLineSpacing(0,.97f); hero.setPadding(0,dp(8),0,dp(12));
        addPhotoGallery(root);
        LinearLayout tour=card(root,"Your Tour"); status=label(tour,"Your next story is out there.",20,NAVY); location=label(tour,"Start a tour to hear the history around you.",14,MUTED);
        start=button(row(tour),"Start a tour  →",this::requestStart); styleButton(start,RED,true);
        activeControls=row(tour); pause=button(activeControls,"Pause tour",()->command(TourService.paused?TourService.RESUME:TourService.PAUSE)); stop=button(activeControls,"End tour",()->command(TourService.STOP)); activeControls.setVisibility(View.GONE);
        TextView alert=label(tour,"★  Alerts within 500 ft\nStart your tour while parked.",13,NAVY); alert.setPadding(dp(12),dp(12),dp(12),dp(12)); alert.setBackground(surface(BLUE));
        LinearLayout.LayoutParams alertParams=(LinearLayout.LayoutParams)alert.getLayoutParams(); alertParams.topMargin=dp(14);
        LinearLayout guide=card(root,"Listen & Discover");
        TextView how=label(guide,"Start a tour while parked and allow precise location. As you approach an eligible historical marker within 500 feet, textales plays an arrival chime and reads its story aloud with an offline voice. You can also browse nearby markers and choose a story to hear. Open Settings to make the voice, sound, and reading size your own.",17,INK); how.setLineSpacing(dp(4),1);
        label(guide,"Keep your attention on the road. Nearby does not always mean accessible from this road.",13,MUTED);
        nowPlaying=column(); guide.addView(nowPlaying); eyebrow(nowPlaying,"ON YOUR TOUR",RED); title=label(nowPlaying,"",22,NAVY); text=label(nowPlaying,"",17,INK); text.setTextIsSelectable(true); nowPlaying.setVisibility(View.GONE);
        LinearLayout browse=card(root,"Along the way"); nearby=label(browse,"Start a tour to find nearby markers.",15,MUTED);
        button(row(browse),"Explore nearby markers  →",()->showTab(1));
        button(row(browse),"Choose a nearby story to hear",()->{if(TourService.playbackReady) showMarkerPicker(); else {pendingPicker=1; if(!TourService.running) requestStart();}});
        label(root,"Original marker text from the Texas Historical Commission. Offline stories, wherever the road takes you.",12,MUTED);
        suggestionsPage=new ScrollView(this); LinearLayout suggestionsRoot=page(suggestionsPage); logo(suggestionsRoot);
        suggestions=new SuggestionsPanel(this,()->requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},4));
        suggestionsRoot.addView(suggestions,new LinearLayout.LayoutParams(-1,-2));
        roadTripPage=new ScrollView(this);LinearLayout tripRoot=page(roadTripPage);logo(tripRoot);
        roadTrip=new RoadTripPanel(this,()->requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},5),state);
        tripRoot.addView(roadTrip,new LinearLayout.LayoutParams(-1,-2));
        settingsPage=new ScrollView(this); LinearLayout settingsRoot=page(settingsPage); buildSettings(settingsRoot);
        View divider=new View(this); divider.setBackgroundColor(BLUE); shell.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        LinearLayout navigation=new LinearLayout(this); navigation.setBackgroundColor(Color.WHITE); navigation.setPadding(dp(16),0,dp(16),dp(8)); shell.addView(navigation,new LinearLayout.LayoutParams(-1,-2));
        tourTab=button(navigation,"Tour",()->showTab(0)); suggestionsTab=button(navigation,"Suggestions",()->showTab(1));roadTripTab=button(navigation,"Journey",()->showTab(2)); settingsTab=button(navigation,"Settings",()->showTab(3));
        navigation.setPadding(dp(4),0,dp(4),dp(8));
        for(Button tab:new Button[]{tourTab,suggestionsTab,roadTripTab,settingsTab}) {scaleText(tab,12);tab.setPadding(dp(3),dp(12),dp(3),dp(12));tab.setSingleLine(false);}
        rotateButton.setText(galleryPaused?"Auto-play":"Pause"); showTab(selectedTab);
    }
    private void requestStart() {
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) {requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1); return;}
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2); return;}
        startTour();
    }
    private void startTour() {
        try {startForegroundService(new Intent(this,TourService.class).setAction(TourService.START));}
        catch(RuntimeException e) {TourService.status="Cannot start tour. Check permissions and try again while the app is open.";}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==5) {if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED||checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED)roadTrip.useLocation();else Toast.makeText(this,"You can enter a starting address instead.",Toast.LENGTH_LONG).show();return;}
        if(request==4) {suggestions.stop(); if(selectedTab==1) suggestions.start(); return;}
        if(request==1) {
            if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) requestStart();
            else {pendingPicker=0; TourService.status="Precise location is required. Allow it in app settings, then retry.";}
        } else if(request==2) startTour();
    }
    private void command(String action) {if(TourService.running) startService(new Intent(this,TourService.class).setAction(action));}
    private void showMarkerPicker() {
        java.util.List<TourEngine.Marker> markers=new ArrayList<>(TourService.nearbyMarkers);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Nearby markers").setNegativeButton("Close",null);
        if(markers.isEmpty()) dialog.setMessage("No markers within 1.5 km. Open Suggestions to explore farther afield.");
        else {
            String[] names=new String[markers.size()]; for(int i=0;i<markers.size();i++) names[i]=markers.get(i).title+"\n"+distanceLabel(markers.get(i));
            dialog.setItems(names,(d,index)->showMarkerDetails(markers.get(index)));
        } dialog.show();
    }
    private String distanceLabel(TourEngine.Marker marker) {
        TourEngine.Fix fix=TourService.displayFix;
        if(!LocationPolicy.browsable(fix,SystemClock.elapsedRealtime())) return "Location unavailable";
        return Math.round(TourEngine.distance(fix.lat,fix.lon,marker.lat,marker.lon))+" m away · location ±"+Math.round(fix.accuracy)+" m";
    }
    private void showMarkerDetails(TourEngine.Marker marker) {
        String message=distanceLabel(marker)+"\n\n"+marker.text;
        new AlertDialog.Builder(this).setTitle(marker.title).setMessage(message).setNegativeButton("Close",null).setPositiveButton("Play audio",(d,w)->{
            if(TourService.running) startService(new Intent(this,TourService.class).setAction(TourService.PLAY).putExtra("marker_id",marker.id));
        }).show();
    }
    private void showDiagnostics() {
        TextView log=new TextView(this); log.setTextSize(12); log.setTextIsSelectable(true); log.setPadding(dp(16),dp(8),dp(16),dp(8));
        log.setText(TourService.locationDetail+"\n\n"+DebugLog.snapshot()); ScrollView scroll=new ScrollView(this); scroll.addView(log);
        new AlertDialog.Builder(this).setTitle("Diagnostics · "+BuildConfig.VERSION_NAME).setView(scroll).setNegativeButton("Close",null).setNeutralButton("Refresh",(d,w)->showDiagnostics()).setPositiveButton("Save log",(d,w)->{
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"textales-debug-"+System.currentTimeMillis()+".txt"); startActivityForResult(save,3);
        }).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data); if(request!=3 || result!=RESULT_OK || data==null || data.getData()==null) return;
        String snapshot=TourService.locationDetail+"\n\n"+DebugLog.snapshot(); android.net.Uri destination=data.getData();
        new Thread(()->{
            boolean saved=false;
            try(OutputStream out=getContentResolver().openOutputStream(destination)) {if(out!=null) {out.write(snapshot.getBytes(StandardCharsets.UTF_8)); saved=true;}}
            catch(Exception error) {DebugLog.event("LOG_EXPORT_ERROR",error.getClass().getSimpleName());}
            final boolean success=saved; runOnUiThread(()->Toast.makeText(this,success?"Diagnostic log saved":"Could not save the log",Toast.LENGTH_LONG).show());
        },"diagnostic-export").start();
    }
    @Override protected void onSaveInstanceState(Bundle state) {super.onSaveInstanceState(state);roadTrip.save(state); state.putInt("photo",photoIndex); state.putBoolean("galleryPaused",galleryPaused); state.putInt("tab",selectedTab);}
    @Override public void onResume() {super.onResume(); if(selectedTab==1) suggestions.start(); handler.post(refresh); handler.removeCallbacks(rotateGallery); handler.postDelayed(rotateGallery,7000);}
    @Override public void onPause() {roadTrip.stopLocation();suggestions.stop();handler.removeCallbacks(refresh); handler.removeCallbacks(rotateGallery); stopPreview(); super.onPause();}
    @Override public void onDestroy() {activityDestroyed=true;roadTrip.close(); suggestions.close(); handler.removeCallbacksAndMessages(null); stopPreview(); if(previewVoice!=null) previewVoice.shutdown(); super.onDestroy();}
}
