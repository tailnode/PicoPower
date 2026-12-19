package local.pico.power;

import android.content.*;
import android.os.*;
import android.util.Log;
import java.util.concurrent.*;
import static android.os.BatteryManager.*;
import static local.pico.power.Power.fmt;

// All mutable display state is confined to the main thread. Only the poller reads system services.
final class Feed {
    final Meter m=new Meter();
    private ScheduledExecutorService worker;
    private final Handler main=new Handler(Looper.getMainLooper());
    Runnable screen;
    int mv,ua,temp=-999,plug=-1,minutes=-1;
    double fraction=-1,now=Double.NaN,manual=Double.NaN;
    int maxUv,maxUa;
    double limit=Double.NaN;
    long expiry;
    void sync(Context context){
        if(screen==null){
            if(worker!=null) worker.shutdownNow();
            worker=null; manual=Double.NaN;
        } else if(worker==null){
            Context app=context.getApplicationContext();
            BatteryManager bm=app.getSystemService(BatteryManager.class);
            if(bm==null) throw new IllegalStateException("BatteryManager unavailable");
            ScheduledExecutorService session=Executors.newSingleThreadScheduledExecutor();
            worker=session;
            session.scheduleWithFixedDelay(()->{
                try {
                    Intent b=app.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    int current=bm.getIntProperty(BATTERY_PROPERTY_CURRENT_NOW);
                    int charge=bm.getIntProperty(BATTERY_PROPERTY_CHARGE_COUNTER);
                    main.post(()->{if(worker==session) update(b,current,charge);});
                }catch(RuntimeException e){
                    Log.e("PicoPower","Battery query failed",e);
                    main.post(()->{if(worker==session) update(null,Integer.MIN_VALUE,-1);});
                }
            },0,1,TimeUnit.SECONDS);
        }
    }
    void update(Intent data,int current,int charge){
        Intent b=data==null?new Intent():data;
        int level=b.getIntExtra(EXTRA_LEVEL,-1), scale=b.getIntExtra(EXTRA_SCALE,0);
        fraction=scale>0 && level>=0 && level<=scale ? (double)level/scale : -1;
        mv=b.getIntExtra(EXTRA_VOLTAGE,0);
        temp=b.getIntExtra(EXTRA_TEMPERATURE,-999);
        int source=b.getIntExtra(EXTRA_PLUGGED,-1);
        // Optional battery broadcast extras, in microvolts and microamps, not live USB readings.
        int uv=b.getIntExtra("max_charging_voltage",-1);
        int amps=b.getIntExtra("max_charging_current",-1);
        boolean changed=source!=plug || uv!=maxUv || amps!=maxUa;
        if(changed || SystemClock.elapsedRealtime()>=expiry) manual=Double.NaN;
        maxUv=uv; maxUa=amps; limit=Meter.supplyLimit(source,uv,amps);
        plug=source; ua=current;
        m.add(SystemClock.elapsedRealtime()/1000,ua,mv);
        now=m.watts[m.index(0)]; minutes=m.minutes(fraction,charge);
        if(changed) Log.i("PicoPower",fmt("limit_W=%.2f max_uV=%d max_uA=%d battery_mV=%d net_W=%.2f plugged=%d",limit,maxUv,maxUa,mv,now,plug));
        refresh();
    }
    void refresh(){if(screen!=null) screen.run();}
    String percent(){return fraction<0?"—":fmt("%.0f%%",fraction*100);}
    String flow(){
        double load=Meter.load(plug==0?0:manual,now);
        String input=Double.isFinite(manual)?fmt("手填 %.1f W   ",manual):"";
        return input+(Double.isFinite(load)?fmt("整机约 %.1f W",load):"");
    }
}
