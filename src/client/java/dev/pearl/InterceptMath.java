package dev.pearl;

import java.util.*;

/** Wind position is sampled when the older pearl sweeps its next segment. */
final class InterceptMath {
    record V(double x,double y,double z) {
        V add(V v) { return new V(x+v.x,y+v.y,z+v.z); }
        V sub(V v) { return new V(x-v.x,y-v.y,z-v.z); }
        V mul(double n) { return new V(n*x,n*y,n*z); }
        double dot(V v) { return x*v.x+y*v.y+z*v.z; }
        double length() { return Math.sqrt(dot(this)); }
    }
    record Result(V aim,V point,int ticks,int confidence,double miss,double score) {}
    record Input(V origin,V carry,V player,int age,int delay,double radius,double minDistance,
                 double width,double height,int mode,int minConfidence,boolean samples) {}
    private static final double NOISE=.0172275*1.5;
    private static final V[] SCATTER=new V[32];
    static {
        Random rng=new Random(450);
        for(int i=0;i<32;i+=2) {
            SCATTER[i]=new V(rng.nextDouble()-rng.nextDouble(),rng.nextDouble()-rng.nextDouble(),
                    rng.nextDouble()-rng.nextDouble()).mul(NOISE);
            SCATTER[i+1]=SCATTER[i].mul(-1);
        }
    }
    // Segment / AABB intersection in coordinates relative to the wind charge's centre.
    static boolean crosses(V a,V d,double w,double h) {
        double lo=0,hi=1;
        for(int axis=0;axis<3;axis++) {
            double p=axis==0?a.x:axis==1?a.y:a.z;
            double v=axis==0?d.x:axis==1?d.y:d.z;
            double r=axis==1?h:w;
            if(Math.abs(v)<1e-10) { if(Math.abs(p)>r) return false; continue; }
            double near=(-r-p)/v,far=(r-p)/v;
            lo=Math.max(lo,Math.min(near,far)); hi=Math.min(hi,Math.max(near,far));
            if(lo>hi) return false;
        }
        return true;
    }
    static List<Result> solve(List<V> path,Input in) {
        var choices=new ArrayList<Result>();
        V lift=new V(0,in.height/2-.15,0);
        for(int i=in.delay+1;i+1<path.size();i++) {
            int t=i-in.delay;
            V a=path.get(i),d=path.get(i+1).sub(a);
            V origin=in.origin.add(in.carry.mul(t)).add(lift);
            double margin=Math.clamp((in.age+i-2)/20d,0,.3);
            double w=in.width/2+margin,h=in.height/2+margin;
            if(Math.abs(a.sub(origin).length()-1.5*t)>d.length()+Math.sqrt(2*w*w+h*h)) continue;
            Result best=null;
            // Aim at different points along the pearl's sweep, retaining the best margin.
            for(int j=0;j<=8;j++) {
                V desired=a.add(d.mul(j/8d)).sub(origin);
                if(desired.length()<1e-8) continue;
                V aim=desired.mul(1/desired.length());
                V center=origin.add(aim.mul(1.5*t));
                V rel=a.sub(center);
                if(!crosses(rel,d,w,h)) continue;
                double f=Math.clamp(-rel.dot(d)/Math.max(1e-12,d.dot(d)),0,1);
                V contact=a.add(d.mul(f));
                double distance=contact.sub(in.player).length();
                if(distance<in.minDistance || distance>in.radius) continue;
                double miss=contact.sub(center).length();
                int confidence=100;
                if(in.samples) {
                    int hits=0;
                    for(V noise:SCATTER) if(crosses(rel.sub(noise.mul(t)),d,w,h)) hits++;
                    confidence=hits*100/SCATTER.length;
                    if(confidence<in.minConfidence) continue;
                }
                double score=switch(in.mode) {
                    case 1 -> t*1000-confidence+miss;
                    case 2 -> -confidence+miss+.001*t;
                    case 3 -> distance+.01*miss;
                    default -> t*.55+miss*7-confidence*.12;
                };
                if(best==null || score<best.score) best=new Result(aim,contact,t,confidence,miss,score);
            }
            if(best!=null) choices.add(best);
        }
        choices.sort(Comparator.comparingDouble(Result::score));
        return choices;
    }
}
