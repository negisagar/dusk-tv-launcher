package io.github.lostininaka.weatherglance;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Open-Meteo over plain HTTP: current conditions for one point, and the place search. No key, no account,
 * no attribution string to display. Every call blocks, so the caller runs it off the main thread.
 */
final class OpenMeteo {
    private static final String CURRENT = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,is_day,relative_humidity_2m"
            + ",precipitation_probability,snowfall&timezone=auto";
    private static final String AIR_QUALITY = "https://air-quality-api.open-meteo.com/v1/air-quality"
            + "?latitude=%.4f&longitude=%.4f&current=us_aqi,pm2_5,pm10&timezone=auto";
    private static final String SEARCH = "https://geocoding-api.open-meteo.com/v1/search"
            + "?count=6&language=en&format=json&name=%s";

    private OpenMeteo() {}

    /** Temperature and weather code right now; null when the answer has no current reading. */
    static Now current(double lat, double lon) throws IOException {
        JSONObject answer;
        try {
            answer = new JSONObject(get(String.format(Locale.US, CURRENT, lat, lon)));
        } catch (org.json.JSONException e) {
            return null;
        }
        JSONObject cur = answer.optJSONObject("current");
        if (cur == null || !cur.has("temperature_2m")) return null;
        int code = cur.optInt("weather_code", -1);
        int chance = cur.has("precipitation_probability") ? cur.optInt("precipitation_probability", -1) : -1;
        // There is no snow probability in the API. Snowfall of the current reading, or a snow code, is the only
        // honest evidence we have, so without one of those the add-on publishes no snow chance at all.
        double snowfall = cur.optDouble("snowfall", 0.0);
        int snowChance = (chance >= 0 && (Conditions.isSnow(code) || snowfall > 0.0)) ? chance : -1;
        int[] aq = airQuality(lat, lon);
        return new Now((int) Math.round(cur.optDouble("temperature_2m", Double.NaN)),
                code, cur.optInt("is_day", 1) == 1,
                cur.has("relative_humidity_2m") ? cur.optInt("relative_humidity_2m", -1) : -1,
                chance, snowChance, aq[0], aq[1], aq[2]);
    }

    /** Current US AQI, PM2.5, and PM10 for one point; {-1, -1, -1} if unavailable. */
    private static int[] airQuality(double lat, double lon) {
        int[] none = {-1, -1, -1};
        try {
            JSONObject answer = new JSONObject(get(String.format(Locale.US, AIR_QUALITY, lat, lon)));
            JSONObject cur = answer.optJSONObject("current");
            if (cur == null) return none;
            return new int[] {
                    roundedNonNeg(cur, "us_aqi"),
                    roundedNonNeg(cur, "pm2_5"),
                    roundedNonNeg(cur, "pm10")
            };
        } catch (IOException | org.json.JSONException ignored) {
            return none;
        }
    }

    private static int roundedNonNeg(JSONObject obj, String key) {
        if (!obj.has(key) || obj.isNull(key)) return -1;
        double val = obj.optDouble(key, Double.NaN);
        if (Double.isNaN(val) || val < 0.0) return -1;
        return (int) Math.round(val);
    }

    /** Places matching a name, best first; empty when nothing matches. */
    static List<Place> search(String query) throws IOException {
        List<Place> out = new ArrayList<>();
        JSONObject answer;
        try {
            answer = new JSONObject(get(String.format(Locale.US, SEARCH, URLEncoder.encode(query, "UTF-8"))));
        } catch (org.json.JSONException e) {
            return out;
        }
        JSONArray results = answer.optJSONArray("results");
        for (int i = 0; results != null && i < results.length(); i++) {
            JSONObject r = results.optJSONObject(i);
            if (r == null) continue;
            out.add(new Place(r.optString("name", ""), r.optString("admin1", ""),
                    r.optString("country", ""), r.optDouble("latitude", Double.NaN),
                    r.optDouble("longitude", Double.NaN)));
        }
        return out;
    }

    private static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        try {
            c.setConnectTimeout(8_000);
            c.setReadTimeout(10_000);
            c.setRequestProperty("Accept", "application/json");
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            return read(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = s.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    /** A reading as it is stored and published. {@code day} is Open-Meteo's is_day: the sun is up there. */
    static final class Now {
        final int celsius;
        final int code;
        final boolean day;

        /** Relative humidity in percent, or -1 when the API did not answer with it. */
        final int humidity;

        /** Chance of precipitation in percent, or -1 when the API did not answer with it. */
        final int precipChance;

        /** Chance of snow in percent: the same figure, but only when the forecast says snow. -1 otherwise. */
        final int snowChance;

        /** US Air Quality Index (0..500+), or -1 when unavailable. */
        final int aqi;

        /** PM2.5 in ug/m3 (rounded), or -1 when unavailable. */
        final int pm25;

        /** PM10 in ug/m3 (rounded), or -1 when unavailable. */
        final int pm10;

        Now(int celsius, int code, boolean day) {
            this(celsius, code, day, -1);
        }

        Now(int celsius, int code, boolean day, int humidity) {
            this(celsius, code, day, humidity, -1, -1);
        }

        Now(int celsius, int code, boolean day, int humidity, int precipChance, int snowChance) {
            this(celsius, code, day, humidity, precipChance, snowChance, -1, -1, -1);
        }

        Now(int celsius, int code, boolean day, int humidity, int precipChance, int snowChance,
                int aqi, int pm25, int pm10) {
            this.celsius = celsius;
            this.code = code;
            this.day = day;
            this.humidity = humidity;
            this.precipChance = precipChance;
            this.snowChance = snowChance;
            this.aqi = aqi;
            this.pm25 = pm25;
            this.pm10 = pm10;
        }
    }

    /** One place from the search: what the owner picks and what the provider remembers. */
    static final class Place {
        final String name, region, country;
        final double lat, lon;

        Place(String name, String region, String country, double lat, double lon) {
            this.name = name;
            this.region = region;
            this.country = country;
            this.lat = lat;
            this.lon = lon;
        }

        /** "Takizawa, Iwate, Japan" - the full name, minus anything the answer left empty. */
        String label() {
            StringBuilder b = new StringBuilder(name);
            for (String part : new String[] {region, country}) {
                if (part != null && !part.isEmpty() && !part.equals(name)) b.append(", ").append(part);
            }
            return b.toString();
        }
    }
}
