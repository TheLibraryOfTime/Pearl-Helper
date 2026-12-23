package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;

/** Free-air envelope for a release now. Obstacles are checked by the target solver. */
final class RangeDome {
    private static final int SIDES=40,LEVELS=8;
    private final Vec3[][] mesh=new Vec3[LEVELS+1][SIDES];
    private Vec3 previous;
    private double height;
    private void rebuild(Vec3 motion,double eye) {
        previous=motion;
        height=eye;
        for(int i=0;i<=LEVELS;i++) {
            double pitch=i*Math.PI/(2*LEVELS);
            for(int j=0;j<SIDES;j++) {
                double yaw=j*2*Math.PI/SIDES;
                Vec3 ray=new Vec3(Math.cos(yaw)*Math.cos(pitch),Math.sin(pitch),Math.sin(yaw)*Math.cos(pitch));
                double radius=0,s=0,g=0,ds=1,dg=0;
                // At each tick all launch directions form a sphere. Intersect the ray
                // with its far surface and keep the furthest reachable point.
                for(int t=0;t<150;t++) {
                    ds*=Flight.DRAG;
                    dg=(dg+.03)*Flight.DRAG;
                    s+=ds; g+=dg;
                    double y=eye-g;
                    double along=motion.dot(ray)*s+y*ray.y;
                    double sq=motion.lengthSqr()*s*s+2*s*motion.y*y+y*y;
                    double det=along*along-sq+Flight.SPEED*Flight.SPEED*s*s;
                    if(det>=0) radius=Math.max(radius,along+Math.sqrt(det));
                }
                mesh[i][j]=ray.scale(radius);
            }
        }
    }
    void draw(GuiGraphics g) {
        Vec3 motion=Config.STRIKE_ENGINE.on()?Launch.carry(me):Flight.inertia(me);
        double eye=me.getEyeHeight()-.1;
        if(previous==null || motion.distanceToSqr(previous)>1e-6 || eye!=height) rebuild(motion,eye);
        Pt[] last=new Pt[SIDES];
        for(int i=0;i<=LEVELS;i++) {
            Pt first=null,prev=null;
            for(int j=0;j<SIDES;j++) {
                Pt pt=project(g,me.position().add(mesh[i][j]));
                if(j==0) first=pt;
                if(i<LEVELS) line(g,prev,pt,i==0?MINT:0x5852e0b8,1);
                if(j%4==0) line(g,last[j],pt,0x7752e0b8,1);
                last[j]=prev=pt;
            }
            line(g,prev,first,i==0?MINT:0x5852e0b8,1);
        }
    }
}
