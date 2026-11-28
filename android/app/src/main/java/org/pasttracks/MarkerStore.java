package org.pasttracks;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;


/** Access only from the service's serial worker. */
public final class MarkerStore implements AutoCloseable {
    private final SQLiteDatabase db;
    public MarkerStore(Context context) throws IOException {
        File target=context.getDatabasePath("markers-20260823-v1.sqlite");
        synchronized(MarkerStore.class) {
        if (!target.exists()) {
            File parent=target.getParentFile();
            if(parent==null || (!parent.exists() && !parent.mkdirs())) throw new IOException("Cannot create marker storage");
            File temp=new File(parent,"markers-install.tmp");
            try(InputStream in=context.getAssets().open("markers.sqlite"); OutputStream out=new FileOutputStream(temp)) {
                byte[] buffer=new byte[65536]; int count;
                while((count=in.read(buffer))!=-1) out.write(buffer,0,count);
            }
            if(!temp.renameTo(target)) throw new IOException("Cannot finish marker installation");
        }
        }
        db=SQLiteDatabase.openDatabase(target.getPath(),null,SQLiteDatabase.OPEN_READONLY);
    }

    public List<TourEngine.Marker> nearby(double lat,double lon,double meters) {
        double dy=meters/111000, dx=TourEngine.longitudeDelta(lat,meters);
        List<TourEngine.Marker> found=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT id,title,text,county,lat,lon,categories FROM markers WHERE eligible=1 AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?",new String[]{""+(lat-dy),""+(lat+dy),""+(lon-dx),""+(lon+dx)})) {
            while(c.moveToNext()) {
                double a=c.getDouble(4),b=c.getDouble(5);
                if(TourEngine.distance(lat,lon,a,b)<=meters) found.add(new TourEngine.Marker(c.getString(0),c.getString(1),c.getString(2),c.getString(3),a,b,c.getString(6)));
            }
        }
        found.sort(Comparator.comparingDouble(m->TourEngine.distance(lat,lon,m.lat,m.lon)));
        return found;
    }
    public List<TourEngine.Marker> nearest(double lat,double lon,int limit) {
        return Suggestions.nearest(eligible(),lat,lon,limit);
    }
    public List<TourEngine.Marker> eligible() {
        List<TourEngine.Marker> found=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT id,title,text,county,lat,lon,categories FROM markers WHERE eligible=1",null)) {
            while(c.moveToNext()) found.add(new TourEngine.Marker(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getDouble(4),c.getDouble(5),c.getString(6)));
        }
        return found;
    }
    public void close() { db.close(); }
}
