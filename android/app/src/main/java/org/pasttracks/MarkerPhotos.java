package org.pasttracks;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Fetch only pictures linked in this marker's official Atlas image section. */
final class MarkerPhotos {
    private final File directory;
    private final Context context;
    MarkerPhotos(Context context) {this.context=context.getApplicationContext(); directory=new File(context.getCacheDir(),"marker-photos"); directory.mkdirs();}
    static boolean bundled(String id) {return id.equals("5201010711")||id.equals("5201010663")||id.equals("5201011675");}
    static String source(String id) {
        return bundled(id)?"https://historicalcommission.harriscountytx.gov/Historical-Markers/Historical-Marker-Inventory/Marker-Details/"+Integer.parseInt(id.substring(5)):"https://atlas.thc.texas.gov/Details/"+id+"#atlasDetailsImages";
    }
    static String photoUrl(String html) {
        int start=html.indexOf("<div id=\"atlasDetailsImages\"");
        if(start<0) return null;
        int end=html.indexOf("</div>",start); if(end<0) return null;
        Matcher match=Pattern.compile("https://atlas\\.thc\\.texas\\.gov/atlasimg/[^\\\"\\s<>]+\\.(?:jpg|jpeg|png)",Pattern.CASE_INSENSITIVE).matcher(html.substring(start,end));
        return match.find()?match.group().replace("&amp;","&"):null;
    }
    private byte[] download(String url,int maximum) throws IOException {
        HttpsURLConnection connection=(HttpsURLConnection)new URL(url).openConnection();
        connection.setConnectTimeout(6000); connection.setReadTimeout(6000); connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent","textales/0.7 (Texas marker photo viewer)");
        try {
            if(connection.getResponseCode()!=200) throw new IOException("Photo source unavailable");
            try(InputStream in=connection.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[8192]; int n;
                while((n=in.read(buffer))!=-1) {if(out.size()+n>maximum) throw new IOException("Image too large"); out.write(buffer,0,n);}
                return out.toByteArray();
            }
        } finally {connection.disconnect();}
    }
    synchronized Bitmap load(String id) {
        if(!id.matches("[0-9]{10}")) return null;
        if(bundled(id)) try(InputStream in=context.getAssets().open("marker-photos/"+id+".jpg")) {return BitmapFactory.decodeStream(in);} catch(IOException ignored) {}
        File file=new File(directory,id+".jpg"), missing=new File(directory,id+".missing");
        Bitmap saved=BitmapFactory.decodeFile(file.getPath()); if(saved!=null) return saved;
        if(missing.exists() && System.currentTimeMillis()-missing.lastModified()<86400000) return null;
        try {
            String url=photoUrl(new String(download("https://atlas.thc.texas.gov/Details/"+id,1500000),StandardCharsets.UTF_8));
            if(url==null) {missing.createNewFile(); return null;}
            byte[] data=download(url,6000000);
            BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true; BitmapFactory.decodeByteArray(data,0,data.length,bounds);
            if(bounds.outWidth<=0 || bounds.outHeight<=0) return null;
            BitmapFactory.Options options=new BitmapFactory.Options(); options.inSampleSize=1;
            while(Math.max(bounds.outWidth,bounds.outHeight)/options.inSampleSize>800) options.inSampleSize*=2;
            Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length,options); if(bitmap==null) return null;
            try(OutputStream out=new FileOutputStream(file)) {bitmap.compress(Bitmap.CompressFormat.JPEG,84,out);}
            trim(); return bitmap;
        } catch(IOException | RuntimeException error) {return null;}
    }
    private void trim() {
        File[] files=directory.listFiles(); if(files==null) return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified)); long bytes=0;
        for(File f:files) bytes+=f.length();
        for(File f:files) if(bytes>8000000 || files.length>500 && System.currentTimeMillis()-f.lastModified()>86400000) {long size=f.length(); if(f.delete()) bytes-=size;}
    }
}
