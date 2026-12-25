package com.rawnacc.aftertone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OnlineActivity extends Activity {
    private static final int BG=0xff141219,PANEL=0xff25212b,INK=0xfffaf7f1,DIM=0xffb5adbf,ACCENT=0xfff5a661;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout root,results;
    private TextView nowTitle,nowArtist,nowStatus,nowTime,resultStatus;
    private EditText query;
    private SeekBar seek;
    private Button play,stop,search;
    private boolean dragging,destroyed;
    private int request;
    private JSONObject playlists=new JSONObject();
    private String currentPlaylist;
    private final Runnable tick=new Runnable(){public void run(){drawPlayer();ui.postDelayed(this,500);}};
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        try{playlists=new JSONObject(getPreferences(MODE_PRIVATE).getString("online_playlists","{}"));}catch(Exception ignored){}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(16),dp(22),dp(28));
        scroll.addView(root);setContentView(scroll);
        Button back=button("‹  Offline library",false);back.setOnClickListener(v->finish());root.addView(back);
        root.addView(label("AFTERTONE INDEPENDENT",12,ACCENT,true));
        root.addView(label("Find your sound.",32,INK,true));
        root.addView(label("Search recordings marked public domain or CC0. Verify the original source before streaming. No Spotify account needed.",14,DIM,false));

        LinearLayout playerPanel=panel();
        playerPanel.addView(label("NOW PLAYING",11,ACCENT,true));
        nowTitle=label("Nothing playing",20,INK,true);playerPanel.addView(nowTitle);
        nowArtist=label("",14,DIM,false);playerPanel.addView(nowArtist);
        nowStatus=label("Choose a verified recording",13,DIM,false);playerPanel.addView(nowStatus);
        seek=new SeekBar(this);seek.setMax(1000);seek.setProgressTintList(ColorStateList.valueOf(ACCENT));seek.setThumbTintList(ColorStateList.valueOf(ACCENT));playerPanel.addView(seek);
        nowTime=label("0:00 / 0:00",12,DIM,false);nowTime.setGravity(Gravity.CENTER);playerPanel.addView(nowTime);
        LinearLayout controls=row();play=button("Play",true);stop=button("Stop",false);addWeighted(controls,play);addWeighted(controls,stop);playerPanel.addView(controls);
        play.setOnClickListener(v->command(OnlinePlaybackService.TOGGLE,0));stop.setOnClickListener(v->command(OnlinePlaybackService.STOP,0));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){dragging=true;}
            public void onProgressChanged(SeekBar b,int p,boolean user){if(user){OnlinePlaybackService.Snapshot s=OnlinePlaybackService.snapshot();nowTime.setText(OpenTrack.time((long)s.dur*p/1000)+" / "+OpenTrack.time(s.dur));}}
            public void onStopTrackingTouch(SeekBar b){dragging=false;OnlinePlaybackService.Snapshot s=OnlinePlaybackService.snapshot();command(OnlinePlaybackService.SEEK,(int)((long)s.dur*b.getProgress()/1000));}
        });
        root.addView(playerPanel);

        root.addView(label("Discover music",22,INK,true));
        query=new EditText(this);query.setSingleLine();query.setTextColor(INK);query.setHintTextColor(DIM);query.setHint("Search piano, jazz, classical…");
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);query.setTextSize(15);query.setPadding(dp(14),dp(12),dp(14),dp(12));
        query.setBackground(round(PANEL,12));root.addView(query,new LinearLayout.LayoutParams(-1,dp(54)));
        LinearLayout actions=row();search=button("Search",true);Button savedBtn=button("My playlists",false);
        addWeighted(actions,search);addWeighted(actions,savedBtn);root.addView(actions);
        search.setOnClickListener(v->startSearch());savedBtn.setOnClickListener(v->choosePlaylist());
        query.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){startSearch();return true;}return false;});
        LinearLayout suggestions=row();for(String term:new String[]{"Piano","Jazz","Classical"}){Button b=button(term,false);addWeighted(suggestions,b);b.setOnClickListener(v->{query.setText(term);startSearch();});}root.addView(suggestions);
        resultStatus=label("Search the Openverse catalogue to start.",13,DIM,false);root.addView(resultStatus);
        results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);root.addView(results);
        root.addView(label("Metadata search: Openverse. The individual source determines rights and availability. No music is bundled or downloaded.",12,DIM,false));
        drawPlayer();
    }
    @Override protected void onStart(){super.onStart();ui.removeCallbacks(tick);ui.post(tick);}
    @Override protected void onStop(){ui.removeCallbacks(tick);super.onStop();}
    @Override protected void onDestroy(){destroyed=true;++request;worker.shutdownNow();ui.removeCallbacksAndMessages(null);super.onDestroy();}
    private void startSearch(){
        String q=query.getText().toString().trim();
        if(q.isEmpty()){resultStatus.setText("Enter a track, composer or genre.");return;}
        if(q.length()>120){resultStatus.setText("Use a shorter search phrase.");return;}
        currentPlaylist=null;int ticket=++request;results.removeAllViews();
        resultStatus.setText("Searching public-domain and CC0 metadata…");search.setEnabled(false);
        try{((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);}catch(Exception ignored){}
        worker.execute(()->{
            List<OpenTrack> list=new ArrayList<>();String error=null;HttpURLConnection c=null;
            try{
                URL endpoint=new URL("https://api.openverse.org/v1/audio/?q="+Uri.encode(q)+"&license=cc0,pdm&category=music&mature=false&filter_dead=true&page_size=20");
                c=(HttpURLConnection)endpoint.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(15000);
                c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","AftertoneIndependent/1.0");
                int code=c.getResponseCode();
                if(code==429)error="The search service is busy. Wait a minute and try again.";
                else if(code!=200)error="The catalogue returned HTTP "+code+". Try again later.";
                else{
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1800000)throw new Exception("Response too large");out.write(b,0,n);}}
                    JSONObject j=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
                    JSONArray arr=j.optJSONArray("results");
                    if(arr!=null)for(int i=0;i<arr.length()&&i<20;i++){OpenTrack t=OpenTrack.parse(arr.optJSONObject(i));if(t!=null)list.add(t);}
                }
            }catch(Exception e){error="Could not reach the catalogue. Check your internet and retry.";}finally{if(c!=null)c.disconnect();}
            String message=error;
            ui.post(()->{if(destroyed||ticket!=request)return;search.setEnabled(true);results.removeAllViews();
                if(message!=null){resultStatus.setText(message);return;}
                resultStatus.setText(list.isEmpty()?"No eligible public-domain/CC0 recordings found. Try another query.":list.size()+" eligible metadata results · review source before playing");
                for(OpenTrack t:list)renderTrack(t,null);
            });
        });
    }
    private void renderTrack(OpenTrack t,String playlist){
        LinearLayout box=panel();
        box.addView(label(t.title,18,INK,true));
        box.addView(label(t.creator+" · "+t.source,13,DIM,false));
        box.addView(label(t.licenseLabel()+(t.duration>0?" · "+OpenTrack.time(t.duration):""),12,ACCENT,true));
        LinearLayout controls=row();Button details=button("Review & play",true),save=button(playlist==null?"Save":"Remove",false);
        addWeighted(controls,details);addWeighted(controls,save);box.addView(controls);results.addView(box);
        details.setOnClickListener(v->review(t));
        save.setOnClickListener(v->{if(playlist==null)saveToPlaylist(t);else removeFromPlaylist(playlist,t);});
    }
    private void review(OpenTrack t){
        final boolean[] reviewed={false};
        String details=t.creator+"\nSource: "+t.source+"\nCatalogue mark: "+t.licenseLabel()+"\n\nOpen the original source. Confirm that both the recording and the underlying music are public domain or CC0, and that direct streaming is permitted. If the rights are uncertain, cancel. Openverse metadata is not a rights guarantee.";
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(t.title).setMessage(details)
            .setNegativeButton("Cancel",null).setNeutralButton("Open source",null).setPositiveButton("Verified · Play",null).create();
        dialog.setOnShowListener(v->{
            Button confirm=dialog.getButton(AlertDialog.BUTTON_POSITIVE);confirm.setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x->{if(openSource(t.page)){reviewed[0]=true;confirm.setEnabled(true);}});
            confirm.setOnClickListener(x->{
                if(!reviewed[0])return;
                new AlertDialog.Builder(this).setTitle("Confirm recording rights")
                    .setMessage("I checked the source and confirmed the recording and composition are public domain or CC0, and the source allows playback.")
                    .setNegativeButton("Cancel",null).setPositiveButton("I verified · Play",(d,w)->{dialog.dismiss();stream(t);}).show();
            });
        });dialog.show();
    }
    private boolean openSource(String url){
        if(!OpenTrack.https(url))return false;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));return true;}
        catch(Exception e){Toast.makeText(this,"No browser available to review the source.",Toast.LENGTH_SHORT).show();return false;}
    }
    private void stream(OpenTrack t){
        Intent i=new Intent(this,OnlinePlaybackService.class).setAction(OnlinePlaybackService.START);
        i.putExtra("track",t.raw.toString());i.putExtra("rightsVerified",true);
        try{startForegroundService(i);}catch(Exception e){Toast.makeText(this,"Could not start playback service.",Toast.LENGTH_LONG).show();}
    }
    private void command(String action,int position){
        if(!OnlinePlaybackService.snapshot().active)return;
        try{startService(new Intent(this,OnlinePlaybackService.class).setAction(action).putExtra("position",position));}catch(Exception ignored){}
    }
    private void drawPlayer(){
        OnlinePlaybackService.Snapshot s=OnlinePlaybackService.snapshot();
        nowTitle.setText(s.title);nowArtist.setText(s.artist);nowStatus.setText(s.status);
        play.setText(s.playing?"Pause":"Play");play.setEnabled(s.ready&&s.active);stop.setEnabled(s.active);seek.setEnabled(s.ready&&s.dur>0);
        if(!dragging){seek.setProgress(s.dur>0?(int)((long)s.pos*1000/s.dur):0);nowTime.setText(OpenTrack.time(s.pos)+" / "+OpenTrack.time(s.dur));}
    }
    private String[] playlistNames(){ArrayList<String> list=new ArrayList<>();Iterator<String> it=playlists.keys();while(it.hasNext())list.add(it.next());return list.toArray(new String[0]);}
    private void persist(){getPreferences(MODE_PRIVATE).edit().putString("online_playlists",playlists.toString()).apply();}
    private void choosePlaylist(){
        String[] names=playlistNames();new AlertDialog.Builder(this).setTitle("Online playlists").setItems(names,(d,w)->showPlaylist(names[w]))
            .setNeutralButton("New playlist",(d,w)->newPlaylist(null)).setNegativeButton("Cancel",null).show();
    }
    private void saveToPlaylist(OpenTrack t){
        String[] names=playlistNames();if(names.length==0){newPlaylist(t);return;}
        new AlertDialog.Builder(this).setTitle("Save to playlist").setItems(names,(d,w)->addTrack(names[w],t))
            .setNeutralButton("New playlist",(d,w)->newPlaylist(t)).setNegativeButton("Cancel",null).show();
    }
    private void newPlaylist(OpenTrack track){
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Playlist name");
        new AlertDialog.Builder(this).setTitle("New online playlist").setView(input).setNegativeButton("Cancel",null)
            .setPositiveButton("Create",(d,w)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()||name.length()>64){Toast.makeText(this,"Enter a short playlist name.",Toast.LENGTH_SHORT).show();return;}
                if(!playlists.has(name))try{playlists.put(name,new JSONArray());}catch(Exception ignored){}
                persist();if(track!=null)addTrack(name,track);else showPlaylist(name);
            }).show();
    }
    private void addTrack(String name,OpenTrack t){
        JSONArray arr=playlists.optJSONArray(name);if(arr==null)return;
        for(int i=0;i<arr.length();i++){JSONObject j=arr.optJSONObject(i);if(j!=null&&t.id.equals(j.optString("id"))){Toast.makeText(this,"Already saved",Toast.LENGTH_SHORT).show();return;}}
        arr.put(t.raw);persist();Toast.makeText(this,"Saved to "+name,Toast.LENGTH_SHORT).show();
    }
    private void showPlaylist(String name){
        currentPlaylist=name;++request;search.setEnabled(true);results.removeAllViews();JSONArray arr=playlists.optJSONArray(name);
        resultStatus.setText(name+" · "+(arr==null?0:arr.length())+" saved recordings");
        if(arr==null||arr.length()==0){results.addView(label("Search and save recordings to build your playlist.",14,DIM,false));return;}
        for(int i=0;i<arr.length();i++){OpenTrack t=OpenTrack.parse(arr.optJSONObject(i));if(t!=null)renderTrack(t,name);}
    }
    private void removeFromPlaylist(String name,OpenTrack t){
        JSONArray arr=playlists.optJSONArray(name);if(arr==null)return;
        for(int i=arr.length()-1;i>=0;i--){JSONObject j=arr.optJSONObject(i);if(j!=null&&t.id.equals(j.optString("id")))arr.remove(i);}
        persist();showPlaylist(name);
    }
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout panel(){LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(16),dp(12),dp(16),dp(12));p.setBackground(round(PANEL,16));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(10),0,dp(4));p.setLayoutParams(lp);return p;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private void addWeighted(LinearLayout l,Button b){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(3),dp(6),dp(3),dp(6));l.addView(b,lp);}
    private TextView label(String text,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(5),0,dp(5));if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private Button button(String text,boolean accent){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(accent?Color.BLACK:INK);b.setBackground(round(accent?ACCENT:0xff39333f,12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(0,dp(7),0,dp(7));b.setLayoutParams(lp);return b;}
}