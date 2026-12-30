package local.pico.power;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.IBinder;
import android.util.Log;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class HistoryService extends Service {
    private static final String CHANNEL = "battery_history";
    private final ScheduledExecutorService recorder = Executors.newSingleThreadScheduledExecutor();
    private boolean started;

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("battery-history", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return preferences(context).getBoolean("enabled", true);
    }

    static boolean start(Context context) {
        try {
            context.startForegroundService(new Intent(context, HistoryService.class));
            return true;
        } catch (IllegalStateException | SecurityException error) {
            Log.w("PicoPower", "Could not start battery history recording", error);
            return false;
        }
    }

    static boolean setEnabled(Context context, boolean enabled) {
        preferences(context).edit().putBoolean("enabled", enabled).apply();
        if (!enabled) {
            context.stopService(new Intent(context, HistoryService.class));
        } else if (!start(context)) {
            preferences(context).edit().putBoolean("enabled", false).apply();
            return false;
        }
        return true;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!started) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CHANNEL, "电池历史记录", NotificationManager.IMPORTANCE_LOW));
            Intent history = new Intent(this, Power.class).setAction(Power.OPEN_HISTORY)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent openHistory = PendingIntent.getActivity(this, 0, history, PendingIntent.FLAG_IMMUTABLE);
            startForeground(1, new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                    .setContentTitle("PicoPower 正在记录电池历史")
                    .setContentText("每分钟记录电量和温度，保留最近 7 天")
                    .setContentIntent(openHistory)
                    .setOngoing(true)
                    .build());
            started = true;
            if (enabled(this)) {
                recorder.scheduleAtFixedRate(this::record, 0, BatteryHistory.MINUTE_MS, TimeUnit.MILLISECONDS);
            }
        }
        if (enabled(this)) return START_STICKY;
        stopSelf();
        return START_NOT_STICKY;
    }

    private void record() {
        if (!enabled(this)) return;
        try {
            Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = BatteryHistory.UNKNOWN;
            int temperature = BatteryHistory.UNKNOWN;
            if (battery != null) {
                double fraction = Feed.batteryFraction(battery);
                if (fraction >= 0) level = (int)Math.round(fraction * 100);
                int tenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, BatteryHistory.UNKNOWN);
                if (tenths >= -500 && tenths <= 1200) temperature = tenths;
            }
            BatteryHistory.get(this).record(BatteryHistory.minute(System.currentTimeMillis()), level, temperature);
        } catch (RuntimeException error) {
            Log.w("PicoPower", "Could not write battery history sample", error);
        }
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onDestroy() {
        recorder.shutdownNow();
        super.onDestroy();
    }
}
