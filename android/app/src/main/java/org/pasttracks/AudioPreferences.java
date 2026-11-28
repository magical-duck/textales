package org.pasttracks;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.*;

final class AudioPreferences {
    static SharedPreferences get(Context context) { return context.getSharedPreferences("settings",Context.MODE_PRIVATE); }
    static float volume(Context context,String key) { return get(context).getInt(key,100)/100f; }
    static List<Voice> voices(TextToSpeech tts) {
        List<Voice> available=new ArrayList<>();
        if(tts.getVoices()!=null) for(Voice voice:tts.getVoices()) {
            if(voice.getLocale().getLanguage().equals("en") && !voice.isNetworkConnectionRequired()
                && (voice.getFeatures()==null || !voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))) available.add(voice);
        }
        available.sort(Comparator.comparing(Voice::getName));
        return available;
    }
    static boolean applyVoice(Context context,TextToSpeech tts) {
        List<Voice> available=voices(tts); Voice selected=null;
        String preferred=get(context).getString("voice","");
        for(Voice voice:available) {
            if(voice.getName().equals(preferred)) return tts.setVoice(voice)==TextToSpeech.SUCCESS;
            if(selected==null || voice.getQuality()>selected.getQuality()) selected=voice;
        }
        return selected!=null && tts.setVoice(selected)==TextToSpeech.SUCCESS;
    }
    static int sound(Context context) {
        switch(get(context).getInt("sound",0)) {
            case 1: return R.raw.soft_bell;
            case 2: return R.raw.bright_chime;
            default: return R.raw.marker_chime;
        }
    }
}
