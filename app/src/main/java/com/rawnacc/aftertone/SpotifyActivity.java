package com.rawnacc.aftertone;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.spotify.android.appremote.api.ConnectionParams;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.SpotifyAppRemote;
import com.spotify.protocol.client.CallResult;
import com.spotify.protocol.client.Subscription;
import com.spotify.protocol.types.Image;
import com.spotify.protocol.types.PlayerState;
import java.security.MessageDigest;
import java.util.Locale;

public class SpotifyActivity extends Activity {
    private static final String REDIRECT_URI = "aftertone://callback";
    private static final int BG = 0xff141219, PANEL = 0xff25212c, INK = 0xfffaf7f1,
        DIM = 0xffb5adbf, ACCENT = 0xfff5a661;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpotifyAppRemote remote;
    private Subscription<PlayerState> subscription;
    private PlayerState state;
    private long sampleTime;
    private boolean connecting, dragging, destroyed;
    private int attempt;
    private String trackUri;
    private LinearLayout root;
    private EditText clientId;
    private TextView status, title, artist, elapsed;
    private ImageView cover;
    private SeekBar seek;
    private Button connect, toggle, previous, next, openSpotify;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(18), dp(24), dp(36));
        scroll.addView(root);
        setContentView(scroll);

        Button back = button("‹  Aftertone library", false);
        back.setOnClickListener(v -> finish());
        root.addView(back);
        root.addView(label("SPOTIFY REMOTE", 12, ACCENT, true));
        root.addView(label("Connected listening", 31, INK, true));
        root.addView(label("Connect to your installed Spotify app. Aftertone sends playback commands; Spotify handles audio and your account.", 14, DIM, false));
        status = label("Not connected", 15, ACCENT, true);
        root.addView(status);
        clientId = new EditText(this);
        clientId.setSingleLine(true);
        clientId.setTextColor(INK);
        clientId.setHintTextColor(DIM);
        clientId.setTextSize(14);
        clientId.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        clientId.setHint("Spotify developer Client ID");
        clientId.setText(getPreferences(MODE_PRIVATE).getString("client_id", ""));
        clientId.setPadding(dp(14), dp(12), dp(14), dp(12));
        clientId.setBackground(round(PANEL, 12));
        root.addView(clientId, new LinearLayout.LayoutParams(-1, dp(54)));
        connect = button("Connect to Spotify", true);
        connect.setOnClickListener(v -> { if (remote != null) disconnect("Disconnected"); else connect(); });
        root.addView(connect);

        cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cover.setBackground(round(PANEL, 16));
        cover.setContentDescription("Now playing artwork from Spotify");
        LinearLayout.LayoutParams coverParams = new LinearLayout.LayoutParams(dp(192), dp(192));
        coverParams.gravity = Gravity.CENTER_HORIZONTAL;
        coverParams.topMargin = dp(18);
        root.addView(cover, coverParams);
        title = label("Nothing connected", 22, INK, true);
        title.setGravity(Gravity.CENTER);
        artist = label("Play something in Spotify", 15, DIM, false);
        artist.setGravity(Gravity.CENTER);
        root.addView(title);
        root.addView(artist);
        seek = new SeekBar(this);
        seek.setMax(1000);
        seek.setProgressTintList(ColorStateList.valueOf(ACCENT));
        seek.setThumbTintList(ColorStateList.valueOf(ACCENT));
        root.addView(seek);
        elapsed = label("0:00 / 0:00", 12, DIM, false);
        elapsed.setGravity(Gravity.CENTER);
        root.addView(elapsed);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && state != null && state.track != null)
                    elapsed.setText(time(state.track.duration * progress / 1000L) + " / " + time(state.track.duration));
            }
            public void onStartTrackingTouch(SeekBar bar) { dragging = true; }
            public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                if (remote != null && state != null && state.track != null)
                    observe(remote.getPlayerApi().seekTo(state.track.duration * bar.getProgress() / 1000L));
            }
        });
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        previous = button("Previous", false);
        toggle = button("Play", true);
        next = button("Next", false);
        for (Button b : new Button[]{previous, toggle, next}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1);
            lp.setMargins(dp(3), 0, dp(3), 0);
            controls.addView(b, lp);
        }
        root.addView(controls);
        previous.setOnClickListener(v -> { if (remote != null) observe(remote.getPlayerApi().skipPrevious()); });
        next.setOnClickListener(v -> { if (remote != null) observe(remote.getPlayerApi().skipNext()); });
        toggle.setOnClickListener(v -> {
            if (remote != null && state != null) {
                if (state.isPaused) observe(remote.getPlayerApi().resume());
                else observe(remote.getPlayerApi().pause());
            }
        });
        openSpotify = button("Open in Spotify", false);
        openSpotify.setOnClickListener(v -> openSpotify());
        root.addView(openSpotify);
        root.addView(label("Spotify content and artwork are provided by Spotify. Account and playback limits still apply.", 12, DIM, false));
        root.addView(label("Developer setup", 17, INK, true));
        root.addView(label("In your Spotify Developer app settings register this package name and SHA-1 fingerprint, and whitelist the redirect URI.", 13, DIM, false));
        String setup = getPackageName() + "\n" + fingerprint() + "\n" + REDIRECT_URI;
        TextView values = label(setup, 13, INK, false);
        values.setTextIsSelectable(true);
        root.addView(values);
        Button copy = button("Copy setup details", false);
        copy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("Spotify Android setup", setup));
            Toast.makeText(this, "Setup copied", Toast.LENGTH_SHORT).show();
        });
        root.addView(copy);
        refreshControls();
        handler.post(tick);
    }

    private void connect() {
        if (connecting || destroyed) return;
        final String id = clientId.getText().toString().trim();
        if (!id.matches("[0-9a-fA-F]{32}")) { status.setText("Enter your 32-character Spotify Developer Client ID."); return; }
        if (!SpotifyAppRemote.isSpotifyInstalled(this)) { status.setText("Install and sign in to the official Spotify app first."); return; }
        getPreferences(MODE_PRIVATE).edit().putString("client_id", id).apply();
        connecting = true;
        final int ticket = ++attempt;
        status.setText("Connecting… Approve access in Spotify if prompted.");
        refreshControls();
        SpotifyAppRemote.connect(getApplicationContext(),
            new ConnectionParams.Builder(id).setRedirectUri(REDIRECT_URI).showAuthView(true).build(),
            new Connector.ConnectionListener() {
                @Override public void onConnected(SpotifyAppRemote value) {
                    runOnUiThread(() -> {
                        if (destroyed || ticket != attempt) { SpotifyAppRemote.disconnect(value); return; }
                        connecting = false; remote = value;
                        status.setText("Connected to Spotify");
                        refreshControls();
                        subscription = value.getPlayerApi().subscribeToPlayerState();
                        subscription.setEventCallback(s -> runOnUiThread(() -> {
                            if (remote == value) showState(s);
                        }));
                        subscription.setErrorCallback(error -> runOnUiThread(() -> {
                            if (remote == value) disconnect("Spotify connection was interrupted. Reconnect to continue.");
                        }));
                    });
                }
                @Override public void onFailure(Throwable error) {
                    runOnUiThread(() -> {
                        if (!destroyed && ticket == attempt) {
                            connecting = false;
                            status.setText("Connection failed. Verify Client ID, redirect URI, package/SHA-1, account access and internet, then retry.");
                            refreshControls();
                        }
                    });
                }
            });
    }

    private void showState(PlayerState value) {
        state = value;
        sampleTime = SystemClock.elapsedRealtime();
        if (value.track == null) {
            trackUri = null;
            title.setText("Nothing playing");
            artist.setText("Choose a track in Spotify");
            cover.setImageDrawable(null);
        } else {
            title.setText(value.track.name);
            artist.setText(value.track.artist == null ? "" : value.track.artist.name);
            String uri = value.track.uri;
            if (uri != null && !uri.equals(trackUri)) {
                trackUri = uri;
                cover.setImageDrawable(null);
                SpotifyAppRemote currentRemote = remote;
                if (value.track.imageUri != null && currentRemote != null) {
                    currentRemote.getImagesApi().getImage(value.track.imageUri, Image.Dimension.MEDIUM)
                        .setResultCallback(bitmap -> runOnUiThread(() -> {
                            if (remote == currentRemote && uri.equals(trackUri)) cover.setImageBitmap(bitmap);
                        }));
                }
            }
        }
        refreshControls();
        refreshProgress();
    }

    private void observe(CallResult<?> call) {
        call.setErrorCallback(error -> runOnUiThread(() -> {
            if (!destroyed && remote != null)
                status.setText("Spotify could not perform this action. Check account and playback availability.");
        }));
    }

    private void refreshControls() {
        boolean connected = remote != null;
        boolean ready = connected && state != null && state.track != null;
        clientId.setEnabled(!connected && !connecting);
        connect.setEnabled(!connecting);
        connect.setText(connected ? "Disconnect" : connecting ? "Connecting…" : "Connect to Spotify");
        for (View v : new View[]{previous, next, toggle, seek}) v.setEnabled(ready);
        toggle.setText(state != null && !state.isPaused ? "Pause" : "Play");
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!destroyed) { refreshProgress(); handler.postDelayed(this, 500); }
        }
    };

    private void refreshProgress() {
        if (dragging) return;
        long duration = state != null && state.track != null ? state.track.duration : 0;
        long position = duration > 0 ? state.playbackPosition : 0;
        if (duration > 0 && !state.isPaused)
            position += (long)((SystemClock.elapsedRealtime() - sampleTime) * state.playbackSpeed);
        position = Math.max(0, Math.min(position, duration));
        seek.setProgress(duration == 0 ? 0 : (int)(position * 1000L / duration));
        elapsed.setText(time(position) + " / " + time(duration));
    }

    private String time(long ms) {
        long seconds = Math.max(0, ms / 1000L);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private void openSpotify() {
        try {
            if (trackUri != null) {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(trackUri));
                intent.setPackage("com.spotify.music");
                startActivity(intent);
            } else {
                Intent intent = getPackageManager().getLaunchIntentForPackage("com.spotify.music");
                if (intent == null) throw new IllegalStateException();
                startActivity(intent);
            }
        } catch (Exception ignored) {
            Toast.makeText(this, "Open the official Spotify app from your launcher.", Toast.LENGTH_LONG).show();
        }
    }

    private String fingerprint() {
        try {
            PackageManager pm = getPackageManager();
            Signature[] signers;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                signers = pi.signingInfo.getApkContentsSigners();
            } else {
                PackageInfo pi = pm.getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
                signers = pi.signatures;
            }
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(signers[0].toByteArray());
            StringBuilder out = new StringBuilder();
            for (byte b : hash) {
                if (out.length() != 0) out.append(':');
                out.append(String.format(Locale.ROOT, "%02X", b & 0xff));
            }
            return out.toString();
        } catch (Exception ignored) { return "SHA-1 unavailable; run Gradle signingReport"; }
    }

    private void disconnect(String message) {
        ++attempt;
        connecting = false;
        if (subscription != null) { subscription.cancel(); subscription = null; }
        SpotifyAppRemote old = remote;
        remote = null;
        if (old != null) SpotifyAppRemote.disconnect(old);
        trackUri = null; state = null;
        cover.setImageDrawable(null);
        title.setText("Nothing connected");
        artist.setText("Play something in Spotify");
        status.setText(message);
        refreshControls();
        refreshProgress();
    }

    @Override protected void onStop() {
        super.onStop();
        if (remote != null) disconnect("Disconnected while away. Reconnect to continue.");
    }
    @Override protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        disconnect("Disconnected");
        super.onDestroy();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        return d;
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0, dp(8), 0, dp(8));
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private Button button(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.BLACK : INK);
        b.setBackground(round(primary ? ACCENT : PANEL, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.setMargins(0, dp(8), 0, dp(8)); b.setLayoutParams(lp);
        return b;
    }
}
