package com.aicon.rihla;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Free/open travel data, no API keys:
 * - OpenStreetMap Nominatim for geocoding the destination
 * - Wikipedia REST summary for the destination cover + short info
 * Everything fetched is cached on-device so the tab works offline afterwards.
 */
public class Geo {
    private static final String UA = "Rihla/0.2 (com.aicon.rihla; contact: aicon4tech@gmail.com)";

    public interface GeoCallback { void done(double lat, double lon, String name); }

    public static void geocode(Context c, Model.Trip trip, GeoCallback cb) {
        new Thread(() -> {
            try {
                String q = URLEncoder.encode(trip.destination, "UTF-8");
                JSONObject o = new JSONObject(read(get("https://nominatim.openstreetmap.org/search?q=" + q + "&format=json&limit=1")));
                JSONArray arr = o.getJSONArray("results");
                if (arr.length() > 0) {
                    JSONObject r = arr.getJSONObject(0);
                    double lat = Double.parseDouble(r.getString("lat"));
                    double lon = Double.parseDouble(r.getString("lon"));
                    String name = r.optString("display_name", "");
                    trip.lat = lat; trip.lon = lon; trip.geoName = name;
                    Store.get(c).save();
                    cb.done(lat, lon, name);
                    return;
                }
            } catch (Exception ignored) { }
            cb.done(0, 0, null);
        }).start();
    }

    public static class Info {
        public String title = "";
        public String extract = "";
        public File image;
    }

    public interface InfoCallback { void done(Info info); }

    public static void destinationInfo(Context c, Model.Trip trip, InfoCallback cb) {
        File jsonCache = new File(c.getFilesDir(), "destinfo_" + trip.id + ".json");
        File imgCache = new File(c.getFilesDir(), "destcover_" + trip.id);
        new Thread(() -> {
            Info info = new Info();
            try {
                if (jsonCache.exists()) {
                    JSONObject o = new JSONObject(read(new FileInputStream(jsonCache)));
                    info.title = o.optString("title");
                    info.extract = o.optString("extract");
                    if (imgCache.exists()) info.image = imgCache;
                    cb.done(info);
                    return;
                }
                String q = URLEncoder.encode(trip.destination, "UTF-8");
                JSONObject o = new JSONObject(read(get("https://en.wikipedia.org/api/rest_v1/page/summary/" + q)));
                info.title = o.optString("title", trip.destination);
                info.extract = o.optString("extract", "");
                String img = null;
                // thumbnail first: the original can be many megabytes and we only show a cover
                if (o.has("thumbnail")) img = o.getJSONObject("thumbnail").optString("source");
                else if (o.has("originalimage")) img = o.getJSONObject("originalimage").optString("source");
                if (img != null && !img.isEmpty()) {
                    HttpURLConnection con = get(img);
                    InputStream in = con.getInputStream();
                    FileOutputStream fos = new FileOutputStream(imgCache);
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.close(); in.close();
                    info.image = imgCache;
                }
                JSONObject cache = new JSONObject();
                cache.put("title", info.title); cache.put("extract", info.extract);
                FileOutputStream fos = new FileOutputStream(jsonCache);
                fos.write(cache.toString().getBytes(StandardCharsets.UTF_8));
                fos.close();
            } catch (Exception ignored) { }
            cb.done(info);
        }).start();
    }

    private static HttpURLConnection get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setRequestProperty("User-Agent", UA);
        con.setConnectTimeout(10000);
        con.setReadTimeout(15000);
        return con;
    }

    private static String read(HttpURLConnection con) throws Exception {
        InputStream in = con.getInputStream();
        return readStream(in);
    }

    private static String read(FileInputStream in) throws Exception {
        return readStream(in);
    }

    /** Read all bytes first, then decode once: chunk-wise decoding splits multi-byte characters. */
    private static String readStream(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }
}
