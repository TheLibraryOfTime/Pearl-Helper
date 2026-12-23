package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;

public final class Strike extends PanelScreen {
    public float yaw,pitch;
    private Vec3 center;
    private double distance;
    private String safety="";
    private int risk;
    private Flight.Shot sampled;
    private final java.util.List<Vec3> samples=new java.util.ArrayList<>();
    Strike() { super("Pearl Strike"); reset(); }
    private void reset() {
        center=me.position(); distance=50; pitch=56; yaw=me.getYRot();
    }
    public Vec3 eye() { return center.subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance)); }
    public float fov() { return (float)Math.min(54,54*distance/3); }
    public boolean show(Player p) { return p==me || LIVE.on() && me.distanceTo(p)<=RADIUS.value; }
    private Vec3 pick(double x,double y) {
        var camera=mc.gameRenderer.getMainCamera();
        double scale=Math.tan(Math.toRadians(fov()/2))*2/height;
        var dir=new Vector3f(camera.forwardVector())
                .fma((float)((width*.5-x)*scale),camera.leftVector())
                .fma((float)((height*.5-y)*scale),camera.upVector()).normalize();
        var from=camera.position();
        var hit=mc.level.clip(new ClipContext(from,from.add(new Vec3(dir).scale(350)),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,me));
        if(hit.getType()==HitResult.Type.MISS || hit.getLocation().distanceTo(me.position())>RADIUS.value) return null;
        return hit.getLocation();
    }
    private void preview(GuiGraphics g) {
        if(target==null) return;
        if(ROUTE.on() && shot!=null) path(g,shot.path(),MINT);
        marker(g,target,shot==null?RED:MINT,0);
        if(SPREAD.on() && shot!=null) spread(g);
        if(!LAND.on()) return;
        Vec3 base=shot==null?target:shot.path().landing();
        var bounds=me.getBoundingBox().move(base.subtract(me.position()));
        boolean collision=!mc.level.noCollision(me,bounds.deflate(.001));
        boolean fall=mc.level.noCollision(me,bounds.expandTowards(0,-3,0));
        boolean lava=mc.level.getFluidState(BlockPos.containing(base)).is(FluidTags.LAVA)
                || mc.level.getFluidState(BlockPos.containing(base.add(0,-.1,0))).is(FluidTags.LAVA);
        safety=lava?"Lava":collision?"Collision":fall?"No footing":"Clear";
        risk=lava||collision?RED:fall?GOLD:MINT;
        box(g,bounds,risk);
        box(g,AABB.ofSize(base.add(0,1.56,0),.46,.46,.46),risk);
    }
    // Sample the vanilla triangular launch noise with a fixed seed to avoid flicker.
    private void spread(GuiGraphics g) {
        if(sampled!=shot) {
            sampled=shot;
            samples.clear();
            var points=shot.path().points();
            Vec3 start=points.getFirst();
            Vec3 velocity=points.get(1).subtract(start).scale(1/Flight.DRAG).add(0,.03,0);
            var rng=new java.util.Random(712);
            for(int i=0;i<16;i++) {
                var noise=new Vec3(rng.nextDouble()-rng.nextDouble(),rng.nextDouble()-rng.nextDouble(),
                        rng.nextDouble()-rng.nextDouble()).scale(.0172275*Flight.SPEED);
                var sample=Flight.trace(me,start,velocity.add(noise));
                if(sample.hit()) samples.add(sample.end());
            }
        }
        for(var v:samples) {
            var pt=project(g,v);
            if(pt!=null) g.fill((int)pt.x(),(int)pt.y(),(int)pt.x()+2,(int)pt.y()+2,GOLD);
        }
    }
    private void option(GuiGraphics g,int x,int y,String label,Config c) {
        button(g,x,y,73,label,c.on(),()->c.change(1));
    }
    @Override public void render(GuiGraphics g,int x,int y,float t) {
        super.render(g,x,y,t);
        if(me==null || mc.level==null) return;
        Vec3 point=pick(x,y);
        if(point!=null && x>92 && x<width-116 && y>30 && y<height-25) marker(g,point,WHITE,1);
        preview(g);
        marker(g,me.position(),GOLD,1);
        g.nextStratum();
        panel(g,6,6,width-12,22,PANEL);
        text(g,"PEARL",14,13,MINT); text(g,"STRIKE",51,13,WHITE);
        text(g,fmt("%d m   /   %.1fx",RADIUS.value,50/distance),width/2-36,13,GREY);
        button(g,width-78,8,66,"Close",false,this::onClose);
        int top=34;
        panel(g,6,top,85,157,PANEL);
        text(g,"LAYERS",13,top+7,GREY);
        option(g,12,top+21,"Players",LIVE);
        option(g,12,top+41,"Landing",LAND);
        option(g,12,top+61,"Path",ROUTE);
        option(g,12,top+81,"Throw type",REQUIRED);
        option(g,12,top+101,"Spread",SPREAD);
        button(g,12,top+130,22,"Top",false,()->pitch=89.99f);
        button(g,37,top+130,20,"Iso",false,()->{pitch=35.264f;yaw=45;});
        button(g,60,top+130,25,"R",false,this::reset);
        int l=width-113;
        panel(g,l,top,107,176,PANEL);
        text(g,"TARGET",l+7,top+7,GREY);
        if(target!=null) {
            double[] coords={target.x,target.y,target.z};
            for(int i=0;i<3;i++) text(g,fmt("%c   %.3f","XYZ".charAt(i),coords[i]),l+7,top+22+i*12,WHITE);
            text(g,fmt("%.2f m",me.position().distanceTo(target)),l+7,top+61,WHITE);
            if(shot!=null) text(g,fmt("%.2f s",(shot.path().points().size()-1)/20d),l+63,top+61,GREY);
            if(REQUIRED.on() || shot==null) text(g,mode(shot),l+7,top+76,shot==null?RED:MINT);
            if(LAND.on()) text(g,safety,l+7,top+89,risk);
        } else text(g,"Pick a surface",l+7,top+25,WHITE);
        button(g,l+6,top+107,95,MODE.text(),false,()->MODE.change(1));
        if(target!=null) {
            button(g,l+6,top+128,46,"Focus",false,this::focus);
            button(g,l+55,top+128,46,"Clear",false,Pearl::clear);
            button(g,l+6,top+150,95,MODE.value==2?"Lock target":"Throw",shot!=null,this::confirm);
        }
        panel(g,6,height-23,width-12,18,PANEL);
        String controls="RMB  Orbit   /   MMB  Pan   /   Wheel  Zoom   /   F  Focus";
        text(g,controls,14,height-18,GREY);
        if(point!=null && width>500) text(g,fmt("%.2f   %.2f   %.2f",point.x,point.y,point.z),width-156,height-18,WHITE);
        alerts(g,false);
    }
    private void focus() { if(target!=null) { center=target; distance=Math.min(distance,9); } }
    private void confirm() {
        if(target==null) return;
        if(MODE.value!=2) {
            if(shot==null && !DELAY.on()) { note(mode(null),true); return; }
            queue();
        } else note("Target locked",false);
        onClose();
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(super.mouseClicked(e,twice)) return true;
        if(e.button()!=0 || e.y()<30 || e.y()>height-25 || e.x()<92 && e.y()<192 || e.x()>width-114 && e.y()<211) return false;
        Vec3 pick=pick(e.x(),e.y());
        if(pick==null) note("Outside map or no surface",true);
        else {
            lock(pick);
            if(MODE.value==0) confirm();
        }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if(e.button()==1) {
            yaw-=dx*.38f;
            pitch=Math.clamp(pitch+(float)dy*.38f,-89.99f,89.99f);
        } else if(e.button()==2) {
            var camera=mc.gameRenderer.getMainCamera();
            double k=distance*2*Math.tan(Math.toRadians(fov()/2))/height;
            Vec3 next=center.add(new Vec3(new Vector3f(camera.leftVector())).scale(dx*k))
                    .add(new Vec3(new Vector3f(camera.upVector())).scale(dy*k));
            if(next.distanceTo(me.position())<RADIUS.value) center=next;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        boolean fine=InputConstants.isKeyDown(mc.getWindow(),340);
        distance=Math.clamp(distance*Math.exp(-dy*(fine?.035:.18)),.18,145);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        switch(e.key()) {
            case 82 -> reset();
            case 70 -> focus();
            case 257,335 -> confirm();
            case 88 -> clear();
            default -> { return super.keyPressed(e); }
        }
        return true;
    }
}
