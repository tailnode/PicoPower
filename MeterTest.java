package local.pico.power;
public class MeterTest {
    static void check(boolean ok) { if(!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        check(Math.abs(Meter.power(-1259000,7615)+9.587285)<1e-6);
        check(Double.isNaN(Meter.power(Integer.MIN_VALUE,7600)));
        check(Double.isNaN(Meter.power(500000,0)));
        check(Meter.power(0,7600)==0);
        check(Meter.load(15,-10)==25 && Meter.load(35,20)==15 && Meter.load(0,-12)==12);
        check(Double.isNaN(Meter.load(Double.NaN,-10)) && Double.isNaN(Meter.load(5,6)));
        check(Double.isNaN(Meter.load(-1,-10)) && Double.isNaN(Meter.load(250,10)));
        check(java.util.Arrays.equals(Meter.bounds(1920,1080,2.5f,false),new int[]{800,360}));
        check(java.util.Arrays.equals(Meter.bounds(300,200,2,true),new int[]{200,200}));
        check(java.util.Arrays.equals(Meter.bounds(200,500,2,false),new int[]{200,90}));
        check(Math.abs(Meter.supplyLimit(1,9000000,2220000)-19.98)<1e-6);
        check(Meter.supplyLimit(2,5000000,3000000)==15);
        check(Double.isNaN(Meter.supplyLimit(0,9000000,2220000)));
        check(Double.isNaN(Meter.supplyLimit(1,0,2220000)));
        check(Double.isNaN(Meter.supplyLimit(1,9000000,-1)));
        check(Double.isNaN(Meter.supplyLimit(1,Integer.MAX_VALUE,2220000)));
        Meter m=new Meter();
        check(m.minutes(.5,3000000)==-1);
        for(int i=0;i<320;i++) m.add(i,2000000,7500);
        check(m.count==300 && m.mean==15 && m.minutes(.5,3000000)==90);
        check(m.minutes(0,3000000)==-1 && m.minutes(.5,Integer.MIN_VALUE)==-1);
        m.add(320,-3000000,7500);
        check(m.peak==-22.5 && m.minutes(.5,3000000)==-1);
        m.add(620,Integer.MIN_VALUE,7500);
        check(m.count==1 && Double.isNaN(m.mean));
        for(int i=1000;i<1030;i++) m.add(i,-1000000,7500);
        check(m.minutes(.5,3000000)==180);
        System.out.println("Meter tests passed");
    }
}
