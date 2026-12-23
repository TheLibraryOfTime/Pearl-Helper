package dev.pearl;

/** Free-air cross section of the discrete projectile envelope, in player-relative coordinates. */
final class Envelope {
    static final int TICKS=260;
    private static final double[] S=new double[TICKS], G=new double[TICKS];
    static {
        double s=0,g=0,ds=1,dg=0;
        for(int i=0;i<TICKS;i++) {
            ds*=.99f;
            dg=(dg+.03)*.99f;
            S[i]=s+=ds;
            G[i]=g+=dg;
        }
    }

    // At tick i a sphere of radius 1.5*S[i] is displaced by the inherited
    // motion and gravity. Intersect its horizontal slice with the bearing ray.
    static double radius(double drop,double eye,double along,double across,double vertical) {
        double far=0;
        for(int i=0;i<TICKS;i++) {
            double s=S[i],dy=eye+drop+vertical*s-G[i];
            double disc=(2.25-across*across)*s*s-dy*dy;
            if(disc>=0) far=Math.max(far,s*along+Math.sqrt(disc));
            else if(dy < -1.5*s) break;
        }
        return far;
    }
}
