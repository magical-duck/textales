package org.pasttracks;

import java.util.*;
import java.util.regex.*;

/** Conservative reading guide: complete short facts, or a guide grounded in catalog topics. */
public final class ReadableHistory {
    private ReadableHistory() {}
    public static String summary(String title,String county,String source,String categories) {
        String cleaned=source.replaceAll("\\s+"," ").trim();
        cleaned=cleaned.replaceAll("(?i)\\bcirca\\b","around").replaceAll("(?i)\\bprior to\\b","before")
            .replaceAll("(?i)\\bsubsequently\\b","later").replaceAll("(?i)\\butilized\\b","used")
            .replaceAll("(?i)\\binterred\\b","buried").replaceAll("(?i)\\bedifice\\b","building")
            .replaceAll("(?i)\\bcommenced\\b","began").replaceAll("(?i)\\bapproximately\\b","about");
        // Avoid ambiguous pronouns, telegram-style fragments, long clauses and abbreviations.
        String[] sentences=cleaned.split("(?<=[.!?])\\s+(?=[A-Z\\\"])");
        for(int i=0;i<Math.min(5,sentences.length);i++) {
            String sentence=sentences[i].trim();
            int words=sentence.split("\\s+").length;
            if(words<7||words>30||sentence.length()>220||!sentence.endsWith(".")||sentence.contains(";")||sentence.contains("(")||sentence.contains(":")||sentence.contains("\"")||sentence.contains("--")||sentence.contains("\uFFFD")) continue;
            if(Pattern.compile("\\b(he|she|his|her|their|they|it|its)\\b",Pattern.CASE_INSENSITIVE).matcher(sentence).find()) continue;
            if(sentence.matches("(?i)^(in|on|during|with|near|following|because|elected|built|established|as|at|upon|after|before|while|once|although|since|by|unlike|known|located|born|named|initially|originally|until|when)\\b.*")) continue;
            if(sentence.equals(sentence.toUpperCase(Locale.US))||sentence.matches("(?i)^(he|she|it|they|his|her|its|their|these|those|this site|here|there|today|later|also|the following)\\b.*")) continue;
            if(sentence.matches(".*\\b(?:[A-Z]\\.|Rev\\.|Col\\.|Lt\\.|Gen\\.|Capt\\.|St\\.|Jr\\.|Sr\\.|ft\\.|mi\\.).*")) continue;
            Matcher verb=Pattern.compile("\\b(was|were|is|are|began|became|built|opened|founded|served|moved|grew|organized|established|purchased|donated|settled|arrived|died|married|worked|lived|bought|sold|named|dates|traces)\\b",Pattern.CASE_INSENSITIVE).matcher(sentence);
            if(!verb.find()||verb.start()==0) continue;
            // A source sentence that begins with a date or verb can still be a fragment.
            if(!Pattern.compile("^(This |The |A |An |[A-Z][a-z]+(?: [A-Z][a-z]+){0,4} )").matcher(sentence).find()) continue;
            return sentence+" "+theme(categories,county);
        }
        return "Learn about "+title.replace("\uFFFD","")+". This marker explores a part of "+county+" County's history. "+theme(categories,county);
    }
    private static String theme(String categories,String county) {
        String c=categories.toLowerCase(Locale.US);
        if(c.contains("cemetery")) return "This stop explores the community's burial history.";
        if(c.contains("railroad")) return "Discover the role of railroads in local history.";
        if(c.contains("educational")||c.contains("schools")) return "Discover the people and places behind local education.";
        if(c.contains("church")||c.contains("denomination")) return "Explore the community's religious history.";
        if(c.contains("houses")||c.contains("residence")) return "Discover the story behind this historic home.";
        if(c.contains("civil war")) return "Explore this place's connection to the Civil War.";
        if(c.contains("texas revolution")) return "Explore its connection to the Texas Revolution and Republic era.";
        if(c.contains("military")||c.contains("forts")) return "Explore this stop's place in military history.";
        if(c.contains("agriculture")) return "Discover the area's agricultural history.";
        if(c.contains("ranch")) return "Discover the area's ranching heritage.";
        if(c.contains("commercial")||c.contains("business")) return "Explore the businesses that shaped the area.";
        if(c.contains("design")||c.contains("buildings")) return "Take a closer look at the area's architectural history.";
        if(c.contains("cities")||c.contains("settlements")||c.contains("ghost towns")) return "Discover how this community became part of Texas history.";
        return "Open the full story to explore the people and events recorded on this marker.";
    }
}
