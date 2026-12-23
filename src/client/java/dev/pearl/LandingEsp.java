package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.*;
import static dev.pearl.Config.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Pearl.*;

final class LandingEsp {
    private static final int[][] FACES={{0,1,5,4},{2,3,7,6},{0,1,3,2},{4,5,7,6},{0,2,6,4},{1,3,7,5}};
    static void draw(GuiGraphics g,Flight.Path path) {
        if(!ESP.on() || path.block()==null) return;
        var hit=path.block();
        AABB bounds=Assist.surface(hit);
        Vec3 landing=path.landing();
        var player=me.getBoundingBox().move(landing.subtract(me.position()));
        int color=colors[TINT.value];
        if(DYNAMIC.on()) {
            Vec3 local=path.end().subtract(bounds.getCenter());
            boolean edge=false;
            for(Direction.Axis axis:Direction.Axis.values()) {
                if(axis!=hit.getDirection().getAxis() && size(bounds,axis)/2-Math.abs(local.get(axis))<.16) edge=true;
            }
            boolean danger=!mc.level.noCollision(me,player.deflate(.001)) ||
                    mc.level.noCollision(me,player.expandTowards(0,-3,0)) ||
                    mc.level.getFluidState(net.minecraft.core.BlockPos.containing(landing)).is(FluidTags.LAVA);
            if(danger) color=RED; else if(edge) color=GOLD;
        }
        if(HITBOX.on()) box(g,player,color);
        if(SCATTER.on()) spread(g,path);
        Pt[] pts=new Pt[8];
        for(int i=0;i<8;i++) pts[i]=project(g,new Vec3((i&1)==0?bounds.minX:bounds.maxX,
                (i&2)==0?bounds.minY:bounds.maxY,(i&4)==0?bounds.minZ:bounds.maxZ));
        int mode=SHAPE.value;
        double alpha=FILL.value*.01*(mode==5?.6+.4*Math.sin(now()*.006):1);
        Vec3 view=mc.gameRenderer.getMainCamera().position();
        for(Direction face:Direction.values()) {
            if(mode==3 && face!=hit.getDirection()) continue;
            Vec3 normal=face.getUnitVec3();
            if(mode!=3 && view.subtract(bounds.getCenter()).dot(normal)<size(bounds,face.getAxis())*.5) continue;
            int[] ids=FACES[face.ordinal()];
            Pt[] q={pts[ids[0]],pts[ids[1]],pts[ids[2]],pts[ids[3]]};
            if(mode!=0 && mode!=4 && alpha>0) fill(g,q,(color&0xffffff)|((int)(255*alpha)<<24));
            if(mode!=1) for(int i=0;i<4;i++) {
                Pt a=q[i],b=q[(i+1)%4];
                if(a==null || b==null) continue;
                if(mode==4) {
                    line(g,a,towards(a,b),color,EDGE.value); line(g,b,towards(b,a),color,EDGE.value);
                } else line(g,a,b,color,EDGE.value);
            }
        }
        if(IMPACT.on()) marker(g,path.end(),color,1);
        Pt p=project(g,path.end());
        if(p!=null && (METERS.on() || TIME.on())) {
            String s=(METERS.on()?fmt("%.1fm ",me.position().distanceTo(path.end())):"")+
                    (TIME.on()?fmt("%.2fs",(path.points().size()-1)/20d):"");
            g.drawString(mc.font,s,(int)p.x()+7,(int)p.y()-12,WHITE);
        }
    }
    private static double size(AABB box,Direction.Axis axis) {
        return switch(axis) { case X -> box.maxX-box.minX; case Y -> box.maxY-box.minY; case Z -> box.maxZ-box.minZ; };
    }
    private static Pt towards(Pt a,Pt b) { return new Pt(.76f*a.x()+.24f*b.x(),.76f*a.y()+.24f*b.y()); }
    private static void fill(GuiGraphics g,Pt[] q,int color) {
        float min=g.guiHeight(),max=0;
        for(Pt p:q) {
            if(p==null) return;
            min=Math.min(min,p.y());max=Math.max(max,p.y());
        }
        for(int y=Math.max(0,(int)min);y<Math.min(g.guiHeight(),max);y++) {
            float l=g.guiWidth(),r=0;
            for(int i=0;i<4;i++) {
                Pt a=q[i],b=q[(i+1)%4];
                if((a.y()>y+.5)==(b.y()>y+.5)) continue;
                float x=a.x()+(b.x()-a.x())*(y+.5f-a.y())/(b.y()-a.y());
                l=Math.min(l,x);r=Math.max(r,x);
            }
            if(l<r) g.fill((int)l,y,(int)Math.ceil(r),y+1,color);
        }
    }
    private static long sampled;
    private static final java.util.List<Vec3> samples=new java.util.ArrayList<>();
    private static void spread(GuiGraphics g,Flight.Path path) {
        if(now()-sampled>=100) {
            sampled=now(); samples.clear();
            var points=path.points();
            if(points.size()<3) return;
            Vec3 origin=points.getFirst();
            Vec3 v=points.get(1).subtract(origin).scale(1/Flight.DRAG).add(0,.03,0);
            var rng=new java.util.Random(712);
            for(int i=0;i<12;i++) {
                var noise=new Vec3(rng.nextDouble()-rng.nextDouble(),rng.nextDouble()-rng.nextDouble(),
                        rng.nextDouble()-rng.nextDouble()).scale(.0172275*Flight.SPEED);
                var sample=Flight.trace(me,origin,v.add(noise));
                if(sample.hit()) samples.add(sample.end());
            }
        }
        for(Vec3 v:samples) {
            Pt p=project(g,v);
            if(p!=null) g.fill((int)p.x(),(int)p.y(),(int)p.x()+2,(int)p.y()+2,GOLD);
        }
    }
}
