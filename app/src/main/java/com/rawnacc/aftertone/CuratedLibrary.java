package com.rawnacc.aftertone;

import android.net.Uri;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Manually reviewed metadata: historical compositions and CC0 source recordings.
 *  No audio is bundled. The source page remains visible before playback. */
final class CuratedLibrary {
    private static final String[][] RECORDS={
        {"chopin-waltz-64-1","Waltz in D-flat major, Op. 64 No. 1","Frédéric Chopin","Waltz_Op._64_no._1_in_D_flat_major.mp3","107","piano classical romantic waltz"},
        {"chopin-nocturne-9-2","Nocturne in E-flat major, Op. 9 No. 2","Frédéric Chopin","Nocturne_Op._9_no._2_in_E_flat_major.mp3","277","piano classical romantic calm relaxing"},
        {"chopin-nocturne-62-1","Nocturne in B major, Op. 62 No. 1","Frédéric Chopin · Olga Gurevich","Frederic_Chopin_-_nocturne_no._1_in_b_major,_op._62.oga","380","piano classical romantic calm"},
        {"bach-italian-presto","Italian Concerto, BWV 971 — Presto","Johann Sebastian Bach","J._S._Bach_-_Italian_Concerto,_BWV._971_-_3._Presto.ogg","218","piano classical baroque energetic"},
        {"bach-english-suite-3","English Suite No. 3, BWV 808","Johann Sebastian Bach","J._S._Bach_-_English_Suite_no._3,_BWV_808.ogg","1145","piano classical baroque suite"},
        {"beethoven-pathetique-adagio","Pathétique Sonata — Adagio cantabile","Ludwig van Beethoven · Paul Pitman","Beethoven,_Sonata_No._8_in_C_Minor_Pathetique,_Op._13_-_II._Adagio_cantabile.ogg","298","piano classical calm relaxing"},
        {"clementi-sonatina-allegro","Sonatina Op. 36 No. 1 — Allegro","Muzio Clementi · Alessio Cesaroni","Clementi,_Sonatina_N.1_-_1_Mov._Allegro.ogg","45","piano classical sonatina"}
    };
    private static String normalize(String value){
        return Normalizer.normalize(value,Normalizer.Form.NFD)
            .replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();
    }
    private static String mediaUrl(String filename) throws Exception {
        byte[] hash=MessageDigest.getInstance("MD5").digest(filename.getBytes(StandardCharsets.UTF_8));
        String prefix=String.format(Locale.ROOT,"%02x",hash[0]&255);
        return "https://upload.wikimedia.org/wikipedia/commons/"+prefix.substring(0,1)+"/"+prefix+"/"+Uri.encode(filename);
    }
    private static OpenTrack item(String[] e){
        try {
            JSONObject j=new JSONObject();
            j.put("id",e[0]); j.put("title",e[1]); j.put("creator",e[2]);
            j.put("source","Wikimedia Commons / Musopen");
            j.put("category","music");j.put("mature",false);j.put("license","cc0");
            j.put("license_url","https://creativecommons.org/publicdomain/zero/1.0/");
            j.put("foreign_landing_url","https://commons.wikimedia.org/wiki/File:"+Uri.encode(e[3]));
            j.put("url",mediaUrl(e[3]));j.put("duration",Long.parseLong(e[4])*1000L);
            return OpenTrack.parse(j);
        } catch(Exception ignored){return null;}
    }
    static List<OpenTrack> search(String query){
        ArrayList<OpenTrack> results=new ArrayList<>();
        String term=normalize(query);
        for(String[] e:RECORDS){
            String index=normalize(e[1]+" "+e[2]+" "+e[5]);
            boolean matches=true;
            if(!term.isEmpty())for(String word:term.split(" "))if(!index.contains(word)){matches=false;break;}
            if(matches){OpenTrack t=item(e);if(t!=null)results.add(t);}
        }
        return results;
    }
    static OpenTrack approved(String id){
        for(String[] e:RECORDS)if(e[0].equals(id))return item(e);
        return null;
    }
}
