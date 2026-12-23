package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.*;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;

public final class Strike extends PanelScreen {
    public float yaw,pitch;
    private Vec3 center;
    private double distance;
    private final CameraFlight flight=new CameraFlight();
    private boolean flying;
    private boolean free=CAMERA.on(), captured, modeHeld;
    private double lastX=Double.NaN,lastY;
    private long switched;
    private float lens=54;
    @Override protected void init() { capture(free); }
    private void capture(boolean active) {
        captured=active;
        flight.stop();
        lastX=Double.NaN;
        var window=mc.getWindow();
        InputConstants.grabOrReleaseMouse(window,active?GLFW.GLFW_CURSOR_DISABLED:GLFW.GLFW_CURSOR_NORMAL,
                window.getScreenWidth()/2d,window.getScreenHeight()/2d);
    }
    @Override public void removed() {
        if(captured) capture(false);
        super.removed();
    }
    private void switchCamera() {
        free=!free;
        if(REMEMBER.on()) CAMERA.value=free?1:0;
        switched=now();
        capture(free);
        if(!free) { flying=true; lens=54; }
    }
    public boolean look(double x,double y) {
        if(!captured) return false;
        if(!Double.isNaN(lastX) && mc.isWindowActive()) {
            double dx=x-lastX,dy=y-lastY;
            if(Math.abs(dx)+Math.abs(dy)<1000) {
                Vec3 from=eye();
                float rate=LOOK.value*.0015f*lens/54;
                yaw+=dx*rate;
                pitch=Math.clamp(pitch+(float)dy*rate*(INVERT.on()?-1:1),-89.99f,89.99f);
                center=from.add(Vec3.directionFromRotation(pitch,yaw).scale(distance));
            }
        }
        lastX=x;lastY=y;
        return true;
    }
    private final RangeDome dome=new RangeDome();
    private String safety="";
    private int risk;
    private Flight.Shot sampled;
    private final java.util.List<Vec3> samples=new java.util.ArrayList<>();
    Strike() { super("Pearl Strike"); reset(); }
    private void reset() {
        flying=false; lens=54;
        center=me.position(); distance=50; pitch=56; yaw=me.getYRot();
        constrain(me.getEyePosition());
    }
    public Vec3 eye() { return center.subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance)); }
    public float fov() { return lens; }
    private void constrain(Vec3 from) {
        Vec3 desired=eye();
        Vec3 actual=CameraFlight.move(from,desired.subtract(from),false);
        if(actual.distanceToSqr(desired)>1e-10) {
            distance=Math.max(.12,actual.distanceTo(center));
            center=actual.add(Vec3.directionFromRotation(pitch,yaw).scale(distance));
        }
    }
    private void translate(Vec3 delta) {
        if(delta.lengthSqr()<1e-12) return;
        Vec3 start=eye();
        Vec3 next=CameraFlight.move(start,delta,true);
        Vec3 offset=next.subtract(me.position());
        double limit=Math.max(radius()+50,start.subtract(me.position()).horizontalDistance());
        if(offset.horizontalDistance()<=limit && next.y>=mc.level.getMinY()+.1 &&
                next.y<=mc.level.getMaxY()+160) center=center.add(next.subtract(start));
    }
    public void updateFlight() {
        if(me==null || mc.level==null || me!=mc.player) return;
        if(captured && !mc.isWindowActive()) capture(false);
        Vec3 movement=captured?flight.input(yaw,pitch):Vec3.ZERO;
        if(movement.lengthSqr()>1e-12) {
            translate(movement);
            flying=true;
        } else if(flying) {
            // After flying, orbit around the surface now in view, keeping the eye fixed.
            Vec3 from=eye(),forward=Vec3.directionFromRotation(pitch,yaw);
            var hit=mc.level.clip(new ClipContext(from,from.add(forward.scale(145)),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,me));
            if(hit.getType()==HitResult.Type.BLOCK) {
                distance=Math.max(.12,hit.getLocation().distanceTo(from));
                center=from.add(forward.scale(distance));
            }
            flying=false;
        }
    }
    private void angle(float nextPitch,float nextYaw) {
        Vec3 from=eye();
        pitch=nextPitch;
        yaw=nextYaw;
        constrain(from);
    }
    public boolean show(Player p) { return p==me || LIVE.on() && insideMap(p.position()); }
    private Vec3 landing() { return shot==null?target:shot.path().landing(); }
    public void addPreview(LevelRenderState state) {
        if(!LAND.on() || MODEL.on() || target==null || me==null || mc.player!=me) return;
        // A second render state only: never add a fake player to the level.
        if(mc.getEntityRenderDispatcher().extractEntity(me,1f) instanceof AvatarRenderState skin) {
            Vec3 pos=landing();
            skin.x=pos.x; skin.y=pos.y; skin.z=pos.z;
            skin.distanceToCameraSq=eye().distanceToSqr(pos);
            skin.nameTag=null; skin.scoreText=null;
            skin.isInvisible=false; skin.isInvisibleToPlayer=false; skin.isSpectator=false;
            skin.shadowPieces.clear();
            skin.lightCoords=0xf000f0;
            skin.walkAnimationSpeed=0;
            skin.xRot=0; skin.yRot=0;
            skin.outlineColor=MINT;
            state.haveGlowingEntities=true;
            state.entityRenderStates.add(skin);
        }
    }
    private Vec3 pick(double x,double y) {
        var camera=mc.gameRenderer.getMainCamera();
        double scale=Math.tan(Math.toRadians(fov()/2))*2/height;
        var dir=new Vector3f(camera.forwardVector())
                .fma((float)((width*.5-x)*scale),camera.leftVector())
                .fma((float)((height*.5-y)*scale),camera.upVector()).normalize();
        var from=camera.position();
        var hit=mc.level.clip(new ClipContext(from,from.add(new Vec3(dir).scale(650)),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,me));
        if(hit.getType()==HitResult.Type.MISS) return null;
        if(!insideMap(hit.getLocation())) return null;
        return hit.getLocation();
    }
    private int radius() { return DOME.on()?Math.max(160,RADIUS.value):RADIUS.value; }
    private boolean insideMap(Vec3 point) {
        Vec3 delta=point.subtract(me.position());
        return delta.horizontalDistance()<=radius() && point.y>=mc.level.getMinY()
                && point.y<=mc.level.getMaxY()+1;
    }
    private void preview(GuiGraphics g) {
        if(target==null) return;
        if(ROUTE.on() && shot!=null) path(g,shot.path(),MINT);
        marker(g,target,shot==null?RED:MINT,0);
        if(SPREAD.on() && shot!=null) spread(g);
        if(!LAND.on()) return;
        Vec3 base=landing();
        var bounds=me.getBoundingBox().move(base.subtract(me.position()));
        boolean collision=!mc.level.noCollision(me,bounds.deflate(.001));
        boolean fall=mc.level.noCollision(me,bounds.expandTowards(0,-3,0));
        boolean lava=mc.level.getFluidState(BlockPos.containing(base)).is(FluidTags.LAVA)
                || mc.level.getFluidState(BlockPos.containing(base.add(0,-.1,0))).is(FluidTags.LAVA);
        safety=lava?"Lava":collision?"Collision":fall?"No footing":"Clear";
        risk=lava||collision?RED:fall?GOLD:MINT;
        if(MODEL.on()) {
            box(g,bounds,risk);
            box(g,AABB.ofSize(base.add(0,1.56,0),.46,.46,.46),risk);
        } else marker(g,base,risk,1);
    }
    // Sample the vanilla triangular launch noise with a fixed seed to avoid flicker.
    private void spread(GuiGraphics g) {
        if(!shot.equals(sampled) || me.tickCount%10==0 && sampled!=shot) {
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
        if(captured) { x=width/2; y=height/2; mx=my=-1; }
        Vec3 point=pick(x,y);
        if(DOME.on()) dome.draw(g);
        if(!captured && point!=null && x>92 && x<width-116 && y>30 && y<height-25) marker(g,point,WHITE,1);
        preview(g);
        marker(g,me.position(),GOLD,1);
        g.nextStratum();
        if(captured && CROSSHAIR.on()) {
            int c=point==null?GREY:WHITE;
            g.fill(x-5,y,x+6,y+1,c); g.fill(x,y-5,x+1,y+6,c);
        }
        panel(g,6,6,width-12,22,PANEL);
        text(g,"PEARL",14,13,MINT); text(g,"STRIKE",51,13,WHITE);
        button(g,width-150,8,68,"Player  [R]",false,this::reset);
        button(g,width-78,8,66,"Close",false,this::onClose);
        int top=height<255 && HINTS.on()?29:34;
        panel(g,6,top,85,176,PANEL);
        text(g,"LAYERS",13,top+7,GREY);
        option(g,12,top+21,"Players",LIVE);
        option(g,12,top+41,"Landing",LAND);
        option(g,12,top+61,"Path",ROUTE);
        option(g,12,top+81,"Throw type",REQUIRED);
        option(g,12,top+101,"Spread",SPREAD);
        option(g,12,top+121,"Range dome",DOME);
        button(g,12,top+150,22,"Top",false,()->angle(89.99f,yaw));
        button(g,37,top+150,20,"Iso",false,()->angle(35.264f,45));
        button(g,60,top+150,25,MODEL.text(),false,()->MODEL.change(1));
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
        int extra=HINTS.on()?13:0;
        panel(g,6,height-27-extra,width-12,23+extra,PANEL);
        int mid=width/2,bar=height-24;
        String key=binds.get("camera").getTranslatedKeyMessage().getString();
        int gap=Math.clamp(font.width(key)+10,24,68);
        button(g,mid-gap/2-54,bar,54,"Orbit",!free,()->{if(free)switchCamera();});
        button(g,mid-gap/2,bar,gap,font.plainSubstrByWidth(key,gap-4),false,this::switchCamera);
        button(g,mid-gap/2+gap,bar,54,"Freecam",free,()->{if(!free)switchCamera();});
        int pos=mid+(int)((free?1:-1)*(gap/2+27)*Math.min(1,(now()-switched)/150f));
        g.fill(pos-21,bar+18,pos+21,bar+19,MINT);
        int room=mid-gap/2-70;
        if(HINTS.on()) {
            String hint=free?"WASD Fly   Space/Shift Up/Down   Ctrl Boost   RMB "+(captured?"Cursor":"Look"):
                    "RMB Orbit   MMB Pan   Scroll Zoom   F Focus   R Reset";
            if(width>480) hint+="   Enter "+(MODE.value==2?"Lock":"Throw")+"   LMB Select";
            text(g,font.plainSubstrByWidth(hint,width-24),12,bar-12,GREY);
        }
        text(g,font.plainSubstrByWidth(fmt("%dm  %.1fx",radius(),free?54/lens:50/distance),room),12,bar+5,GREY);
        if(point!=null) {
            String xyz=room>150?fmt("%.2f  %.2f  %.2f",point.x,point.y,point.z):fmt("%.0f %.0f %.0f",point.x,point.y,point.z);
            if(font.width(xyz)>room) text(g,xyz,(width-font.width(xyz))/2,height-51,WHITE);
            else text(g,xyz,width-font.width(xyz)-12,bar+5,WHITE);
        }
        Diagnostics.draw(g,true);
        alerts(g,false);
    }
    private void focus() {
        if(target==null) return;
        Vec3 from=eye();
        center=target;
        distance=Math.min(distance,9);
        constrain(from);
    }
    private void confirm() {
        if(target==null) return;
        if(MODE.value!=2) {
            if(shot==null && !DELAY.on()) { note(mode(null),true); return; }
            queue();
        } else note("Target locked",false);
        onClose();
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(binds.get("camera").matchesMouse(e) && e.button()>1) { switchCamera(); return true; }
        if(binds.get("cancel").matchesMouse(e) && e.button()>1) { clear(); return true; }
        if(free && e.button()==1) { capture(!captured); return true; }
        if(!captured && e.button()==0 && super.mouseClicked(e,twice)) return true;
        if(e.button()!=0 || !captured && (e.y()<30 || e.y()>height-(HINTS.on()?41:28) || e.x()<92 && e.y()<211 || e.x()>width-114 && e.y()<211)) return false;
        Vec3 pick=captured?pick(width*.5,height*.5):pick(e.x(),e.y());
        if(pick==null) note("Outside map or no surface",true);
        else {
            lock(pick);
            if(MODE.value==0) confirm();
        }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if(free) return true;
        if(e.button()==1) {
            float speed=SENS.value*.0065f;
            angle(Math.clamp(pitch+(float)dy*speed,-89.99f,89.99f),yaw-(float)dx*speed);
        } else if(e.button()==2) {
            var camera=mc.gameRenderer.getMainCamera();
            double k=distance*2*Math.tan(Math.toRadians(fov()/2))/height;
            Vec3 next=center.add(new Vec3(new Vector3f(camera.leftVector())).scale(dx*k))
                    .add(new Vec3(new Vector3f(camera.upVector())).scale(dy*k));
            translate(next.subtract(center));
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        boolean fine=InputConstants.isKeyDown(mc.getWindow(),340);
        double factor=Math.exp(-dy*(fine?.035:.26));
        if(free) { lens=Math.clamp((float)(lens*factor),6,90); return true; }
        Vec3 from=eye();
        if(ZOOM.on()) {
            Vec3 anchor=pick(x,y);
            if(anchor!=null) {
                Vec3 forward=Vec3.directionFromRotation(pitch,yaw);
                double depth=anchor.subtract(from).dot(forward);
                if(depth>.05) {
                    // Scale the camera-to-surface vector so the point stays under the cursor.
                    distance=Math.clamp(depth*factor,.12,145);
                    center=anchor.add(from.subtract(anchor).scale(distance/depth)).add(forward.scale(distance));
                    constrain(from);
                    return true;
                }
            }
        }
        distance=Math.clamp(distance*factor,.18,145);
        constrain(from);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if(binds.get("camera").matches(e)) {
            if(!modeHeld) switchCamera();
            modeHeld=true;
            return true;
        }
        if(binds.get("cancel").matches(e)) { clear(); return true; }
        switch(e.key()) {
            case 82 -> reset();
            case 70 -> focus();
            case 257,335 -> confirm();
            default -> { return super.keyPressed(e); }
        }
        return true;
    }
    @Override public boolean keyReleased(KeyEvent e) {
        if(binds.get("camera").matches(e)) modeHeld=false;
        return super.keyReleased(e);
    }
}
