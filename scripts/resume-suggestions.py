from pathlib import Path
root=Path(__file__).resolve().parents[1]
j=root/'android/app/src/main/java/org/pasttracks'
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

