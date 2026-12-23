package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import java.util.ArrayList;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;

/** Free-air envelope for a release now. Obstacles are checked by the target solver. */
final class RangeDome {
    private static final int SIDES=40,LEVELS=8;
    private final Vec3[][] mesh=new Vec3[LEVELS+1][SIDES];
    private Vec3 previous;
    private double height;
    private final ArrayList<Vec3[]> skirt=new ArrayList<>();
    private final Vec3[] edge=new Vec3[SIDES];
    private Vec3 anchor;
    private int refresh;
    private boolean terrain;
    private boolean loaded(Vec3 pos) {
        return mc.level.getChunkSource().hasChunk((int)Math.floor(pos.x)>>4,(int)Math.floor(pos.z)>>4);
    }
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
                for(int t=0;t<(terrain?Envelope.TICKS:150);t++) {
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
    private void extend(Vec3 motion,double eye) {
        anchor=me.position();
        refresh=me.tickCount+10;
        skirt.clear();
        java.util.Arrays.fill(edge,null);
        Vec3[] previousRow=mesh[0].clone();
        double bottom=anchor.y-mc.level.getMinY();
        for(int depth=0;depth<bottom;depth+=5) {
            double drop=Math.min(bottom,depth+5);
            Vec3[] row=new Vec3[SIDES];
            boolean more=false;
            for(int j=0;j<SIDES;j++) {
                Vec3 prev=previousRow[j];
                if(prev==null || edge[j]!=null) continue;
                double angle=j*2*Math.PI/SIDES,c=Math.cos(angle),s=Math.sin(angle);
                double r=Envelope.radius(drop,eye,c*motion.x+s*motion.z,c*motion.z-s*motion.x,motion.y);
                if(r<=0) continue;
                Vec3 next=new Vec3(c*r,-drop,s*r);
                Vec3 start=anchor.add(prev).add(0,.002,0),end=anchor.add(next);
                if(!loaded(start) || !loaded(end)) continue;
                var hit=mc.level.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,me));
                if(hit.getType()==HitResult.Type.BLOCK) {
                    row[j]=edge[j]=hit.getLocation().subtract(anchor);
                } else {
                    row[j]=next;
                    more=true;
                }
            }
            skirt.add(row);
            if(!more) break;
            previousRow=row;
        }
    }
    private Pt point(GuiGraphics g,Vec3 offset) {
        return offset==null?null:project(g,anchor.add(offset));
    }
    private void lower(GuiGraphics g) {
        Vec3[] previousRow=mesh[0];
        for(Vec3[] row:skirt) {
            for(int j=0;j<SIDES;j++) {
                if(row[j]==null) continue;
                Pt current=point(g,row[j]);
                if(j%4==0) line(g,point(g,previousRow[j]),current,0x8852e0b8,1);
                int next=(j+1)%SIDES;
                if(edge[j]!=row[j] && edge[next]!=row[next]) line(g,current,point(g,row[next]),0x4852e0b8,1);
            }
            previousRow=row;
        }
        for(int j=0;j<SIDES;j++) {
            int next=(j+1)%SIDES;
            if(edge[j]==null) continue;
            if(edge[next]==null || Math.abs(edge[j].y-edge[next].y)>12) {
                marker(g,anchor.add(edge[j]),MINT,1);
                continue;
            }
            line(g,point(g,edge[j]),point(g,edge[next]),MINT,2);
        }
    }
    void draw(GuiGraphics g) {
        Vec3 motion=Config.STRIKE_ENGINE.on()?Launch.carry(me):Flight.inertia(me);
        double eye=me.getEyeHeight()-.1;
        boolean changed=previous==null || motion.distanceToSqr(previous)>1e-6 || eye!=height || terrain!=Config.MAP_ENGINE.v3();
        terrain=Config.MAP_ENGINE.v3();
        if(changed) rebuild(motion,eye);
        if(terrain && (changed || anchor==null || anchor.distanceToSqr(me.position())>.0001 || me.tickCount>=refresh))
            extend(motion,eye);
        Pt[] last=new Pt[SIDES];
        for(int i=0;i<=LEVELS;i++) {
            Pt first=null,prev=null;
            for(int j=0;j<SIDES;j++) {
                Pt pt=project(g,me.position().add(mesh[i][j]));
                if(j==0) first=pt;
                if(i<LEVELS) line(g,prev,pt,i==0 && !terrain?MINT:0x5852e0b8,1);
                if(j%4==0) line(g,last[j],pt,0x7752e0b8,1);
                last[j]=prev=pt;
            }
            line(g,prev,first,i==0 && !terrain?MINT:0x5852e0b8,1);
        }
        if(terrain) lower(g);
    }
}
