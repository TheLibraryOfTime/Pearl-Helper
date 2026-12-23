package dev.pearl;

import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;

public final class Diagnostics {
    private static Vec3 expected,requested,spawnImpact,received;
    private static long fired;
    private static String last;
    private static Flight.Shot plan;
    private static Vec3 carry,packetVelocity;
    private static String rotation,launch;
    private static boolean sending;
    private static int pearlId;
    static void reset() {
        expected=requested=spawnImpact=received=null;
        last=rotation=launch=null;
        plan=null; packetVelocity=null; sending=false; pearlId=-1;
    }
    static void begin(Flight.Shot s,Vec3 point,boolean enemy) {
        reset();
        if(!DEBUG.on() && !LINE_ENGINE.v3()) return;
        fired=now();
        plan=s;
        carry=(enemy?INTER_ENGINE:STRIKE_ENGINE).on()?Launch.carry(me):Flight.inertia(me);
        sending=true;
        requested=point;
        expected=s.path().landing();
        last=fmt("%s %s  yaw %.2f  pitch %.2f",enemy?"Intercept":"Strike",
                (enemy?INTER_ENGINE:STRIKE_ENGINE).text(),s.yaw(),s.pitch());
    }
    public static void sent(ServerboundUseItemPacket packet) {
        if(!sending || plan==null) return;
        float yaw=packet.getYRot(),pitch=packet.getXRot();
        rotation=fmt("Packet delta   yaw %+.4f  pitch %+.4f",Mth.wrapDegrees(yaw-plan.yaw()),pitch-plan.pitch());
        packetVelocity=Launch.direction(yaw,pitch).add(carry);
    }
    static void end() { sending=false; }
    public static void spawn(ClientboundAddEntityPacket packet) {
        if(packet.getType()!=EntityType.ENDER_PEARL || me==null || packet.getData()!=me.getId()
                || plan==null || pearlId!=-1 || now()-fired>2500) return;
        Vec3 pos=new Vec3(packet.getX(),packet.getY(),packet.getZ());
        double originError=pos.distanceTo(plan.path().points().getFirst());
        if(originError>2) return;
        pearlId=packet.getId();
        if(packetVelocity!=null) {
            Vec3 diff=packet.getMovement().subtract(packetVelocity);
            Vec3 forward=Launch.direction(plan.yaw(),0).normalize();
            double right=diff.dot(new Vec3(-forward.z,0,forward.x));
            launch=fmt("Spawn  dPos %.3f  side %+.4f  dV %.4f",originError,right,diff.length());
        }
        var path=Flight.trace(me,pos,packet.getMovement());
        if(path.hit()) spawnImpact=path.end();
    }
    static boolean comparing() {
        return LINE_ENGINE.v3() && plan!=null && received==null && now()-fired<10000 &&
                (pearlId==-1?now()-fired<1500:mc.level.getEntity(pearlId)!=null);
    }
    static void reference(GuiGraphics g) {
        if(!ROUTE.on()) return;
        var pts=plan.path().points();
        for(int i=1;i<pts.size();i+=2)
            line(g,project(g,pts.get(i-1)),project(g,pts.get(i)),0xad52e0b8,1);
        marker(g,requested,MINT,1);
    }
    public static void positionUpdate() {
        if(DEBUG.on() && me!=null && expected!=null && received==null && now()-fired<10000 &&
                me.position().distanceTo(expected)<12) received=me.position();
    }
    static String xyz(Vec3 v) { return fmt("%.2f  %.2f  %.2f",v.x,v.y,v.z); }
    static void draw(GuiGraphics g,boolean map) {
        if(!DEBUG.on()) return;
        var rows=new ArrayList<String>();
        rows.add("DEBUG   Strike "+STRIKE_ENGINE.text()+"   Intercept "+INTER_ENGINE.text());
        rows.add("Motion   "+xyz(Launch.carry(me)));
        if(target!=null) rows.add("Target    "+xyz(target));
        if(shot!=null) rows.add("Landing  "+xyz(shot.path().landing())+"   "+(shot.path().points().size()-1)+"t");
        for(var entry:paths.entrySet()) {
            if(!(mc.level.getEntity(entry.getKey()) instanceof ThrownEnderpearl e) || !(e.getOwner() instanceof Player p)) continue;
            var path=entry.getValue();
            if(map) Hud.path(g,path,p==me?MINT:RED);
            if(rows.size()>9) continue;
            rows.add(name(p)+"  #"+e.getId()+"   "+(path.points().size()-1)+"t");
            rows.add("  Impact   "+(path.hit()?xyz(path.end()):"unknown"));
            if(path.hit()) rows.add("  Landing "+xyz(path.landing()));
        }
        if(last!=null && now()-fired<16000) {
            rows.add(last);
            if(rotation!=null) rows.add(rotation);
            if(launch!=null) rows.add(launch);
            rows.add("Planned TP  "+xyz(expected));
            if(spawnImpact!=null) rows.add(fmt("Spawn forecast  dImpact %.3f m",spawnImpact.distanceTo(requested)));
            if(received!=null) rows.add(fmt("Server pos  dTP %.3f m",received.distanceTo(expected)));
        }
        int w=Math.min(g.guiWidth()-10,rows.stream().mapToInt(mc.font::width).max().orElse(0)+14);
        int x=map?(g.guiWidth()-w)/2:5,y=map?32:6;
        panel(g,x,y,w,rows.size()*11+10,PANEL);
        for(int i=0;i<rows.size();i++) text(g,rows.get(i),x+7,y+6+i*11,i==0?GOLD:WHITE);
    }
}
