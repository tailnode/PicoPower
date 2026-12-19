package local.pico.power;

final class Meter {
    static final int WINDOW = 300;
    final double[] watts = new double[WINDOW];
    final long[] times = new long[WINDOW];
    int count, next;
    double mean, peak, meanCurrent;
    private final double[] amps = new double[WINDOW];

    static int[] bounds(int width,int height,float density,boolean expanded){
        int h=expanded?320:144;
        float scale=Math.min(density,Math.min(width/320f,height/(float)h));
        return new int[]{Math.max(1,Math.round(320*scale)),Math.max(1,Math.round(h*scale))};
    }
    static double supplyLimit(int plug,int uv,int ua){
        if(plug<=0 || uv<1000000 || uv>50000000 || ua<=0 || ua>10000000) return Double.NaN;
        return uv*(double)ua/1e12;
    }
    static double load(double input, double net) {
        return Double.isFinite(input) && input>=0 && input<=240 && Double.isFinite(net) && input>=net ? input-net : Double.NaN;
    }
    static double power(int ua, int mv) {
        if (Math.abs((long)ua) > 30000000 || mv < 1000 || mv > 20000) return Double.NaN;
        return ua * (double)mv / 1e9;
    }
    int index(int age) { return (next + WINDOW - 1 - age) % WINDOW; }
    void add(long sec, int ua, int mv) {
        while (count > 0 && sec - times[index(count-1)] >= WINDOW) count--;
        watts[next] = power(ua,mv);
        amps[next] = ua / 1e6;
        times[next] = sec;
        next = (next+1)%WINDOW;
        count = Math.min(count+1, WINDOW);
        double sum=0, current=0;
        peak=Double.NaN;
        int n=0;
        for(int i=0;i<count;i++) {
            int j=index(i);
            if(!Double.isFinite(watts[j])) continue;
            if(n==0 || Math.abs(watts[j])>Math.abs(peak)) peak=watts[j];
            sum+=watts[j]; current+=amps[j]; n++;
        }
        mean=n==0 ? Double.NaN : sum/n;
        meanCurrent=n==0 ? Double.NaN : current/n;
    }
    // Estimate at constant current only after a stable direction for 30 samples.
    int minutes(double fraction, int remainingUah) {
        if(count<30 || !(fraction>0 && fraction<=1) || remainingUah<=0 || remainingUah>30000000
           || !Double.isFinite(meanCurrent) || Math.abs(meanCurrent)<0.05) return -1;
        for(int i=0;i<count;i++) if(!(watts[index(i)]*meanCurrent>0)) return -1;
        double ah=remainingUah/1e6;
        if(ah/fraction>30) return -1;
        double hours=meanCurrent>0 ? (ah/fraction-ah)/meanCurrent : -ah/meanCurrent;
        return (int)Math.round(hours*60);
    }
}
