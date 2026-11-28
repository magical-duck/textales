package org.pasttracks;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.*;

public final class DebugLog {
    private static final DebugBuffer buffer=new DebugBuffer(500);
    private static final ExecutorService writer=Executors.newSingleThreadExecutor();
    private static File directory;
    private DebugLog() {}
    public static synchronized void initialize(Context context) {
        if(!BuildConfig.DEBUG || directory!=null) return;
        directory=new File(context.getFilesDir(),"diagnostics");
        event("APP_START","version="+BuildConfig.VERSION_NAME+" device="+Build.MANUFACTURER+" "+Build.MODEL+" sdk="+Build.VERSION.SDK_INT);
    }
    public static synchronized void event(String name,String detail) {
        if(!BuildConfig.DEBUG) return;
        String line=Instant.now()+" elapsed_ms="+SystemClock.elapsedRealtime()+" "+name+" "+detail.replace('\n',' ');
        buffer.add(line); Log.i("textales",line);
        File dir=directory;
        if(dir==null) return;
        writer.execute(()->{
            try {
                if(!dir.exists() && !dir.mkdirs()) return;
                File current=new File(dir,"current.log");
                if(current.length()>262144) {
                    File previous=new File(dir,"previous.log");
                    if(previous.exists() && !previous.delete()) return;
                    if(!current.renameTo(previous)) return;
                }
                try(Writer out=new OutputStreamWriter(new FileOutputStream(current,true),StandardCharsets.UTF_8)) { out.write(line+"\n"); }
            } catch(IOException e) { Log.w("textales","Could not persist diagnostics: "+e.getClass().getSimpleName()); }
        });
    }
    public static String snapshot() {
        return "textales "+BuildConfig.VERSION_NAME+" diagnostics\nLocation coordinates, home address and marker text are omitted.\n\n"+buffer.snapshot();
    }
}
