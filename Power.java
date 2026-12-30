package local.pico.power;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import static local.pico.power.Appearance.*;

public final class Power extends Activity {
    static final String OPEN_HISTORY = "local.pico.power.OPEN_HISTORY";
    private static final int DETAIL_HEIGHT = 300;
    final Feed f=new Feed();
    Panel panel;
    HistoryView history;
    ScrollView scroll;
    boolean expanded;
    boolean visible;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        expanded=state!=null && state.getBoolean("expanded");
        panel=new Panel();
        panel.setOnClickListener(v->setExpanded(!expanded));
        history=new HistoryView(this);
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(panel,new LinearLayout.LayoutParams(-1,0));
        content.addView(history,new LinearLayout.LayoutParams(-1,-2));
        scroll=new ScrollView(this);
        scroll.setBackground(surface(BACKGROUND,LINE,22*getResources().getDisplayMetrics().density));
        scroll.setClipToOutline(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        setContentView(scroll);
        if(state==null && OPEN_HISTORY.equals(getIntent().getAction())) openHistory();
        else setExpanded(expanded);
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putBoolean("expanded",expanded);
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        if(OPEN_HISTORY.equals(intent.getAction())) openHistory();
    }
    private void openHistory(){
        setExpanded(true);
        scroll.post(()->scroll.smoothScrollTo(0,history.getTop()));
    }
    private void setExpanded(boolean expanded){
        this.expanded=expanded;
        history.setVisibility(expanded?View.VISIBLE:View.GONE);
        history.setReading(expanded && visible);
        if(!expanded) scroll.scrollTo(0,0);
        Rect r=getWindowManager().getCurrentWindowMetrics().getBounds();
        int[] size=Meter.bounds(r.width(),r.height(),getResources().getDisplayMetrics().density,expanded);
        ViewGroup.LayoutParams panelSize=panel.getLayoutParams();
        panelSize.height=expanded?Math.round(size[0]*DETAIL_HEIGHT/320f):size[1];
        panel.setLayoutParams(panelSize);
        int height=expanded?Math.min(r.height(),size[0]*2):size[1];
        getWindow().setLayout(size[0],height);
        render();
    }
    @Override protected void onStart(){
        super.onStart();visible=true;history.setReading(expanded);f.screen=this::render;f.sync(this);render();
    }
    @Override protected void onResume(){
        super.onResume();
        if(HistoryService.enabled(this) && !HistoryService.start(this)){
            Toast.makeText(this,"暂时无法开始后台记录",Toast.LENGTH_SHORT).show();
        }
    }
    @Override protected void onStop(){
        visible=false;history.setReading(false);f.screen=null;f.sync(this);super.onStop();
    }
    @Override protected void onDestroy(){
        history.close();
        super.onDestroy();
    }
    static String fmt(String pattern,Object... args){return String.format(Locale.US,pattern,args);}
    void render(){
        panel.setContentDescription("电池净功率 "+panel.powerText()+"，电量 "+f.percent()
                +"，供电上限 "+panel.limitText()+(expanded?"，点击收起":"，点击展开"));
        panel.invalidate();
    }
    final class Panel extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Meter meter = f.m;
        Panel() { super(Power.this); }

        String powerText() { return Double.isFinite(f.now) ? powerNumber(f.now) + " W" : "采样中"; }

        String limitText() {
            if (f.plug == 0) return "未接电源";
            return Double.isFinite(f.limit) ? fmt("%.1f W", f.limit) : "未上报";
        }

        private String powerNumber(double watts) {
            if (Math.abs(watts) < .05) return "0.0";
            return fmt("%+.1f", watts).replace('-', '−');
        }

        private int flowColor(double watts) {
            return watts >= .05 ? MINT : watts <= -.05 ? AMBER : MUTED;
        }

        private float text(Canvas canvas, String value, float x, float y, float size, int color,
                           Typeface font, Paint.Align align) {
            paint.setColor(color);
            paint.setTextSize(size);
            paint.setTextAlign(align);
            paint.setTypeface(font);
            canvas.drawText(value, x, y, paint);
            return paint.measureText(value);
        }

        @Override protected void onDraw(Canvas canvas) {
            int height = expanded ? DETAIL_HEIGHT : 144;
            float scale = Math.min(getWidth() / 320f, getHeight() / (float)height);
            canvas.save();
            canvas.translate((getWidth() - 320 * scale) / 2, (getHeight() - height * scale) / 2);
            canvas.scale(scale, scale);
            overview(canvas);
            if (expanded) detail(canvas);
            canvas.restore();
        }

        private void overview(Canvas canvas) {
            int tint = flowColor(f.now);
            text(canvas, "电池净功率", 18, 28, 13, MUTED, MEDIUM, Paint.Align.LEFT);
            if (Double.isFinite(f.now)) {
                float width = text(canvas, powerNumber(f.now), 17, 69, 41, TEXT, DISPLAY, Paint.Align.LEFT);
                text(canvas, "W", 22 + width, 68, 16, MUTED, REGULAR, Paint.Align.LEFT);
            } else {
                text(canvas, "—", 17, 69, 41, MUTED, DISPLAY, Paint.Align.LEFT);
            }
            String state = !Double.isFinite(f.now) ? "采样中"
                    : f.now >= .05 ? "净充电" : f.now <= -.05 ? "净放电" : "功率平衡";
            paint.setColor(tint);
            canvas.drawCircle(21, 91, 3, paint);
            text(canvas, state, 30, 95, 12, tint, MEDIUM, Paint.Align.LEFT);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(4);
            paint.setColor(LINE);
            canvas.drawCircle(246, 56, 27, paint);
            if (f.fraction > 0) {
                paint.setColor(MINT);
                canvas.drawArc(219, 29, 273, 83, -90, (float)(360 * f.fraction), false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            text(canvas, f.percent(), 246, 62, 16, TEXT, MEDIUM, Paint.Align.CENTER);
            if (f.temp >= -500 && f.temp <= 1200) {
                text(canvas, fmt("%.1f °C", f.temp / 10.), 246, 101, 12, MUTED, REGULAR, Paint.Align.CENTER);
            }
            paint.setColor(MUTED);
            paint.setStrokeWidth(1.6f);
            int wing = expanded ? 28 : 24;
            int tip = expanded ? 23 : 29;
            canvas.drawLine(290, wing, 295, tip, paint);
            canvas.drawLine(295, tip, 300, wing, paint);

            paint.setColor(LINE);
            canvas.drawRect(18, 111, 302, 112, paint);
            float label = text(canvas, "供电上限", 18, 132, 11, MUTED, REGULAR, Paint.Align.LEFT);
            text(canvas, limitText(), 25 + label, 132, 12, TEXT, MEDIUM, Paint.Align.LEFT);
            if (f.mv >= 1000 && f.mv <= 20000) {
                text(canvas, fmt("电池 %.2f V", f.mv / 1000.), 302, 132, 12, MUTED, REGULAR, Paint.Align.RIGHT);
            }
        }

        private void detail(Canvas canvas) {
            paint.setColor(SURFACE);
            canvas.drawRoundRect(12, 147, 308, 265, 15, 15, paint);
            text(canvas, "近 5 分钟", 23, 168, 12, TEXT, MEDIUM, Paint.Align.LEFT);
            if (f.minutes >= 0) {
                text(canvas, fmt("%s约 %d 小时 %02d 分", f.now > 0 ? "充满" : "耗尽",
                        f.minutes / 60, f.minutes % 60), 297, 168, 11, MUTED, REGULAR, Paint.Align.RIGHT);
            }
            paint.setColor(LINE);
            paint.setStrokeWidth(1);
            canvas.drawLine(23, 205, 297, 205, paint);
            double range = Double.isFinite(meter.peak) ? Math.max(1, Math.abs(meter.peak)) : 1;
            float previousX = 0;
            float previousY = 0;
            boolean connect = false;
            for (int i = 0; i < meter.count; i++) {
                int index = meter.index(i);
                double value = meter.watts[index];
                if (!Double.isFinite(value)) {
                    connect = false;
                    continue;
                }
                float x = 297 - (meter.times[meter.index(0)] - meter.times[index]) * 274f / 299;
                float y = 205 - (float)(value / range) * 25;
                paint.setColor(flowColor(value));
                paint.setStrokeWidth(1.75f);
                if (connect && previousX - x < 2) canvas.drawLine(previousX, previousY, x, y, paint);
                if (!connect || i == 0) canvas.drawCircle(x, y, i == 0 ? 2.8f : 1, paint);
                previousX = x;
                previousY = y;
                connect = true;
            }
            if (Double.isFinite(meter.mean)) {
                text(canvas, "平均  " + powerNumber(meter.mean) + " W", 23, 251, 12, TEXT, MEDIUM, Paint.Align.LEFT);
                text(canvas, "峰值  " + powerNumber(meter.peak) + " W", 297, 251, 12, TEXT, MEDIUM, Paint.Align.RIGHT);
            }
            if (Double.isFinite(f.limit)) {
                text(canvas, fmt("供电规格  %.2f V × %.2f A", f.maxUv / 1e6, f.maxUa / 1e6),
                        18, 286, 12, MUTED, REGULAR, Paint.Align.LEFT);
            } else if (f.plug == 0 && Double.isFinite(f.now) && f.now <= 0) {
                text(canvas, fmt("整机约 %.1f W", Math.abs(f.now)), 18, 286, 12, MUTED, REGULAR, Paint.Align.LEFT);
            }
            if (Math.abs((long)f.ua) <= 30000000) {
                text(canvas, fmt("电池电流  %+.2f A", f.ua / 1e6), 302, 286, 12, MUTED, REGULAR, Paint.Align.RIGHT);
            }
        }
    }
}
