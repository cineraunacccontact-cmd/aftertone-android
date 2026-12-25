package com.rawnacc.aftertone;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.*;
import android.widget.Toast;
import org.json.JSONObject;

public class OnlinePlaybackService extends Service {
    static final String START="aftertone.online.START", TOGGLE="aftertone.online.TOGGLE", STOP="aftertone.online.STOP", SEEK="aftertone.online.SEEK";
    static final class Snapshot {
        final String title,artist,status; final int pos,dur; final boolean playing,ready,active;
        Snapshot(String t,String a,String s,int p,int d,boolean pl,boolean r,boolean ac){
            title=t;artist=a;status=s;pos=p;dur=d;playing=pl;ready=r;active=ac;
        }
    }
    private static volatile Snapshot snap=new Snapshot("Nothing playing","","Choose a verified recording",0,0,false,false,false);
    static Snapshot snapshot(){return snap;}
    private static final String CHANNEL="online_music"; private static final int NOTIFY=662;
    private MediaPlayer player; private MediaSession session; private AudioManager audio;
    private AudioFocusRequest focus; private boolean hasFocus,ready,finished,active;
    private OpenTrack track; private String status="Starting...";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable ticker=new Runnable(){public void run(){if(active){publish();handler.postDelayed(this,500);}}};
    private final BroadcastReceiver noisy=new BroadcastReceiver(){public void onReceive(Context c,Intent i){pause();}};
    @Override public void onCreate(){
        super.onCreate();audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Aftertone playback",NotificationManager.IMPORTANCE_LOW));
        session=new MediaSession(this,"AftertoneIndependent");
        session.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){resume();}
            @Override public void onPause(){pause();}
            @Override public void onStop(){finishPlayback("Stopped");}
            @Override public void onSeekTo(long p){seek((int)Math.min(Integer.MAX_VALUE,p));}
        });
        session.setActive(true);
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,filter);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener(change->{if(change<0)pause();}).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String action=intent==null?null:intent.getAction();
        if(START.equals(action)){
            OpenTrack t=null;
            try{if(intent.getBooleanExtra("rightsVerified",false))t=CuratedLibrary.approved(new JSONObject(intent.getStringExtra("track")).optString("id"));}catch(Exception ignored){}
            if(t==null){finishPlayback("Track needs public-domain rights verification.");return START_NOT_STICKY;}
            start(t);
        }else if(TOGGLE.equals(action)){if(isPlaying())pause();else resume();}
        else if(SEEK.equals(action))seek(intent.getIntExtra("position",0));
        else if(STOP.equals(action))finishPlayback("Stopped");
        return START_NOT_STICKY;
    }
    private void start(OpenTrack t){
        releasePlayer();track=t;ready=false;finished=false;active=true;status="Connecting to source...";
        publish();Notification n=notification();
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFY,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(NOTIFY,n);
        handler.removeCallbacks(ticker);handler.post(ticker);
        try{
            MediaPlayer p=new MediaPlayer();player=p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
            p.setOnPreparedListener(v->{if(player!=v)return;ready=true;status="Ready";resume();});
            p.setOnCompletionListener(v->{if(player==v)finishPlayback("Recording finished");});
            p.setOnErrorListener((v,what,extra)->{if(player==v)finishPlayback("Source could not be played. Try another verified recording.");return true;});
            p.setOnInfoListener((v,what,extra)->{if(player==v){
                if(what==MediaPlayer.MEDIA_INFO_BUFFERING_START){status="Buffering...";update();}
                else if(what==MediaPlayer.MEDIA_INFO_BUFFERING_END){status=isPlaying()?"Playing":"Paused";update();}
            }return false;});
            // This is a user-confirmed CC0/public-domain recording from its published HTTPS source.
            // Never downloads, extracts, proxies or accesses Spotify.
            java.util.HashMap<String,String> headers=new java.util.HashMap<>();
            headers.put("User-Agent","AftertoneIndependent/1.1 (Android; CC0 music player; https://github.com/cineraunacccontact-cmd/aftertone-android)");
            p.setDataSource(this,android.net.Uri.parse(t.url),headers);p.prepareAsync();
        }catch(Exception e){finishPlayback("The source could not be opened.");}
    }
    private void resume(){
        if(!ready || player==null)return;
        try{
            if(!hasFocus){hasFocus=audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;}
            if(!hasFocus){status="Audio focus unavailable. Try Play again.";update();return;}
            player.start();status="Playing";update();
        }catch(Exception e){finishPlayback("Playback unavailable.");}
    }
    private void pause(){
        if(!ready||player==null)return;
        try{if(player.isPlaying())player.pause();}catch(Exception ignored){}
        abandonFocus();status="Paused";update();
    }
    private void seek(int p){
        if(!ready||player==null)return;
        try{player.seekTo(Math.max(0,Math.min(p,player.getDuration())));publish();}catch(Exception ignored){}
    }
    private boolean isPlaying(){try{return ready&&player!=null&&player.isPlaying();}catch(Exception e){return false;}}
    private int position(){try{return ready&&player!=null?Math.max(0,player.getCurrentPosition()):0;}catch(Exception e){return 0;}}
    private int duration(){try{return ready&&player!=null?Math.max(0,player.getDuration()):0;}catch(Exception e){return 0;}}
    private void publish(){
        snap=new Snapshot(track==null?"Nothing playing":track.title,track==null?"":track.creator,status,position(),duration(),isPlaying(),ready,active);
    }
    private void update(){
        publish();
        if(!active)return;
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,snap.title).putString(MediaMetadata.METADATA_KEY_ARTIST,snap.artist).putLong(MediaMetadata.METADATA_KEY_DURATION,snap.dur).build());
        long actions=PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions).setState(!ready?PlaybackState.STATE_BUFFERING:isPlaying()?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,snap.pos,isPlaying()?1f:0f).build());
        getSystemService(NotificationManager.class).notify(NOTIFY,notification());
    }
    private PendingIntent control(String act,int request){
        return PendingIntent.getService(this,request,new Intent(this,OnlinePlaybackService.class).setAction(act),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,9,new Intent(this,OnlineActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        int icon=isPlaying()?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play;
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track==null?"Aftertone":track.title).setContentText(status+" · "+(track==null?"Online":track.creator))
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(isPlaying())
            .addAction(new Notification.Action.Builder(icon,isPlaying()?"Pause":"Play",control(TOGGLE,1)).build())
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",control(STOP,2)).build())
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1)).build();
    }
    private void abandonFocus(){if(hasFocus){hasFocus=false;audio.abandonAudioFocusRequest(focus);}}
    private void releasePlayer(){ready=false;MediaPlayer old=player;player=null;if(old!=null){try{old.release();}catch(Exception ignored){}}abandonFocus();}
    private void finishPlayback(String message){
        finished=true;active=false;status=message;releasePlayer();publish();handler.removeCallbacks(ticker);
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){
        if(!finished){active=false;status="Stopped";releasePlayer();publish();}
        handler.removeCallbacksAndMessages(null);
        try{unregisterReceiver(noisy);}catch(Exception ignored){}
        session.release();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}