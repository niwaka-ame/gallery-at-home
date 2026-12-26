package org.galleryathome.tv;

import android.content.res.AssetManager;
import java.io.*;
import java.util.*;
import org.json.*;

final class Catalogue {
    static final class Work {
        final String id, title, artist, date, medium, note, room, section, genre, museum, place,
                accession, credit, source, record, photo, licence, terms, web, large, provider,
                recordType;
        final int w, h, roomNo;
        final long bytes;
        Work(JSONObject v) throws JSONException {
            id = v.getString("id");
            title = v.getString("title");
            artist = v.getString("artist");
            date = v.getString("date");
            medium = v.getString("medium");
            note = v.getString("looking_note");
            roomNo = v.getInt("room_no");
            room = v.getString("room");
            section = v.getString("section");
            genre = v.getString("genre");
            museum = v.getString("museum");
            place = v.getString("museum_name") + ", " + v.getString("city");
            accession = v.getString("accession_number");
            credit = v.getString("credit_line");
            source = v.getString("image_source_url");
            record = v.getString("record_url");
            provider = v.getString("image_source");
            recordType = v.getString("record_source");
            photo = v.getString("photographer");
            licence = v.getString("rights");
            terms = v.getString("rights_url");
            web = v.getString("web");
            large = v.getString("large");
            w = v.getInt("w");
            h = v.getInt("h");
            bytes = v.getLong("bytes");
        }
    }
    static final class Route {
        final String title, desc, cover;
        final List<String> ids;
        Route(String t, String d, String c, List<String> works) {
            title = t;
            desc = d;
            cover = c;
            ids = Collections.unmodifiableList(new ArrayList<>(works));
        }
        Route(JSONObject j) throws JSONException {
            title = j.getString("title");
            desc = j.getString("desc");
            cover = j.getString("cover");
            JSONArray a = j.getJSONArray("ids");
            List<String> l = new ArrayList<>();
            for (int k = 0; k < a.length(); k++) l.add(a.getString(k));
            ids = Collections.unmodifiableList(l);
        }
    }
    final Map<String, Work> works = new LinkedHashMap<>();
    final List<List<Route>> groups = new ArrayList<>();
    final String hero;
    Catalogue(AssetManager assets) throws Exception {
        StringBuilder sb = new StringBuilder(1750000);
        try (Reader r = new InputStreamReader(assets.open("collection.json"), "UTF-8")) {
            char[] buf = new char[32768];
            for (int n; (n = r.read(buf)) >= 0;) sb.append(buf, 0, n);
        }
        JSONObject j = new JSONObject(sb.toString());
        hero = j.getString("hero");
        JSONArray art = j.getJSONArray("works");
        for (int i = 0; i < art.length(); i++) {
            Work w = new Work(art.getJSONObject(i));
            works.put(w.id, w);
        }
        JSONArray g = j.getJSONArray("groups");
        for (int i = 0; i < g.length(); i++) {
            JSONArray a = g.getJSONArray(i);
            List<Route> routes = new ArrayList<>();
            for (int k = 0; k < a.length(); k++) routes.add(new Route(a.getJSONObject(k)));
            groups.add(Collections.unmodifiableList(routes));
        }
    }
}
