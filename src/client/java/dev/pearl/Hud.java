package dev.pearl;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.*;
import static dev.pearl.Pearl.*;
import static dev.pearl.Config.*;

public final class Hud {
    static final int MINT=0xff52e0b8, WHITE=0xffeef6fa, GREY=0xffa0b0bf, RED=0xffff737c,
            PANEL=0xf0131922, TILE=0xff23303c, GOLD=0xffffc260;
    static final int[] colors={MINT,0xff69bfff,GOLD,0xffff88ce,WHITE};
    record Notice(String text,boolean error,long time) {}
    static final Deque<Notice> notices=new ArrayDeque<>();
    static void note(String text,boolean error) {
        if(!ALERTS.on()) return;
        if(notices.size()>=3) notices.removeLast();
        notices.addFirst(new Notice(text,error,now()));
    }
    static String fmt(String s,Object... args) { return String.format(Locale.ROOT,s,args); }
    static void text(GuiGraphics g,String str,int x,int y,int c) { g.drawString(mc.font,str,x,y,c,false); }
    static void panel(GuiGraphics g,int x,int y,int w,int h,int color) {
        g.fill(x+2,y,x+w-2,y+h,color);
        g.fill(x,y+2,x+2,y+h-2,color);
        g.fill(x+w-2,y+2,x+w,y+h-2,color);
    }
    record Pt(float x,float y) {}
    static Pt project(GuiGraphics g,Vec3 v) {
        var q=mc.gameRenderer.projectPointToScreen(v);
        if(!(q.z>=-1 && q.z<=1 && Math.abs(q.x)<20 && Math.abs(q.y)<20)) return null;
        return new Pt((float)((1+q.x)*g.guiWidth()/2),(float)((1-q.y)*g.guiHeight()/2));
    }
    static void line(GuiGraphics g,Pt a,Pt b,int c,int size) {
        if(a==null || b==null || Math.max(a.x,b.x)<0 || Math.min(a.x,b.x)>g.guiWidth()
                || Math.max(a.y,b.y)<0 || Math.min(a.y,b.y)>g.guiHeight()) return;
        float dx=b.x-a.x,dy=b.y-a.y;
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(a.x,a.y).rotate((float)Math.atan2(dy,dx));
        g.fill(0,-size/2,Math.max(1,(int)Math.ceil(Math.hypot(dx,dy))),size-size/2,c);
        pose.popMatrix();
    }
    static void box(GuiGraphics g,AABB bounds,int c) {
        Pt[] pts=new Pt[8];
        for(int i=0;i<8;i++) {
            pts[i]=project(g,new Vec3((i&1)==0?bounds.minX:bounds.maxX,(i&2)==0?bounds.minY:bounds.maxY,
                    (i&4)==0?bounds.minZ:bounds.maxZ));
            for(int j=1;j<=4;j*=2) if((i&j)!=0) line(g,pts[i],pts[i-j],c,1);
        }
    }
    static void marker(GuiGraphics g,Vec3 pos,int c,int style) {
        Pt center=project(g,pos);
        if(center==null || style==4) return;
        int x=Math.round(center.x), y=Math.round(center.y);
        if(style==2) { box(g,AABB.ofSize(pos,.32,.32,.32),c); return; }
        if(style==1) {
            g.fill(x-5,y,x+6,y+1,c); g.fill(x,y-5,x+1,y+6,c); return;
        }
        float r=style==3?4+now()%1000/170f:5;
        Pt last=new Pt(x+r,y);
        for(int i=1;i<=20;i++) {
            double a=i*Math.PI/10;
            Pt next=new Pt(x+r*(float)Math.cos(a),y+r*(float)Math.sin(a));
            line(g,last,next,c,1); last=next;
        }
        g.fill(x,y,x+1,y+1,c);
    }
    static void path(GuiGraphics g,Flight.Path path,int c) {
        path(g,path,c,null,false);
    }
    static void held(GuiGraphics g,Flight.Path path,int c,boolean off) {
        Vec3 shift=null;
        if(OFFSET.on() && mc.options.getCameraType().isFirstPerson()) {
            var cam=mc.gameRenderer.getMainCamera();
            int sign=(off && MIRROR.on()?-1:1)*(me.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-1:1);
            shift=new Vec3(cam.leftVector()).scale(-sign*OX.value*.01)
                    .add(new Vec3(cam.upVector()).scale(OY.value*.01))
                    .add(new Vec3(cam.forwardVector()).scale(OZ.value*.01));
        }
        path(g,path,c,shift,true);
    }
    static void path(GuiGraphics g,Flight.Path path,int c,Vec3 from,boolean held) {
        if(path==null) return;
        Pt prev=held || from==null?null:project(g,from);
        Vec3 origin=path.points().getFirst(),last=origin;
        double travel=0;
        c=c&0xffffff | (OPACITY.value*255/100)<<24;
        int i=0;
        for(Vec3 v:path.points()) {
            travel+=v.distanceTo(last); last=v;
            Vec3 visual=v;
            if(held && from!=null && v!=path.end()) {
                double f=Math.max(0,1-travel/FADE.value);
                visual=v.add(from.scale(PERSPECTIVE.on()?f*f:f));
            }
            Pt pt=project(g,visual);
            if(STYLE.value==0 && pt!=null && prev!=null && Math.abs(pt.x-prev.x)+Math.abs(pt.y-prev.y)<.65) continue;
            int tone=switch(STYLE.value) {
                case 3 -> (i+12-now()/70%12)%12<3?WHITE:c;
                case 4 -> net.minecraft.util.ARGB.srgbLerp((float)i/path.points().size(),WHITE,c);
                default -> c;
            };
            if(pt!=null && STYLE.value==2) g.fill((int)pt.x,(int)pt.y,(int)pt.x+SIZE.value+1,(int)pt.y+SIZE.value+1,c);
            else if(STYLE.value!=1 || i%2==0) line(g,prev,pt,tone,SIZE.value);
            prev=pt; i++;
        }
        if(!path.hit()) return;
        if(MARK.value!=5) marker(g,path.end(),c,MARK.value);
        else {
            Pt pt=project(g,path.end());
            if(pt==null) return;
            int x=Math.round(pt.x),y=Math.round(pt.y);
            g.fill(x-3,y-3,x+3,y+3,0x9909121c);
            g.fill(x-2,y-2,x+2,y+2,c);
        }
    }
    private static void live(GuiGraphics g) {
        float partial=mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean comparing=Diagnostics.comparing();
        if(comparing) Diagnostics.reference(g);
        if(TRAJECTORY.on() && PEARLS.on() && me.isHolding(net.minecraft.world.item.Items.ENDER_PEARL)
                && !comparing && !(target!=null && ROUTE.on())) {
            // Mouse look updates between game ticks. Trace from the interpolated eye each frame.
            Vec3 start=me.getEyePosition(partial).add(0,-.1,0);
            Vec3 velocity=Launch.direction(me.getYRot(),me.getXRot()).add(Launch.carry(me));
            var raw=Flight.trace(me,start,velocity);
            var fix=Assist.preview(raw);
            boolean off=!me.getMainHandItem().is(net.minecraft.world.item.Items.ENDER_PEARL);
            if(fix==null || ORIGINAL.on() || !CORRECTED.on()) held(g,raw,fix==null?colors[COLOR.value]:GREY,off);
            if(fix!=null && CORRECTED.on()) held(g,fix.path(),colors[COLOR.value],off);
            if(fix!=null && CORRECTION.on()) marker(g,fix.path().end(),GOLD,1);
            LandingEsp.draw(g,fix==null?raw:fix.path());
        }
        paths.forEach((id,p)->{
            if(mc.level.getEntity(id) instanceof net.minecraft.world.entity.projectile.Projectile e)
                path(g,p,e.getOwner()==me?(comparing?GOLD:colors[COLOR.value]):RED,e.getPosition(partial),false);
        });
        Projectiles.draw(g,partial);
    }
    private static String logo() { return "PearlHelper"+(VERSION.on()?" "+RELEASE:""); }
    private static int logoBase() { return mc.font.width(logo())+(ICON.on()?27:14); }
    static int logoWidth() { return logoBase()*SCALE.value/100; }
    static int logoHeight() { return 20*SCALE.value/100; }
    private static void watermark(GuiGraphics g) {
        var m=g.pose();
        m.pushMatrix();
        m.translate((float)x(g,WX,logoWidth()),(float)y(g,WY,logoHeight())).scale(SCALE.value/100f);
        int c=colors[ACCENT.value];
        if(BACK.on()) panel(g,0,0,logoBase(),20,0x131922 | ALPHA.value*255/100<<24);
        if(ICON.on()) {
            panel(g,6,6,8,8,c);
            g.fill(8,7,10,9,WHITE);
        }
        text(g,logo(),ICON.on()?20:7,6,c);
        m.popMatrix();
    }
    static int x(GuiGraphics g,Config c,int w) { return (g.guiWidth()-w)*c.value/100; }
    static int y(GuiGraphics g,Config c,int h) { return (g.guiHeight()-h)*c.value/100; }
    static void alerts(GuiGraphics g,boolean editor) {
        notices.removeIf(n->now()-n.time>3000);
        int x=x(g,NX,196), y=y(g,NY,22), offset=0;
        for(Notice n:editor?List.of(new Notice("Notifications",false,now())):notices) {
            long age=now()-n.time;
            int dx=x+(int)(Math.max(0,age-2800)*.15+Math.max(0,150-age)*.15);
            int row=y+offset;
            int c=n.error?RED:MINT;
            panel(g,dx,row,196,22,PANEL);
            text(g,mc.font.plainSubstrByWidth(n.text,184),dx+6,row+7,c);
            g.fill(dx+2,row+20,dx+2+(int)(192*(3000-age)/3000),row+21,c);
            offset+=NY.value>70?-25:25;
        }
    }
    public static void draw(GuiGraphics g,boolean editor) {
        if(me==null || mc.level==null) return;
        if(!editor) {
            live(g);
            IronDome.draw(g);
            Stasis.render(g);
            if(target!=null) {
                if(ROUTE.on() && shot!=null && !Diagnostics.comparing()) {
                    held(g,shot.path(),MINT,false);
                    LandingEsp.draw(g,shot.path());
                }
                marker(g,target,shot==null?RED:MINT,1);
            }
            Diagnostics.draw(g,false);
        }
        if(editor || HUD.on() && target!=null) {
            int x=x(g,HX,135),y=y(g,HY,38);
            panel(g,x,y,135,38,PANEL);
            text(g,editor?"TARGET HUD":fmt("LOCKED   %.1f m",me.position().distanceTo(target)),x+7,y+7,MINT);
            String s=editor?"Drag to move":lost>=0?fmt("Reset in %.1f s",GRACE.value-(now()-lost)/1000d)
                    :job!=null?fmt("Throw in %.1f s",Math.max(0,job.time()-now())/1000d):mode(shot);
            text(g,s,x+7,y+22,shot==null&&!editor?RED:WHITE);
        }
        if(editor || WATERMARK.on()) watermark(g);
        IronDome.panelHud(g,editor);
        alerts(g,editor);
        OverlayPanel.draw(g,editor);
    }
}
