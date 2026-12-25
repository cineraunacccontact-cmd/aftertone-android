package com.rawnacc.aftertone;

import android.net.Uri;
import org.json.JSONObject;
import java.util.Locale;

/** Metadata only. No audio is accessed until the user verifies rights and taps Play. */
final class OpenTrack {
    final String id, title, creator, license, source, page, url, licenseUrl;
    final long duration;
    final JSONObject raw;
    private OpenTrack(JSONObject j) {
        raw=j;
        id=j.optString("id","");
        title=nice(j,"title","Untitled recording");
        creator=nice(j,"creator","Unknown creator");
        license=j.optString("license","").toLowerCase(Locale.ROOT);
        source=nice(j,"source","Openverse");
        page=j.optString("foreign_landing_url","");
        url=j.optString("url","");
        licenseUrl=j.optString("license_url","");
        duration=Math.max(0,j.optLong("duration",0));
    }
    private static String nice(JSONObject j,String key,String fallback) {
        String s=j.optString(key,"").trim();
        return s.isEmpty() || s.equals("null") ? fallback : s;
    }
    static boolean https(String s) {
        if(s==null || s.length()>3000) return false;
        try {
            Uri u=Uri.parse(s);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null
                && !u.getHost().isEmpty() && u.getUserInfo()==null;
        } catch(Exception e) { return false; }
    }
    static OpenTrack parse(JSONObject j) {
        if(j==null || !"music".equalsIgnoreCase(j.optString("category","")) || j.optBoolean("mature",false))return null;
        OpenTrack t=new OpenTrack(j);
        // No conventional copyrighted or CC BY/NC/SA media are eligible.
        if(!"cc0".equals(t.license) && !"pdm".equals(t.license))return null;
        if(t.id.isEmpty() || t.id.length()>100 || !https(t.url) || !https(t.page))return null;
        return t;
    }
    String licenseLabel(){return "cc0".equals(license) ? "CC0" : "Public Domain Mark";}
    static String time(long ms){
        long s=Math.max(0,ms/1000);
        return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);
    }
}