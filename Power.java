package local.pico.power;

import android.app.*;
import android.graphics.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class Power extends Activity {
    final Feed f=new Feed();
    Panel panel;
    boolean expanded;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        expanded=state!=null && state.getBoolean("expanded");
        panel=new Panel();
        panel.setOnClickListener(v->{ expanded=!expanded; resize(); render(); });
        panel.setOnLongClickListener(v->{ enterInput(); return true; });
        setContentView(panel);
        resize();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putBoolean("expanded",expanded);
    }
    void resize(){
        Rect r=getWindowManager().getCurrentWindowMetrics().getBounds();
        int[] size=Meter.bounds(r.width(),r.height(),getResources().getDisplayMetrics().density,expanded);
        getWindow().setLayout(size[0],size[1]);
        Log.i("PicoPower",fmt("expanded=%b task=%dx%d request=%dx%d",expanded,r.width(),r.height(),size[0],size[1]));
    }
    void enterInput(){
        if(f.plug<=0){Toast.makeText(this,"请先接入电源",Toast.LENGTH_SHORT).show();return;}
        EditText field=new EditText(this); field.setHint("功率计读数（W）");
        field.setInputType(8194);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("实测输入功率")
            .setMessage("请填 USB 功率计当前读数，不要填额定功率。固定值 60 秒后失效。整机估算含转换损耗。")
            .setView(field).setPositiveButton("应用",null).setNegativeButton("取消",null)
            .setNeutralButton("清除",(d,i)->{f.manual=Double.NaN;f.refresh();}).show();
        dialog.getButton(-1).setOnClickListener(v->{
            String value=field.getText().toString().trim().replace(',','.');
            if(!value.matches("[0-9]{1,3}(\\.[0-9]{1,3})?") || Double.parseDouble(value)>240){field.setError("请输入 0–240 W");return;}
            if(f.plug<=0){field.setError("电源已断开");return;}
            f.manual=Double.parseDouble(value); f.expiry=SystemClock.elapsedRealtime()+60000;
            f.refresh(); dialog.dismiss();
        });
    }
    @Override protected void onStart(){super.onStart();f.screen=this::render;f.sync(this);render();}
    @Override protected void onStop(){f.screen=null;f.sync(this);super.onStop();}
    static String fmt(String pattern,Object... args){return String.format(Locale.US,pattern,args);}
    void render(){
        panel.setContentDescription("供电上限 "+panel.limitText()+"  电池净功率 "+panel.power()+"  "+f.percent()+(expanded?"  收起":"  展开"));
        panel.invalidate();
    }
    final class Panel extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int white=0xfff4f8ff,muted=0xffb2c4d6,green=0xff66edbd,orange=0xffffb270;
        final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
        final Meter m=f.m;
        Panel(){super(Power.this);}
        String power(){return Double.isFinite(f.now)?fmt("%+.1f",f.now):"采样中";}
        String limitText(){
            if(f.plug==0)return "未接电源";
            return Double.isFinite(f.limit)?fmt("%.1f W",f.limit):"未上报";
        }
        void fit(Canvas c,String s,float x,float y,float size,float width,int ink){
            p.setTextSize(size);p.setTypeface(medium);
            label(c,s,x,y,size*Math.min(1,width/Math.max(1,p.measureText(s))),ink,Paint.Align.CENTER);
        }
        int color(double w){return w>0?green:w<0?orange:muted;}
        void label(Canvas c,String s,float x,float y,float size,int ink,Paint.Align align){
            p.setColor(ink);p.setTextSize(size);p.setTextAlign(align);p.setTypeface(medium);
            c.drawText(s,x,y,p);
        }
        @Override protected void onDraw(Canvas c){
            int height=expanded?320:144;
            float k=Math.min(getWidth()/320f,getHeight()/(float)height);
            c.save();c.translate((getWidth()-320*k)/2,(getHeight()-height*k)/2);c.scale(k,k);
            p.setColor(Color.WHITE);
            p.setShader(new LinearGradient(0,0,320,height,0xf0203144,0xe508111f,Shader.TileMode.CLAMP));
            c.drawRoundRect(0,0,320,height,26,26,p);p.setShader(null);
            int tint=color(f.now);
            int blue=0xff9bd4ff;
            fit(c,"供电上限",60,31,14,96,muted);
            fit(c,"电池净功率",170,31,14,110,muted);
            fit(c,"电量",268,31,14,66,muted);
            fit(c,limitText(),60,75,28,95,blue);
            fit(c,power()+(Double.isFinite(f.now)?" W":""),170,75,30,110,tint);
            if(f.fraction>=0){
                fit(c,f.percent(),268,71,26,70,white);
                p.setColor(0xff405365);c.drawRoundRect(239,80,297,84,2,2,p);
                p.setColor(tint);c.drawRoundRect(239,80,239+58*(float)f.fraction,84,2,2,p);
            }
            p.setColor(0x506784a0);c.drawRect(16,97,304,98,p);
            if(Double.isFinite(f.limit)){
                String v=f.maxUv%1000000==0?fmt("%d",f.maxUv/1000000):fmt("%.2f",f.maxUv/1e6);
                fit(c,v+fmt("V × %.2fA",f.maxUa/1e6),60,125,15,101,blue);
            }else if(f.plug==0)fit(c,"电池供电",60,125,14,96,muted);
            if(f.mv>=1000 && f.mv<=20000)fit(c,fmt("电池 %.2f V",f.mv/1000.),170,125,15,105,white);
            if(f.temp>=-500 && f.temp<=1200)fit(c,fmt("%.1f °C",f.temp/10.),268,125,15,75,white);
            if(expanded)detail(c);
            c.restore();
        }
        void detail(Canvas c){
            Paint.Align left=Paint.Align.LEFT,right=Paint.Align.RIGHT;
            label(c,"近 5 分钟",21,162,13,muted,left);
            if(f.minutes>=0)label(c,fmt("%s约 %d 小时 %02d 分",f.now>0?"充满":"耗尽",f.minutes/60,f.minutes%60),298,162,13,muted,right);
            p.setColor(0xff465769);p.setStrokeWidth(1);c.drawLine(22,202,298,202,p);
            double range=Double.isFinite(m.peak)?Math.max(1,Math.abs(m.peak)):1;
            float px=0,py=0;boolean connect=false;
            for(int i=0;i<m.count;i++){
                int j=m.index(i);double value=m.watts[j];
                if(!Double.isFinite(value)){connect=false;continue;}
                float x=298-(m.times[m.index(0)]-m.times[j])*276f/299;
                float y=202-(float)(value/range)*29;
                p.setColor(color(value));p.setStrokeWidth(2);
                if(connect && px-x<2)c.drawLine(px,py,x,y,p);
                c.drawCircle(x,y,i==0?3:1,p);px=x;py=y;connect=true;
            }
            if(Double.isFinite(m.mean)){
                label(c,fmt("平均 %+.1f W",m.mean),21,252,15,white,left);
                label(c,fmt("峰值 %+.1f W",m.peak),298,252,15,white,right);
            }
            label(c,f.flow(),21,277,14,muted,left);
            if(Math.abs((long)f.ua)<=30000000)label(c,fmt("电池电流 %+.2f A",f.ua/1e6),21,301,13,white,left);
            if(f.plug>0)label(c,"长按填写输入功率",298,301,13,muted,right);
        }
    }
}
