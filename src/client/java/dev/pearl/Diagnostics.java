package dev.pearl;

import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;

public final class Diagnostics {
    private static Vec3 expected,requested,spawnImpact,received;
    private static long fired;
    private static String last;
    static void reset() {
        expected=requested=spawnImpact=received=null;
        last=null;
    }
    static void thrown(Flight.Shot s,Vec3 point,boolean enemy) {
        reset();
        fired=now();
        requested=point;
        expected=s.path().landing();
        last=fmt("%s %s  yaw %.2f  pitch %.2f",enemy?"Intercept":"Strike",
                (enemy?INTER_ENGINE:STRIKE_ENGINE).text(),s.yaw(),s.pitch());
    }
    static void observe(Player p,Flight.Path path,boolean fresh) {
        if(p==me && fresh && expected!=null && spawnImpact==null && now()-fired<2500 && path.hit())
            spawnImpact=path.end();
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
