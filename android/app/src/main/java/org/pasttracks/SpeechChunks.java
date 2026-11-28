package org.pasttracks;

import java.util.*;

public final class SpeechChunks {
    private SpeechChunks() {}
    public static List<String> split(String text,int limit) {
        if(limit<20) throw new IllegalArgumentException("Speech limit too small");
        List<String> chunks=new ArrayList<>();
        String rest=text.trim();
        while(rest.length()>limit) {
            int end=rest.lastIndexOf(". ",limit-1);
            if(end<limit/2) end=rest.lastIndexOf(' ',limit);
            if(end<=0) end=limit;
            else if(rest.charAt(end)=='.') end++;
            chunks.add(rest.substring(0,end).trim()); rest=rest.substring(end).trim();
        }
        if(!rest.isEmpty()) chunks.add(rest);
        return chunks;
    }
}
