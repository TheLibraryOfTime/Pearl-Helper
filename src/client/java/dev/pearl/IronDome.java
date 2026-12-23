package dev.pearl;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Config.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Pearl.*;
import static dev.pearl.InterceptMath.*;

final class IronDome {
    static final class Track {
        final ThrownEnderpearl pearl;
        final long first=now();
        final boolean inside;
        boolean eligible,solved,fallback,pearlFirst;
        int attempts,cooldownTick;
        Flight.Path path;
        Track(ThrownEnderpearl p) {
            pearl=p; inside=p.distanceTo(me)<=PROTECT.value;
        }
    }
    record Solution(Track track,Result math,Vec3 start,Vec3 velocity,float yaw,float pitch,int delay) {}
    static final Map<UUID,Track> tracks=new HashMap<>();
    private static Solution chosen;
    private static final List<Attempt> attempts=new ArrayList<>();
    static int detected,solutions,fired,likely,missed,unknown,blocked,cooldowns;
    static int charges,slot;
    static boolean off,cooling;
    static String status="Ready",lastNotice="";
    static long noticeAt;
    private static final Flight.Physics STRAIGHT=new Flight.Physics(0,1,1,false);
    static V v(Vec3 p) { return new V(p.x,p.y,p.z); }
    static Vec3 vec(V p) { return new Vec3(p.x(),p.y(),p.z()); }
    static void reset() { tracks.clear(); attempts.clear(); chosen=null; status="Ready"; }
    static void resetStats() { detected=solutions=fired=likely=missed=unknown=blocked=cooldowns=0; }
    static String stats() {
        return fmt("Tracked %d / Solved %d / Fired %d / Likely %d / Miss %d / Unknown %d / Blocked %d / Cooldown %d",
                detected,solutions,fired,likely,missed,unknown,blocked,cooldowns);
    }
    static void notify(String text,boolean error) {
        if(INOTIFY.on() && (!lastNotice.equals(text) || now()-noticeAt>2500)) {
            note("Iron Dome: "+text,error); lastNotice=text; noticeAt=now();
        }
    }
    static boolean reserved(ThrownEnderpearl p) {
        if(!IRON.on()) return false;
        if(PRIORITY.value==2) return true;
        var t=tracks.get(p.getUUID());
        return t!=null && t.eligible && !t.pearlFirst && !t.fallback;
    }
    static boolean fallback(ThrownEnderpearl p) {
        var t=tracks.get(p.getUUID());
        return t!=null && t.fallback && p.tickCount==t.cooldownTick;
    }
    static boolean filter(ThrownEnderpearl p) {
        if(p.getOwner() instanceof Player owner)
            return !(IOWN.on() && owner==me) && !(ITEAM.on() && friends.contains(name(owner)))
                    && (!ITARGET.on() || targets.contains(name(owner))) && (!ICOMBAT.on() || fighting(owner));
        return UNKNOWN.on() && !ITARGET.on() && !ICOMBAT.on();
    }
    private static int delay() {
        var info=me.connection.getPlayerInfo(me.getUUID());
        int ping=AUTOPING.on()?(info==null?0:info.getLatency()):MANUALPING.value;
        return Math.clamp((LATENCY.on()?Math.round(ping/50f):0)+EXTRA.value,0,40);
    }
    static void inventory() {
        var inv=me.getInventory();
        slot=-1; charges=0;
        for(int i=0;i<9;i++) if(inv.getItem(i).is(Items.WIND_CHARGE)) {
            charges+=inv.getItem(i).getCount();
            if(slot<0 || inv.getSelectedSlot()==i) slot=i;
        }
        boolean available=IOFF.on() && me.getOffhandItem().is(Items.WIND_CHARGE);
        if(available) charges+=me.getOffhandItem().getCount();
        off=available && slot!=inv.getSelectedSlot();
        if(off) slot=inv.getSelectedSlot();
        cooling=slot>=0 && me.getCooldowns().isOnCooldown(off?me.getOffhandItem():inv.getItem(slot));
    }
    static void tick() {
        if(!IRON.on()) { if(!tracks.isEmpty() || chosen!=null || !attempts.isEmpty()) reset(); return; }
        chosen=null;
        for(var it=attempts.iterator();it.hasNext();) if(it.next().finished()) it.remove();
        inventory();
        status=charges<=RESERVE.value?"No charges":cooling?"Cooldown":"Ready";
        tracks.values().removeIf(t->t.pearl.isRemoved() || t.pearl.level()!=mc.level || t.pearl.distanceTo(me)>Math.max(DETECT.value,PROTECT.value));
        for(Entity e:mc.level.entitiesForRendering()) {
            if(!(e instanceof ThrownEnderpearl p) || p.isRemoved() || p.distanceTo(me)>Math.max(DETECT.value,PROTECT.value)) continue;
            if(!filter(p) || p.getDeltaMovement().lengthSqr()<.0001 || Stasis.bubble(p.blockPosition())
                    || Stasis.bubble(p.blockPosition().below()) && p.getDeltaMovement().horizontalDistance()<.13) {
                tracks.remove(p.getUUID()); continue;
            }
            Track t=tracks.computeIfAbsent(p.getUUID(),id->{detected++;return new Track(p);});
            if(t.fallback || t.pearlFirst || t.attempts>=(RETRY.on()?ATTEMPTS.value:1)
                    || t.attempts>0 && me.tickCount<t.cooldownTick) continue;
            Entity owner=p.getOwner();
            t.path=Flight.trace(owner==null?p:owner,p.position(),p.getDeltaMovement(),Flight.PEARL,HORIZON.value,p);
            double r2=PROTECT.value*PROTECT.value;
            boolean enters=t.path.points().stream().anyMatch(q->q.distanceToSqr(me.position())<=r2);
            t.eligible=enters && (t.inside?INEW.on():t.path.end().distanceToSqr(me.position())<=r2?INCOMING.on():TRANSIT.on());
            if(!t.eligible) continue;
            if(PRIORITY.value==1 && pearlReady() && owner instanceof Player player && allowed(player) && !seen.contains(p.getUUID()) &&
                    job==null && t.path.hit() && me.position().distanceTo(t.path.end())>=MIN.value &&
                    plan(t.path.end(),true,t.path.landing(),false)!=null) { t.pearlFirst=true; continue; }
            if(now()-t.first<WAIT.value) continue;
            Solution s=solve(t);
            if(s!=null && !t.solved) { t.solved=true; solutions++; }
            if(s==null || cooling || charges<=RESERVE.value) {
                if(cooling && t.cooldownTick==0) { cooldowns++; t.cooldownTick=me.tickCount; }
                if(s!=null) notify(status,true);
                if(PRIORITY.value==3 && t.attempts==0 && t.path.hit() && job==null && pearlReady()
                        && owner instanceof Player player && allowed(player) && me.position().distanceTo(t.path.end())>=MIN.value
                        && plan(t.path.end(),true,t.path.landing(),false)!=null) {
                    t.fallback=true; t.cooldownTick=me.tickCount;
                }
                continue;
            }
            if(chosen==null || s.math.score()<chosen.math.score()) chosen=s;
        }
        if(chosen!=null) status="Tracking";
    }
    private static boolean pearlReady() {
        for(int i=-1;i<9;i++) {
            var stack=i<0?me.getOffhandItem():me.getInventory().getItem(i);
            if(stack.is(Items.ENDER_PEARL) && !me.getCooldowns().isOnCooldown(stack)) return true;
        }
        return false;
    }
    private static Solution solve(Track t) {
        Vec3 start=Launch.start(me).add(0,.1,0),carry=COMPENSATE.on()?Launch.carry(me):Vec3.ZERO;
        var type=EntityType.WIND_CHARGE;
        var input=new Input(v(start),v(carry),v(me.position()),t.pearl.tickCount,delay(),PROTECT.value,
                Math.max(MINIMUM.value,SAFE.on()?3:0),type.getWidth(),type.getHeight(),
                STRATEGY.value,CONFIDENCE.value,ANALYSE.on());
        var options=InterceptMath.solve(t.path.points().stream().map(IronDome::v).toList(),input);
        for(Result r:options) {
            if(SAFE.on() && vec(r.point()).distanceTo(me.position().add(Launch.carry(me).scale(Math.min(8,r.ticks()))))<3) continue;
            Vec3 aim=vec(r.aim());
            float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
            float pitch=(float)Math.toDegrees(Math.atan2(-aim.y,aim.horizontalDistance()));
            Vec3 velocity=Launch.direction(yaw,pitch).add(carry);
            var clear=Flight.trace(me,start,velocity,STRAIGHT,r.ticks(),t.pearl);
            if(clear.hit() || clear.points().size()!=r.ticks()+1) continue;
            return new Solution(t,r,start,velocity,yaw,pitch,input.delay());
        }
        if(!options.isEmpty() && t.cooldownTick==0) { blocked++;t.cooldownTick=me.tickCount; }
        return null;
    }
    static void release() {
        if(chosen==null || mc.gameMode==null || me.isUsingItem() || me.isSpectator() || !mc.isWindowActive() || mc.screen instanceof Settings
                || mc.screen instanceof DomePreview || mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) return;
        Solution s=chosen;
        Track t=s.track;
        if(t.pearl.isRemoved() || !filter(t.pearl)) return;
        inventory();
        if(slot<0 || cooling || charges<=RESERVE.value) return;
        if(useSlot(slot,off,s.yaw,s.pitch,IROT.on(),ISWAP.on(),null,null,false)) {
            fired++;t.attempts++;t.cooldownTick=me.tickCount+s.math.ticks()+s.delay+4;
            attempts.add(new Attempt(s));
            status="Fired";notify("Charge fired",false);
        }
    }
    static class Attempt {
        final Solution s;
        final int start=me.tickCount;
        WindCharge wind;
        double closest=Double.POSITIVE_INFINITY;
        int nearTick=-1;
        Attempt(Solution s) { this.s=s; }
        boolean finished() {
            int elapsed=me.tickCount-start;
            var p=s.track.pearl;
            if(wind==null && elapsed<=s.delay+10) for(Entity e:mc.level.entitiesForRendering()) {
                if(e instanceof WindCharge w && w.getOwner()==me && w.tickCount<=elapsed+1 &&
                        w.getDeltaMovement().normalize().dot(s.velocity.normalize())>.98) { wind=w; break; }
            }
            if(wind!=null) {
                double gap=wind.distanceTo(p);
                if(gap<closest) { closest=gap;nearTick=me.tickCount; }
                if(p.isRemoved() && closest<1.6 && me.tickCount-nearTick<=2 &&
                        p.position().distanceTo(vec(s.math.point()))<3 && (!s.track.path.hit() || p.position().distanceTo(s.track.path.end())>1)) {
                    likely++; IronDome.notify("Likely interception",false);return true;
                }
            }
            if(elapsed>s.math.ticks()+s.delay+4 || p.isRemoved()) {
                if(!p.isRemoved() && wind!=null) { missed++;IronDome.notify("Missed",true); }
                else unknown++;
                return true;
            }
            return false;
        }
    }
    static int count() { return (int)tracks.values().stream().filter(t->t.eligible).count(); }
    static void draw(GuiGraphics g) {
        if(!IRON.on()) return;
        if(IRING.on()) {
            Pt[] prev=new Pt[32];
            int c=colors[ICOLOR.value]&0xffffff | IALPHA.value*255/100<<24;
            for(int i=0;i<=6;i++) {
                Pt first=null,last=null;
                for(int j=0;j<32;j++) {
                    double a=j*Math.PI/16,b=i*Math.PI/12,r=PROTECT.value*Math.cos(b);
                    Pt pt=project(g,me.position().add(r*Math.cos(a),PROTECT.value*Math.sin(b),r*Math.sin(a)));
                    if(j==0) first=pt;
                    line(g,last,pt,c,1);
                    if(j%4==0) line(g,prev[j],pt,c,1);
                    last=prev[j]=pt;
                }
                line(g,last,first,c,1);
            }
        }
        for(Track t:tracks.values()) if(t.eligible) {
            if(TRACKED.on()) marker(g,t.pearl.position(),RED,0);
            if(IPATH.on()) path(g,t.path,RED);
        }
        Solution s=chosen!=null?chosen:attempts.isEmpty()?null:attempts.getLast().s;
        if(s==null) return;
        Vec3 point=vec(s.math.point());
        if(IPOINT.on()) marker(g,point,GOLD,1);
        if(WPATH.on()) line(g,project(g,s.start),project(g,point),MINT,2);
        if(DEBUG.on()) {
            String str=fmt("Iron  #%d   %dt +%dt   miss %.3f   %s",s.track.pearl.getId(),s.math.ticks(),s.delay,s.math.miss(),status);
            g.drawString(mc.font,str,6,g.guiHeight()-50,GOLD);
            g.drawString(mc.font,fmt("Pearl %.3f   Wind %.3f   %.1fm   %d%%",s.track.pearl.getDeltaMovement().length(),
                    s.velocity.length(),s.start.distanceTo(point),s.math.confidence()),6,g.guiHeight()-39,WHITE);
        }
    }
    static void panelHud(GuiGraphics g,boolean editor) {
        if(!editor && !(IRON.on() && IHUD.on())) return;
        int x=x(g,IX,152),y=y(g,IY,56);
        panel(g,x,y,152,56,PANEL);
        text(g,"IRON DOME",x+6,y+6,MINT);text(g,status,x+81,y+6,cooling?GOLD:WHITE);
        text(g,fmt("%dm   Charges %d   /   %d",PROTECT.value,charges,count()),x+6,y+21,WHITE);
        Solution s=chosen!=null?chosen:attempts.isEmpty()?null:attempts.getLast().s;
        String label=s==null?"Tracking: "+count():s.track.pearl.getOwner() instanceof Player p?name(p):"Unknown";
        if(s!=null && SHOWTIME.on()) label+=fmt("  %.2fs",s.math.ticks()/20d);
        if(s!=null && SHOWCONF.on() && ANALYSE.on()) label+="  "+s.math.confidence()+"%";
        text(g,mc.font.plainSubstrByWidth(label,140),x+6,y+38,GREY);
    }
}
