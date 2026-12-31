package org.reddybrowser.mobile;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.net.URL;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;

/** Explicit, read-only URI grants. Never expose WebView files or a caller-supplied path. */
public final class SharedImage extends ContentProvider {
    private static final long LIFE=15*60_000L;
    private static final int MAX=12*1024*1024;
    private static File directory(Context c){return new File(c.getCacheDir(),"shared-images");}

    static void prune(Context c){
        File[] files=directory(c).listFiles();
        if(files!=null)for(File f:files)if(!fresh(f))f.delete();
    }
    private static boolean fresh(File f){
        long age=System.currentTimeMillis()-f.lastModified();
        return f.isFile() && age>=0 && age<LIFE;
    }
    static Uri publish(Context c,Bitmap bitmap) throws IOException {
        File dir=directory(c);
        if(!dir.isDirectory() && !dir.mkdirs())throw new IOException();
        prune(c);
        File f=new File(dir,UUID.randomUUID()+".png");
        try(FileOutputStream out=new FileOutputStream(f)){
            if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
        } catch(IOException e){f.delete();throw e;}
        new android.os.Handler(c.getMainLooper()).postDelayed(f::delete,LIFE);
        return new Uri.Builder().scheme("content").authority(c.getPackageName()+".images")
            .appendPath(f.getName()).build();
    }
    private File resolve(Uri uri){
        String name=uri.getLastPathSegment();
        if(name==null || uri.getPathSegments().size()!=1 || !name.matches("[0-9a-f-]{36}[.]png"))return null;
        File f=new File(directory(getContext()),name);
        return fresh(f)?f:null;
    }
    @Override public boolean onCreate(){return true;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        File f=resolve(uri);
        if(!"r".equals(mode)||f==null)throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri){return "image/png";}
    @Override public Cursor query(Uri uri,String[] cols,String where,String[] args,String sort){
        if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor result=new MatrixCursor(cols);
        File f=resolve(uri);
        if(f!=null){
            MatrixCursor.RowBuilder row=result.newRow();
            for(String col:cols){
                if(OpenableColumns.DISPLAY_NAME.equals(col))row.add("Image.png");
                else if(OpenableColumns.SIZE.equals(col))row.add(f.length());
                else row.add(null);
            }
        }
        return result;
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}

    // Fetch only after a user action. No WebView credentials, referrer, or redirect following.
    static HttpsURLConnection connection(String url)throws IOException{
        if(!Navigation.allowed(url))throw new IOException();
        HttpsURLConnection conn=(HttpsURLConnection)new URL(url).openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(8000);
        return conn;
    }
    static Bitmap fetch(String url)throws IOException{
        HttpsURLConnection conn=connection(url);
        try {
            if(conn.getResponseCode()!=200 || conn.getContentLengthLong()>MAX)throw new IOException();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream stream=conn.getInputStream()){
                byte[] buf=new byte[16384];
                int n;
                while((n=stream.read(buf))!=-1){
                    if(out.size()+n>MAX)throw new IOException();
                    out.write(buf,0,n);
                }
            }
            byte[] data=out.toByteArray();
            BitmapFactory.Options o=new BitmapFactory.Options();
            o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,o);
            if(o.outWidth<=0||o.outHeight<=0||o.outWidth>16384||o.outHeight>16384)throw new IOException();
            o.inJustDecodeBounds=false;
            o.inSampleSize=1;
            while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>2048)o.inSampleSize*=2;
            Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);
            if(b==null)throw new IOException();
            return b;
        }finally{conn.disconnect();}
    }
}
