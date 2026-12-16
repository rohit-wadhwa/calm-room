package com.rw.calmroom;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.VideoView;

import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/**
 * Full-screen WebView showing the bundled Calm Room page.
 * Internet is used only by the page (NASA photos and video). Bluetooth is used only to connect an
 * already-paired speaker when the user asks.
 */
public class MainActivity extends Activity {
    private WebView web;
    private VideoView video;          // native hardware player, sits behind the (transparent) page
    private WebView live;             // live sky cam (YouTube embed), also behind the page; created on first use
    private boolean okLongFired;
    private FrameLayout root;
    private String videoUrl;          // what the native player is playing, so its position is kept per video

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        web.setBackgroundColor(0x00000000);              // page paints its own black; transparent only in video mode
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                    // remembers fetched NASA photos and video position
        s.setMediaPlaybackRequiresUserGesture(false);    // ambient sound and video start without a tap
        s.setAllowContentAccess(false);                  // the page never reads content:// URLs
        web.addJavascriptInterface(new Bridge(), "Calm");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        video = new VideoView(this);
        video.setVisibility(View.GONE);
        video.setFocusable(false);
        root.addView(video, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        this.root = root;
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        hideBars();
        // testing: adb shell am start -S -n com.rw.calmroom/.MainActivity --es cam 7  opens straight on live camera 7
        String cam = getIntent().getStringExtra("cam");
        web.loadUrl("file:///android_asset/index.html" + (cam != null && cam.matches("\\d{1,2}") ? "#cam=" + cam : ""));
        skyDirs();                                       // creates the app's storage folders so sky/push.sh can copy into them
    }

    private void hideBars() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hideBars(); }

    private void key(String k) { web.evaluateJavascript("window.remoteKey && window.remoteKey('" + k + "')", null); }

    private void toast(String main, String sub) {
        web.evaluateJavascript("window.toast && window.toast(" + JSONObject.quote(main) + "," + JSONObject.quote(sub) + ")", null);
    }

    /** Remote buttons go to the page as key names. Holding OK connects the speaker. BACK closes the menu, else exits. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        final boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        String k;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (down) {
                    if (e.getRepeatCount() == 0) okLongFired = false;
                    else if (!okLongFired && ((e.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0 || e.getRepeatCount() >= 6)) { okLongFired = true; key("Speaker"); }   // held about half a second
                } else if (!okLongFired) key("Enter");
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (down && e.getRepeatCount() == 0) {
                    web.evaluateJavascript("window.backPressed ? window.backPressed() : false", v -> { if (!"true".equals(v)) finish(); });
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: k = "ArrowLeft"; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: k = "ArrowRight"; break;
            case KeyEvent.KEYCODE_DPAD_UP: k = "ArrowUp"; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: k = "ArrowDown"; break;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: k = "m"; break;
            case KeyEvent.KEYCODE_MENU: k = "Menu"; break;
            default: return super.dispatchKeyEvent(e);
        }
        if (down && e.getRepeatCount() == 0) key(k);
        return true;
    }

    /** Methods the page can call. */
    private class Bridge {
        @JavascriptInterface public void connectSpeaker() { runOnUiThread(MainActivity.this::connectSpeakerNow); }
        @JavascriptInterface public void videoStart(final String url) { if (videoAllowed(url)) runOnUiThread(() -> startVideo(url)); }
        @JavascriptInterface public void videoStop() { runOnUiThread(MainActivity.this::stopVideo); }
        /** Sky window video in the app's own storage (pushed by sky/push.sh), as a file:// URL, or "" if it is not there. */
        @JavascriptInterface public String skyUrl(String name) {
            if (!name.matches("[a-z]+")) return "";
            for (File dir : skyDirs()) {
                if (dir == null) continue;
                File f = new File(dir, "sky-" + name + ".mp4");
                if (f.isFile() && f.canRead() && f.length() > 0) return Uri.fromFile(f).toString();
            }
            return "";
        }
        @JavascriptInterface public void liveStart(final String videoId) { runOnUiThread(() -> startLive(videoId)); }
        @JavascriptInterface public void liveStop() { runOnUiThread(MainActivity.this::stopLive); }
        @JavascriptInterface public void btSettings() { runOnUiThread(MainActivity.this::openBluetoothSettings); }
        @JavascriptInterface public void openYouTube(final String query) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)));
                try { i.setPackage("com.google.android.youtube.tv"); startActivity(i); }
                catch (Exception e1) { try { i.setPackage(null); startActivity(i); } catch (Exception e2) { toast("YouTube", "could not open"); } }
            });
        }
    }

    /** Reports from the live cam page to the main page. */
    private class LiveBridge {
        @JavascriptInterface public void state(final String s) { runOnUiThread(() -> web.evaluateJavascript("window.liveState && window.liveState(" + JSONObject.quote(s) + ")", null)); }
    }

    /**
     * Plays a YouTube live stream muted, full screen, behind the page. It is loaded from an https base URL
     * because YouTube refuses embeds that send no referrer (error 153), which a file:// page would not send.
     */
    private void startLive(String id) {
        if (!id.matches("[A-Za-z0-9_-]{6,20}")) return;
        if (live == null) {
            live = new WebView(this);
            live.setBackgroundColor(0xFF000000);
            live.setFocusable(false);
            WebSettings ls = live.getSettings();
            ls.setJavaScriptEnabled(true);
            ls.setMediaPlaybackRequiresUserGesture(false);
            ls.setAllowContentAccess(false);                  // the live view only loads YouTube
            ls.setAllowFileAccess(false);
            ls.setDomStorageEnabled(false);
            ls.setAllowFileAccessFromFileURLs(false);
            ls.setAllowUniversalAccessFromFileURLs(false);
            live.setWebViewClient(new WebViewClient() {
                private boolean isTrusted(Uri u) {
                    if (u == null) return false;
                    String scheme = u.getScheme();
                    String host = u.getHost();
                    if (!"https".equalsIgnoreCase(scheme) || host == null) return false;
                    host = host.toLowerCase(Locale.US);
                    return host.equals("www.youtube.com")
                        || host.equals("youtube.com")
                        || host.endsWith(".youtube.com")
                        || host.equals("www.youtube-nocookie.com")
                        || host.equals("youtube-nocookie.com")
                        || host.endsWith(".youtube-nocookie.com")
                        || host.equals("calmroom.rw");
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return !isTrusted(request != null ? request.getUrl() : null);
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    return !isTrusted(url != null ? Uri.parse(url) : null);
                }
            });
            live.addJavascriptInterface(new LiveBridge(), "Live");
            root.addView(live, 1, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        String html = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'><style>"
            + "html,body{margin:0;height:100%;background:#000;overflow:hidden}#p{position:absolute;left:-10%;top:-10%;width:120%;height:120%;border:0}</style></head><body>"
            + "<div id=p></div><script>"
            + "function onYouTubeIframeAPIReady(){new YT.Player('p',{videoId:'" + id + "',playerVars:{autoplay:1,mute:1,controls:0,rel:0,playsinline:1,disablekb:1,iv_load_policy:3,modestbranding:1},"
            + "events:{onReady:function(e){e.target.mute();e.target.playVideo();},onStateChange:function(e){if(e.data===1)Live.state('playing');},onError:function(e){Live.state('error '+e.data);}}});}"
            + "setTimeout(function(){Live.state('timeout');},45000);"
            + "</script><script src='https://www.youtube.com/iframe_api'></script></body></html>";
        live.setVisibility(View.VISIBLE);
        live.loadDataWithBaseURL("https://calmroom.rw/", html, "text/html", "utf-8", null);
    }

    private void stopLive() {
        if (live == null) return;
        live.loadUrl("about:blank");
        live.setVisibility(View.GONE);
    }

    /** Where sky/push.sh may put the sky videos: the app's own storage, or its media folder (both readable with no permission). */
    /** The page may only play https streams or sky videos inside the app's own media folders. */
    private boolean videoAllowed(String url) {
        if (url == null) return false;
        if (url.startsWith("https://")) return true;
        if (!url.startsWith("file:")) return false;
        try {
            String path = new File(Uri.parse(url).getPath()).getCanonicalPath();
            for (File dir : skyDirs()) if (path.startsWith(dir.getCanonicalPath() + File.separator)) return true;
        } catch (Exception e) { /* not a usable path */ }
        return false;
    }

    private File[] skyDirs() {
        File[] media = getExternalMediaDirs();
        return new File[] { getExternalFilesDir(null), media.length > 0 ? media[0] : null };
    }

    /** Plays the stream muted and looped with the hardware decoder, resuming where it last stopped. */
    private void startVideo(String url) {
        final SharedPreferences sp = getSharedPreferences("calm", MODE_PRIVATE);
        videoUrl = url;
        video.setOnPreparedListener(mp -> {
            mp.setVolume(0f, 0f);
            mp.setLooping(true);
            int at = sp.getInt("videoMs:" + url, 0);
            if (at > 5000 && at < mp.getDuration() - 60000) mp.seekTo(at);
            else if (url.startsWith("file:")) mp.seekTo((int) (Math.random() * Math.max(0, mp.getDuration() - 20000)));   // sky: start anywhere
            mp.setOnInfoListener((m, what, extra) -> {          // 3 = MEDIA_INFO_VIDEO_RENDERING_START: first frame is on screen
                if (what == 3) web.evaluateJavascript("window.videoReady && window.videoReady()", null);
                return false;
            });
            mp.start();
        });
        video.setOnErrorListener((mp, what, extra) -> {
            video.setVisibility(View.GONE);
            web.evaluateJavascript("window.videoFailed && window.videoFailed()", null);
            return true;
        });
        video.setVisibility(View.VISIBLE);
        video.setVideoURI(Uri.parse(url));
    }

    private void stopVideo() {
        if (video.getVisibility() != View.VISIBLE) return;
        try { int at = video.getCurrentPosition(); if (at > 0 && videoUrl != null) getSharedPreferences("calm", MODE_PRIVATE).edit().putInt("videoMs:" + videoUrl, at).apply(); } catch (Exception ignored) { }
        video.stopPlayback();
        video.setVisibility(View.GONE);
    }

    private void openBluetoothSettings() {
        try { startActivity(new Intent("action.htcsettings.bluetooth")); return; } catch (Exception ignored) { }   // this projector's own Bluetooth screen
        try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
        catch (Exception e) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { toast("Bluetooth", "settings not available"); } }
    }

    /** Connects audio to an already-paired Google speaker. If none is paired, opens Bluetooth settings. */
    private void connectSpeakerNow() {
        final BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) { toast("Bluetooth is off", "opening settings"); openBluetoothSettings(); return; }
        BluetoothDevice pick = null;
        try {
            for (BluetoothDevice d : a.getBondedDevices()) {
                String n = d.getName() == null ? "" : d.getName().toLowerCase(Locale.ROOT);
                if (n.equals("office speaker")) { pick = d; break; }                                   // the owner's Google Mini
                if (pick == null && (n.contains("google") || n.contains("nest") || n.contains("mini"))) pick = d;
            }
        } catch (Exception e) { pick = null; }
        if (pick == null) { toast("Speaker is not paired yet", "pair it once in Bluetooth settings"); openBluetoothSettings(); return; }
        final BluetoothDevice dev = pick;
        boolean asked = a.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
                try {
                    if (proxy.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED) {
                        toast(dev.getName() + " is connected", "sound is already on the speaker");
                        a.closeProfileProxy(profile, proxy);
                        return;
                    }
                    Object ok = proxy.getClass().getMethod("connect", BluetoothDevice.class).invoke(proxy, dev);   // hidden API
                    toast(Boolean.TRUE.equals(ok) ? "Connecting to " + dev.getName() : "Could not connect", Boolean.TRUE.equals(ok) ? "sound moves to the speaker" : "opening Bluetooth settings");
                    if (!Boolean.TRUE.equals(ok)) openBluetoothSettings();
                } catch (Exception e) { toast("Could not connect", "opening Bluetooth settings"); openBluetoothSettings(); }
                a.closeProfileProxy(profile, proxy);
            }
            @Override public void onServiceDisconnected(int profile) { }
        }, BluetoothProfile.A2DP);
        if (!asked) { toast("Could not connect", "opening Bluetooth settings"); openBluetoothSettings(); }
    }

    @Override protected void onPause() { super.onPause(); stopVideo(); stopLive(); web.onPause(); web.pauseTimers(); }
    @Override protected void onResume() { super.onResume(); web.resumeTimers(); web.onResume(); web.evaluateJavascript("window.resyncScene && window.resyncScene()", null); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
