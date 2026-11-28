from pathlib import Path
root=Path(__file__).resolve().parents[1]
j=root/'android/app/src/main/java/org/pasttracks'
p=j/'MarkerStore.java'
s=p.read_text(); s=s.replace('import org.json.*;','').replace('    private final List<TourEngine.Marker> tests=new ArrayList<>();\n','')
start=s.index('        if(BuildConfig.DEBUG)'); end=s.index('\n    public List<TourEngine.Marker> nearby',start)
s=s[:start]+'    }\n'+s[end:]
s=s.replace('        for(TourEngine.Marker test:tests) if(TourEngine.distance(lat,lon,test.lat,test.lon)<=meters) found.add(test);\n','')
s=s.replace('    public List<TourEngine.Marker> testMarkers() { return new ArrayList<>(tests); }','''    public List<TourEngine.Marker> nearest(double lat,double lon,int limit) {
        List<TourEngine.Marker> found=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT id,title,text,county,lat,lon FROM markers WHERE eligible=1",null)) {
            while(c.moveToNext()) found.add(new TourEngine.Marker(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getDouble(4),c.getDouble(5)));
        }
        return Suggestions.nearest(found,lat,lon,limit);
    }''')
# Separate readers may open simultaneously; serialize installation only.
s=s.replace('        if (!target.exists()) {','        synchronized(MarkerStore.class) {\n        if (!target.exists()) {').replace('        db=SQLiteDatabase.openDatabase','        }\n        db=SQLiteDatabase.openDatabase')
p.write_text(s)
p=j/'TourService.java'; s=p.read_text()
s=s.replace(', PLAY_TESTS="play_tests", RESET_TESTS="reset_tests"','').replace('Start a tour, or open Test markers to try the audio.','Start a tour to hear the real history around you.')
s=s.replace(', testMarkers=Collections.emptyList()','').replace(' testMarkers=Collections.emptyList();','')
s=s.replace('                List<TourEngine.Marker> tests=store.testMarkers();\n','').replace('databaseReady=true; testMarkers=Collections.unmodifiableList(tests);','databaseReady=true;').replace('"test_markers="+tests.size()','"spreadsheet catalog"')
s=s.replace(' Home test audio works without a fix.','').replace(' available.addAll(testMarkers);','')
a=s.index('        } else if(PLAY_TESTS'); b=s.index('        return START_NOT_STICKY;',a); s=s[:a]+'        }\n'+s[b:]
s=s.replace('+" test="+marker.isTest()','').replace('marker.isTest()?"Playing dummy test marker · testing only":"Narrating · "+marker.county+" County"','"Narrating · "+marker.county+" County"').replace('marker.isTest()?"Test marker ahead: ":"You\'re approaching a Texas historical marker: "','"Texas historical marker: "')
p.write_text(s)
p=j/'MainActivity.java'; s=p.read_text()
s=s.replace('private ScrollView tourPage,settingsPage;','private ScrollView tourPage,settingsPage,suggestionsPage;\n    private SuggestionsPanel suggestions;\n    private Button suggestionsTab;\n    private int selectedTab;')
s=s.replace('!showingSettings &&','selectedTab==0 &&')
s=s.replace('showMarkerPicker(picker==2);','showMarkerPicker();')
a=s.index('    private void showTab(boolean settings)'); b=s.index('    private void slider(',a)
s=s[:a]+'''    private void showTab(int tab) {
        selectedTab=tab; showingSettings=tab==2;
        tourPage.setVisibility(tab==0?View.VISIBLE:View.GONE);
        suggestionsPage.setVisibility(tab==1?View.VISIBLE:View.GONE);
        settingsPage.setVisibility(tab==2?View.VISIBLE:View.GONE);
        if(tab==2 && !settingsOpened) {settingsOpened=true; settingsPage.post(()->settingsPage.scrollTo(0,0));}
        Button[] tabs={tourTab,suggestionsTab,settingsTab};
        for(int i=0;i<tabs.length;i++) {tabs[i].setSelected(i==tab); tabs[i].setTextColor(i==tab?NAVY:MUTED); tabs[i].setBackground(surface(i==tab?BLUE:Color.WHITE));}
        if(tab==1) suggestions.start(); else suggestions.stop();
        handler.removeCallbacks(rotateGallery); if(tab==0) handler.postDelayed(rotateGallery,7000);
    }
''' +s[b:]
s=s.replace('showingSettings=state.getBoolean("settings",false);','selectedTab=state.getInt("tab",0);')
s=s.replace('()->openPicker(false)','()->showTab(1)')
s=s.replace('        if(BuildConfig.DEBUG) button(row(browse),"Try a sample story",()->openPicker(true));\n','')
s=s.replace('        settingsPage=new ScrollView(this);','        suggestionsPage=new ScrollView(this); LinearLayout suggestionsRoot=page(suggestionsPage); logo(suggestionsRoot);\n        suggestions=new SuggestionsPanel(this,()->requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},4));\n        suggestionsRoot.addView(suggestions,new LinearLayout.LayoutParams(-1,-2));\n        settingsPage=new ScrollView(this);')
s=s.replace('tourTab=button(navigation,"Tour",()->showTab(false)); settingsTab=button(navigation,"Settings",()->showTab(true));','tourTab=button(navigation,"Tour",()->showTab(0)); suggestionsTab=button(navigation,"Suggestions",()->showTab(1)); settingsTab=button(navigation,"Settings",()->showTab(2));\n        scaleText(tourTab,14); scaleText(suggestionsTab,14); scaleText(settingsTab,14);')
s=s.replace('showTab(showingSettings);','showTab(selectedTab);')
s=s.replace('        if(request==1) {','        if(request==4) {suggestions.start(); return;}\n        if(request==1) {')
a=s.index('    private void openPicker(boolean test)'); b=s.index('    private String distanceLabel',a)
s=s[:a]+'''    private void showMarkerPicker() {
        java.util.List<TourEngine.Marker> markers=new ArrayList<>(TourService.nearbyMarkers);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Nearby markers").setNegativeButton("Close",null);
        if(markers.isEmpty()) dialog.setMessage("No markers within 1.5 km. Open Suggestions to explore farther afield.");
        else {
            String[] names=new String[markers.size()]; for(int i=0;i<markers.size();i++) names[i]=markers.get(i).title+"\\n"+distanceLabel(markers.get(i));
            dialog.setItems(names,(d,index)->showMarkerDetails(markers.get(index)));
        } dialog.show();
    }
''' +s[b:]
s=s.replace('marker.isTest()?"Dummy marker · play without GPS":"Location unavailable"','"Location unavailable"')
s='\n'.join(line for line in s.split('\n') if 'if(marker.isTest())' not in line)
s=s.replace('state.putBoolean("settings",showingSettings);','state.putInt("tab",selectedTab);')
s=s.replace('super.onResume(); handler.post(refresh);','super.onResume(); if(selectedTab==1) suggestions.start(); handler.post(refresh);')
s=s.replace('@Override public void onPause() {','@Override public void onPause() {suggestions.stop();')
s=s.replace('activityDestroyed=true;','activityDestroyed=true; suggestions.close();')
p.write_text(s)
p=root/'android/app/build.gradle'; s=p.read_text().replace('versionCode 8','versionCode 9').replace("versionName '0.6.1'","versionName '0.7.0'"); p.write_text(s)
p=root/'android/app/src/main/AndroidManifest.xml'; s=p.read_text().replace('    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"','    <uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"'); p.write_text(s)
p=root/'android/app/src/debug/assets/test_markers.json'; p.unlink()
