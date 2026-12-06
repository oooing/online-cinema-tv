package com.oooing.cinematv;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.SearchManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** On-device bridge for the user's explicitly enabled global voice search. */
public final class GlobalVoiceService extends Service {
    static final String SEARCH_STARTED_AT = "com.oooing.cinematv.VOICE_STARTED_AT";
    private static final String PREFS = "global_voice";
    private static final String ENABLED = "enabled";
    private static final String STATUS = "status";
    private static final String CHANNEL = "global_voice_search";
    private static final int NOTIFICATION_ID = 9088;
    private static volatile GlobalVoiceService active;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Object processLock = new Object();
    private final VoiceRecognitionEvent.RecentDialogs recentDialogs = new VoiceRecognitionEvent.RecentDialogs();
    private volatile boolean listening;
    private volatile int generation;
    private Process logcat;
    private Thread reader;
    private Runnable pendingSearch;
    private Toast searchFeedback;

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    public static boolean isEnabled(Context context) {
        return preferences(context).getBoolean(ENABLED, false);
    }

    public static boolean hasPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED;
    }

    public static String status(Context context) {
        if (!isEnabled(context)) return "未开启";
        if (!hasPermission(context)) return "尚未授权";
        return preferences(context).getString(STATUS, "正在启动");
    }

    public static void setEnabled(Context context, boolean enabled) {
        preferences(context).edit().putBoolean(ENABLED, enabled).apply();
        sync(context);
    }

    public static void sync(Context context) {
        Context app = context.getApplicationContext();
        Intent service = new Intent(app, GlobalVoiceService.class);
        if (!isEnabled(app) || !hasPermission(app)) {
            GlobalVoiceService current = active;
            if (current != null) current.stopListening();
            app.stopService(service);
            setStatus(app, isEnabled(app) ? "尚未授权" : "未开启");
            return;
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(service);
            else app.startService(service);
        } catch (RuntimeException failure) {
            setStatus(app, "服务未启动，请重新开启");
        }
    }

    private static void setStatus(Context context, String status) {
        preferences(context).edit().putString(STATUS, status).apply();
    }

    @Override public void onCreate() {
        super.onCreate();
        active = this;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!isEnabled(this) || !hasPermission(this)) {
            stopListening();
            setStatus(this, isEnabled(this) ? "尚未授权" : "未开启");
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, notification());
        if (!listening) {
            int run = ++generation;
            listening = true;
            setStatus(this, "正在启动");
            String since = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
            reader = new Thread(() -> readNewEvents(run, since), "cinema-global-voice");
            reader.start();
        }
        return START_STICKY;
    }

    private Notification notification() {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "全局语音搜索", NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null, null);
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent action = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        return builder.setSmallIcon(R.drawable.app_icon).setContentTitle("全局语音搜索")
                .setContentText("按住遥控器语音键说片名").setContentIntent(action)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setPriority(Notification.PRIORITY_LOW).build();
    }

    private boolean isCurrent(int run) {
        return listening && generation == run;
    }

    private void readNewEvents(int run, String since) {
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/logcat", "-b", "main", "-v", "threadtime",
                    "-T", since, "=vc=en=arp=:I", "*:S").redirectErrorStream(true).start();
            synchronized (processLock) {
                if (!isCurrent(run)) {
                    process.destroy();
                    return;
                }
                logcat = process;
            }
            main.post(() -> { if (isCurrent(run)) setStatus(this, "已开启"); });
            try (BufferedReader lines = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (isCurrent(run) && (line = lines.readLine()) != null) {
                    if (!hasPermission(this)) {
                        failed(run, "尚未授权");
                        return;
                    }
                    VoiceRecognitionEvent event = VoiceRecognitionEvent.parse(line);
                    if (event != null) main.post(() -> accept(run, event));
                    else if (VoiceRecognitionEvent.isIncompleteFinalLine(line)) {
                        main.post(() -> { if (isCurrent(run)) setStatus(this, "识别结果不完整，请再说一次"); });
                    }
                }
            }
            if (isCurrent(run)) failed(run, "连接中断，请重新开启");
        } catch (Exception failure) {
            if (isCurrent(run)) failed(run, hasPermission(this) ? "连接中断，请重新开启" : "尚未授权");
        } finally {
            if (process != null) process.destroy();
            synchronized (processLock) {
                if (logcat == process) logcat = null;
            }
        }
    }

    private void failed(int run, String message) {
        main.post(() -> {
            if (!isCurrent(run)) return;
            stopListening();
            setStatus(this, message);
            stopSelf();
        });
    }

    private void accept(int run, VoiceRecognitionEvent event) {
        if (!isCurrent(run) || !isEnabled(this) || !hasPermission(this) || !recentDialogs.accept(event)) return;
        long startedAt = SystemClock.elapsedRealtime();
        Log.i("CinemaVoice", "final_received");
        if (pendingSearch != null) main.removeCallbacks(pendingSearch);
        setStatus(this, "已开启");
        if (searchFeedback != null) searchFeedback.cancel();
        TextView message = TvUi.text(this, "正在搜索：" + event.query, 22, TvUi.TEXT);
        message.setSingleLine(true);
        message.setEllipsize(android.text.TextUtils.TruncateAt.END);
        message.setMaxWidth(TvUi.dp(this, 680));
        message.setPadding(TvUi.dp(this, 24), TvUi.dp(this, 16), TvUi.dp(this, 24), TvUi.dp(this, 16));
        message.setBackground(TvUi.shape(TvUi.PANEL, TvUi.dp(this, 12)));
        searchFeedback = new Toast(this);
        searchFeedback.setView(message);
        searchFeedback.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, TvUi.dp(this, 64));
        searchFeedback.setDuration(Toast.LENGTH_SHORT);
        searchFeedback.show();
        Intent cancel = new Intent("com.xiaomi.mitv.voice.SHORTPRESS");
        cancel.setComponent(new ComponentName("com.xiaomi.voicecontrol", "com.xiaomi.voicecontrol.VoiceControlService"));
        // This cancellation branch closes voice UI without sending HOME or opening a guide.
        cancel.putExtra("rc", 104);
        try {
            if (startService(cancel) == null) {
                setStatus(this, "无法结束小爱，请重试");
                return;
            }
        } catch (RuntimeException failure) {
            setStatus(this, "无法结束小爱，请重试");
            return;
        }
        pendingSearch = () -> {
            pendingSearch = null;
            if (!isCurrent(run) || !isEnabled(this) || !hasPermission(this)) return;
            Intent search = new Intent(this, MainActivity.class).setAction(Intent.ACTION_SEARCH)
                    .putExtra(SearchManager.QUERY, event.query)
                    .putExtra(SEARCH_STARTED_AT, startedAt)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            try {
                Log.i("CinemaVoice", "search_launch elapsed_ms=" + (SystemClock.elapsedRealtime() - startedAt));
                startActivity(search);
            } catch (RuntimeException failure) {
                setStatus(this, "无法打开搜索，请重新开启");
            }
        };
        main.postDelayed(pendingSearch, 350);
    }

    private void stopListening() {
        listening = false;
        ++generation;
        main.removeCallbacksAndMessages(null);
        pendingSearch = null;
        if (searchFeedback != null) { searchFeedback.cancel(); searchFeedback = null; }
        synchronized (processLock) {
            if (logcat != null) {
                logcat.destroy();
                logcat = null;
            }
        }
        if (reader != null) {
            reader.interrupt();
            reader = null;
        }
    }

    @Override public void onDestroy() {
        stopListening();
        if (active == this) active = null;
        stopForeground(true);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
