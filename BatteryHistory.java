package local.pico.power;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

final class BatteryHistory extends SQLiteOpenHelper {
    static final long MINUTE_MS = 60_000;
    static final int WEEK_MINUTES = 7 * 24 * 60;
    static final int UNKNOWN = Integer.MIN_VALUE;
    private static final String OUTSIDE_WINDOW = "minute <= ? OR minute > ?";
    private static BatteryHistory instance;

    static synchronized BatteryHistory get(Context context) {
        if (instance == null) instance = new BatteryHistory(context.getApplicationContext());
        return instance;
    }

    private BatteryHistory(Context context) {
        super(context, "battery-history.db", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE samples (minute INTEGER PRIMARY KEY, level INTEGER NOT NULL, temperature INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("No battery history migration for database version " + oldVersion);
    }

    static long minute(long timeMillis) {
        return Math.floorDiv(timeMillis, MINUTE_MS);
    }

    private static String[] window(long now) {
        return new String[]{Long.toString(now - WEEK_MINUTES), Long.toString(now)};
    }

    void record(long now, int level, int temperature) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("samples", OUTSIDE_WINDOW, window(now));
            if (level != UNKNOWN || temperature != UNKNOWN) {
                db.execSQL("INSERT OR REPLACE INTO samples (minute, level, temperature) VALUES (?, ?, ?)",
                        new Object[]{now, level, temperature});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<Sample> readWeek(long now) {
        SQLiteDatabase db = getWritableDatabase();
        String[] bounds = window(now);
        db.delete("samples", "minute <= ?", new String[]{bounds[0]});
        List<Sample> samples = new ArrayList<>();
        try (Cursor cursor = db.rawQuery(
                "SELECT minute, level, temperature FROM samples WHERE minute > ? AND minute <= ? ORDER BY minute", bounds)) {
            while (cursor.moveToNext()) {
                samples.add(new Sample(cursor.getLong(0), cursor.getInt(1), cursor.getInt(2)));
            }
        }
        return samples;
    }

    static final class Sample {
        final long minute;
        final int level;
        final int temperature;

        Sample(long minute, int level, int temperature) {
            this.minute = minute;
            this.level = level;
            this.temperature = temperature;
        }
    }
}
