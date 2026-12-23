package com.pamin.captureflow;

import android.content.*;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.provider.MediaStore;
import org.json.JSONArray;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Shots {
    private static final String PREFS = "captureflow_shots";
    static synchronized Uri save(Context c, Bitmap image, String kind) throws IOException {
        String filename = "CaptureFlow_" + kind + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".png";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CaptureFlow");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = c.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if(uri == null) throw new IOException("Could not create image");
        try {
            try(OutputStream out = c.getContentResolver().openOutputStream(uri)) {
                if(out == null || !image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Could not write image");
            }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0);
            c.getContentResolver().update(uri, values, null, null);
            ArrayList<Uri> list = list(c); list.add(0, uri); store(c,list);
            return uri;
        } catch(Exception e) {
            c.getContentResolver().delete(uri,null,null);
            throw new IOException(e);
        }
    }
    static synchronized ArrayList<Uri> list(Context c) {
        ArrayList<Uri> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences(PREFS,0).getString("images","[]"));
            for(int i=0;i<a.length();i++) out.add(Uri.parse(a.getString(i)));
        } catch(Exception ignored) {}
        return out;
    }
    private static void store(Context c, ArrayList<Uri> list) {
        JSONArray a = new JSONArray();
        for(Uri uri : list) a.put(uri.toString());
        c.getSharedPreferences(PREFS,0).edit().putString("images",a.toString()).apply();
    }
    static synchronized void delete(Context c, Uri uri) {
        c.getContentResolver().delete(uri,null,null);
        ArrayList<Uri> list=list(c); list.remove(uri); store(c,list);
    }
    static Bitmap read(Context c, Uri uri, int maxSide) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),uri), (decoder, info, source) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int w=info.getSize().getWidth(), h=info.getSize().getHeight();
            double scale=Math.min(1.0, Math.min((double)maxSide/Math.max(w,h), Math.sqrt(20000000.0/((double)w*h))));
            if(scale<1) decoder.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
        });
    }
}
