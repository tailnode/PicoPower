package local.pico.power;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import static local.pico.power.Appearance.*;

final class HistoryView extends LinearLayout {
    private final ScheduledExecutorService reader = Executors.newSingleThreadScheduledExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private ScheduledFuture<?> refresh;
    private int generation;
    private final TextView status;
    private final Chart chargeChart;
    private final Chart temperatureChart;

    HistoryView(Context context) {
        super(context);
        setOrientation(LinearLayout.VERTICAL);
        setPadding(dp(12), dp(8), dp(12), dp(14));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(6), 0, dp(6), 0);
        TextView title = text("电量与温度历史", 15, TEXT);
        title.setTypeface(MEDIUM);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(text("最近 7 天", 12, MUTED));
        addView(header);

        chargeChart = new Chart(context, false);
        temperatureChart = new Chart(context, true);
        for (Chart chart : new Chart[]{chargeChart, temperatureChart}) {
            LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1, dp(160));
            row.topMargin = dp(8);
            addView(chart, row);
        }

        LinearLayout recordingRow = new LinearLayout(context);
        recordingRow.setGravity(Gravity.CENTER_VERTICAL);
        recordingRow.setPadding(dp(14), 0, dp(12), 0);
        recordingRow.setBackground(surface(SURFACE, LINE, dp(13)));
        TextView recordingTitle = text("后台记录", 18, TEXT);
        recordingTitle.setTypeface(MEDIUM);
        recordingRow.addView(recordingTitle, new LayoutParams(0, -2, 1));
        TextView recordingState = text("", 16, MINT);
        recordingState.setTypeface(MEDIUM);
        LayoutParams stateSpacing = new LayoutParams(-2, -2);
        stateSpacing.setMarginEnd(dp(10));
        recordingRow.addView(recordingState, stateSpacing);

        Switch recording = new Switch(context);
        recording.setShowText(false);
        recording.setContentDescription("后台记录");
        recording.setSwitchMinWidth(dp(48));
        recording.setSplitTrack(false);
        recording.setThumbDrawable(switchShape(22, 22, MINT, MUTED));
        recording.setTrackDrawable(switchShape(48, 27, 0xffa6cfb8, 0xffd4e1d7));
        recording.setChecked(HistoryService.enabled(context));
        showRecordingState(recording, recordingState);
        recording.setOnClickListener(view -> {
            if (!HistoryService.setEnabled(context, recording.isChecked())) {
                recording.setChecked(false);
                Toast.makeText(context, "暂时无法开始后台记录", Toast.LENGTH_SHORT).show();
            }
            showRecordingState(recording, recordingState);
        });
        recordingRow.addView(recording, new LayoutParams(-2, -1));
        recordingRow.setOnClickListener(view -> recording.performClick());
        recordingRow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams recordingSpacing = new LayoutParams(-1, dp(58));
        recordingSpacing.topMargin = dp(12);
        addView(recordingRow, recordingSpacing);

        status = text("正在读取历史记录…", 13, MUTED);
        status.setPadding(dp(2), dp(9), dp(2), 0);
        addView(status);
    }

    private StateListDrawable switchShape(int width, int height, int enabled, int disabled) {
        StateListDrawable shape = new StateListDrawable();
        shape.addState(new int[]{android.R.attr.state_checked}, pill(width, height, enabled));
        shape.addState(new int[0], pill(width, height, disabled));
        return shape;
    }

    private GradientDrawable pill(int width, int height, int color) {
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(color);
        pill.setCornerRadius(dp(height) / 2f);
        pill.setSize(dp(width), dp(height));
        return pill;
    }

    private void showRecordingState(Switch recording, TextView state) {
        boolean enabled = recording.isChecked();
        String label = enabled ? "已开启" : "已关闭";
        state.setText(label);
        state.setTextColor(enabled ? MINT : MUTED);
        recording.setStateDescription(label);
    }

    private TextView text(String value, int size, int color) {
        TextView label = new TextView(getContext());
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setTypeface(REGULAR);
        return label;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    void setReading(boolean reading) {
        if (reading == (refresh != null)) return;
        int session = ++generation;
        if (reading) {
            refresh = reader.scheduleWithFixedDelay(() -> load(session), 0, BatteryHistory.MINUTE_MS,
                    TimeUnit.MILLISECONDS);
        } else {
            refresh.cancel(false);
            refresh = null;
        }
    }

    void close() {
        setReading(false);
        reader.shutdownNow();
    }

    private void load(int session) {
        try {
            long end = BatteryHistory.minute(System.currentTimeMillis());
            List<BatteryHistory.Sample> data = BatteryHistory.get(getContext()).readWeek(end);
            main.post(() -> {
                if (session != generation) return;
                status.setText(data.isEmpty() ? "启用后台记录后，曲线会随采样逐步更新。"
                        : "每分钟采样 · 未采集的时段留空");
                chargeChart.update(data, end);
                temperatureChart.update(data, end);
            });
        } catch (RuntimeException error) {
            Log.w("PicoPower", "Could not load battery history", error);
            main.post(() -> {
                if (session == generation) status.setText("暂时无法读取历史记录");
            });
        }
    }

    private final class Chart extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path line = new Path();
        private final Path area = new Path();
        private final Path dots = new Path();
        private final SimpleDateFormat date = new SimpleDateFormat("MM-dd", Locale.getDefault());
        private final boolean temperature;
        private final int accent;
        private final String title;
        private List<BatteryHistory.Sample> samples = Collections.emptyList();
        private long start;
        private long end;
        private int low;
        private int high;
        private int latest = BatteryHistory.UNKNOWN;
        private String latestReading = "—";

        Chart(Context context, boolean temperature) {
            super(context);
            this.temperature = temperature;
            accent = temperature ? AMBER : MINT;
            title = temperature ? "电池温度" : "电量";
            setContentDescription(title + "，暂无数据");
        }

        private int value(BatteryHistory.Sample sample) {
            return temperature ? sample.temperature : sample.level;
        }

        private String reading(int value) {
            return temperature ? Power.fmt("%.1f °C", value / 10.) : value + "%";
        }

        void update(List<BatteryHistory.Sample> samples, long end) {
            this.samples = samples;
            this.end = end;
            start = end - BatteryHistory.WEEK_MINUTES;
            int minimum = Integer.MAX_VALUE;
            int maximum = Integer.MIN_VALUE;
            latest = BatteryHistory.UNKNOWN;
            for (BatteryHistory.Sample sample : samples) {
                int value = value(sample);
                if (value == BatteryHistory.UNKNOWN) continue;
                minimum = Math.min(minimum, value);
                maximum = Math.max(maximum, value);
                latest = value;
            }
            boolean hasData = latest != BatteryHistory.UNKNOWN;
            if (hasData) {
                low = temperature ? Math.floorDiv(minimum, 50) * 50 : 0;
                high = temperature ? Math.max(low + 50, -Math.floorDiv(-maximum, 50) * 50) : 100;
            }
            latestReading = hasData ? reading(latest) : "—";
            setContentDescription(!hasData ? title + "，暂无数据"
                    : title + "，最近记录 " + latestReading + "，范围 " + reading(minimum) + " 至 " + reading(maximum));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(SURFACE);
            canvas.drawRoundRect(0, 0, width, height, dp(16), dp(16), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(LINE);
            paint.setStrokeWidth(1);
            canvas.drawRoundRect(.5f, .5f, width - .5f, height - .5f, dp(16), dp(16), paint);
            paint.setStyle(Paint.Style.FILL);
            label(canvas, title, dp(15), dp(24), 13, MUTED, MEDIUM, Paint.Align.LEFT);
            label(canvas, latestReading, width - dp(15), dp(27), 22, accent, DISPLAY, Paint.Align.RIGHT);
            if (latest == BatteryHistory.UNKNOWN) {
                label(canvas, "暂无数据", width / 2, dp(91), 13, MUTED, REGULAR, Paint.Align.CENTER);
                return;
            }

            float left = dp(57);
            float right = width - dp(15);
            float top = dp(47);
            float bottom = height - dp(28);
            if (right <= left || bottom <= top) return;
            for (int row = 0; row < 3; row++) {
                float y = top + (bottom - top) * row / 2;
                paint.setColor(LINE);
                paint.setStrokeWidth(dp(1));
                canvas.drawLine(left, y, right, y, paint);
                label(canvas, reading(high - (high - low) * row / 2), left - dp(6), y + dp(4),
                        10, MUTED, REGULAR, Paint.Align.RIGHT);
            }
            label(canvas, date.format(new Date(start * BatteryHistory.MINUTE_MS)), left, height - dp(9),
                    10, MUTED, REGULAR, Paint.Align.LEFT);
            if (right - left >= dp(110)) {
                label(canvas, date.format(new Date((start + end) / 2 * BatteryHistory.MINUTE_MS)),
                        (left + right) / 2, height - dp(9), 10, MUTED, REGULAR, Paint.Align.CENTER);
            }
            label(canvas, "现在", right, height - dp(9), 10, MUTED, REGULAR, Paint.Align.RIGHT);

            line.rewind();
            area.rewind();
            dots.rewind();
            long previous = Long.MIN_VALUE;
            float previousX = 0;
            float startX = 0;
            for (BatteryHistory.Sample sample : samples) {
                int value = value(sample);
                if (value == BatteryHistory.UNKNOWN) continue;
                float x = left + (right - left) * (sample.minute - start) / BatteryHistory.WEEK_MINUTES;
                float y = bottom - (bottom - top) * (value - low) / (high - low);
                if (sample.minute - 1 == previous) {
                    line.lineTo(x, y);
                    area.lineTo(x, y);
                } else {
                    if (previous != Long.MIN_VALUE) closeArea(previousX, startX, bottom);
                    line.moveTo(x, y);
                    area.moveTo(x, bottom);
                    area.lineTo(x, y);
                    dots.addCircle(x, y, dp(2), Path.Direction.CW);
                    startX = x;
                }
                previous = sample.minute;
                previousX = x;
            }
            closeArea(previousX, startX, bottom);
            paint.setColor(TEXT);
            int hue = accent & 0x00ffffff;
            paint.setShader(new LinearGradient(0, top, 0, bottom,
                    0x38000000 | hue, hue, Shader.TileMode.CLAMP));
            canvas.drawPath(area, paint);
            paint.setShader(null);
            paint.setColor(accent);
            canvas.drawPath(dots, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(line, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void closeArea(float lastX, float firstX, float bottom) {
            area.lineTo(lastX, bottom);
            area.lineTo(firstX, bottom);
            area.close();
        }

        private void label(Canvas canvas, String text, float x, float y, int size, int color, Typeface font,
                           Paint.Align align) {
            paint.setColor(color);
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size,
                    getResources().getDisplayMetrics()));
            paint.setTextAlign(align);
            paint.setTypeface(font);
            canvas.drawText(text, x, y, paint);
        }
    }
}
