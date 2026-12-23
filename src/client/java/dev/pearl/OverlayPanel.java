package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static dev.pearl.Config.*;
import static dev.pearl.Pearl.*;
import static dev.pearl.Hud.*;

public final class OverlayPanel extends PanelScreen {
    private static long next,until,combatUntil;
    private static int tip=-1;
    private static boolean visible,forced;
    private static final Deque<Integer> bag=new ArrayDeque<>();
    private record Action(int x,int y,int w,int h,Runnable fn) {}
    private static final List<Action> actions=new ArrayList<>();
    OverlayPanel() { super("HUD interaction"); }
    static void reset() {
        next=now()+FIRST.value*60000L;visible=forced=false;combatUntil=0;bag.clear();tip=-1;
    }
    static String key(String id) { return binds.get(id).getTranslatedKeyMessage().getString(); }
    static String tipText() {
        return switch(tip) {
            case 0 -> "Press "+key("camera")+" in Strike to switch between Orbit and Freecam.";
            case 1 -> "Iron Dome uses Wind Charges from your hotbar to intercept pearls.";
            case 2 -> "Throw Assist can centre your throw on the top face of a block.";
            case 3 -> "Press F in Pearl Strike to focus the selected target.";
            case 4 -> "Stasis Finder can mark active pearl chambers automatically.";
            case 5 -> "Type "+prefix+"help to see commands. "+prefix+"bind list shows your keys.";
            case 6 -> "Adjust X, Y and Z in Trajectory to move the line away from your crosshair.";
            default -> "Hold "+key("interact")+" to interact with notifications and nearby pulls.";
        };
    }
    static void nextTip() {
        if(bag.isEmpty()) {
            var order=new ArrayList<>(List.of(0,1,2,3,4,5,6,7)); Collections.shuffle(order);
            if(order.getFirst()==tip) Collections.swap(order,0,1);
            bag.addAll(order);
        }
        tip=UNIQUE.on()?bag.removeFirst():new Random().nextInt(8);
        visible=true; until=now()+DURATION.value*1000L;next=until+EVERY.value*60000L;
        if(BELL.on()) me.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.4f,1);
    }
    static void updateTips() {
        if(me.hurtTime>0) combatUntil=now()+10000;
        if(!TIPS.on() || !ALERTS.on()) { visible=false;next=now()+FIRST.value*60000L;return; }
        if(visible && now()>=until) visible=false;
        if(now()>=next && !hidden() && (Stasis.recent==null || now()>Stasis.until)) nextTip();
    }
    private static boolean hidden() {
        return QUIET.on() && (now()<combatUntil || combat.values().stream().anyMatch(a->Math.max(a[0],a[1])>now()-10000))
                || MENUS.on() && mc.screen!=null && !(mc.screen instanceof OverlayPanel);
    }
    static void nearest() {
        var p=Stasis.nearest();
        if(p==null) {note("No active pull nearby",true);return;}
        Stasis.selected=p; forced=true;open="interact";
    }
    @Override public void tick() {
        if(forced) return;
        var k=KeyBindingHelper.getBoundKeyOf(binds.get("interact"));
        boolean held=k.getType()==InputConstants.Type.MOUSE?
                GLFW.glfwGetMouseButton(mc.getWindow().handle(),k.getValue())==GLFW.GLFW_PRESS:
                k.getValue()>=0 && InputConstants.isKeyDown(mc.getWindow(),k.getValue());
        if(!held || !mc.isWindowActive()) onClose();
    }
    @Override public void removed() { forced=false; Stasis.selected=null;actions.clear(); }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        super.render(g,x,y,partial);
        g.fill(0,0,width,height,0x40040910);
        Hud.draw(g,false);
        text(g,forced?"Esc   Close":"Release "+key("interact")+" to return",8,height-15,WHITE);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        for(Action a:actions.reversed()) if(e.x()>=a.x && e.x()<a.x+a.w && e.y()>=a.y && e.y()<a.y+a.h) {
            a.fn.run();return true;
        }
        Stasis.selected=null;return true;
    }
    static int listWidth() { return 158*SSCALE.value/100; }
    static int listHeight() { return (23+ENTRIES.value*15)*SSCALE.value/100; }
    private static void btn(GuiGraphics g,int x,int y,int w,String label,Runnable fn) {
        boolean over=mc.screen instanceof OverlayPanel s && s.mx>=x && s.mx<x+w && s.my>=y && s.my<y+17;
        panel(g,x,y,w,17,over?MINT:TILE);
        text(g,label,x+(w-mc.font.width(label))/2,y+5,over?PANEL:WHITE);
        actions.add(new Action(x,y,w,17,fn));
    }
    static void draw(GuiGraphics g,boolean editor) {
        actions.clear();
        if(editor || STASIS.on() && SHUD.on()) {
            var list=Stasis.nearby();
            if(editor || !list.isEmpty() || !HIDEEMPTY.on()) {
                int x=x(g,SX,listWidth()),y=y(g,SY,listHeight());
                float scale=SSCALE.value/100f;
                var pose=g.pose();pose.pushMatrix();pose.translate((float)x,(float)y).scale(scale);
                int n=editor?ENTRIES.value:Math.min(ENTRIES.value,list.size());
                panel(g,0,0,158,23+n*15,PANEL);
                text(g,"PEARL PULLS    "+list.size(),6,7,MINT);
                for(int i=0;i<n;i++) {
                    int row=21+i*15;
                    if(editor) { text(g,"Pull #"+(i+1)+"    /    Drag to move",6,row,GREY);continue; }
                    var p=list.get(i);
                    String s=Stasis.direction(p)+" "+p.label()+"  "+fmt("%.0fm",p.distance())+"  "+p.status();
                    text(g,mc.font.plainSubstrByWidth(s,146),6,row,p.active?WHITE:GREY);
                    actions.add(new Action(x,y+(int)((row-2)*scale),listWidth(),(int)(15*scale),()->Stasis.selected=p));
                }
                pose.popMatrix();
            }
        }
        if(editor) return;
        var p=Stasis.selected!=null?Stasis.selected:now()<Stasis.until?Stasis.recent:null;
        if(p!=null && STASIS.on()) {
            boolean detail=Stasis.selected!=null;
            int x=detail?g.guiWidth()/2-110:x(g,NX,220),y=detail?g.guiHeight()/2-50:y(g,NY,83);
            panel(g,x,y,220,detail?103:82,PANEL);
            text(g,detail?p.label()+"   /   "+p.status():"PEARL PULL DETECTED",x+8,y+7,MINT);
            text(g,p.xyz()+"   "+fmt("%.1fm",p.distance()),x+8,y+22,WHITE);
            text(g,"Pearls: "+p.pearls+"   /   Hold "+key("interact"),x+8,y+37,GREY);
            btn(g,x+7,y+55,123,p.marked?"Remove waypoint":"Set waypoint",()->Stasis.mark(p,!p.marked));
            btn(g,x+135,y+55,78,"Ignore",()->Stasis.ignore(p));
            if(detail) {
                btn(g,x+7,y+77,123,"Copy XYZ",()->mc.keyboardHandler.setClipboard(p.xyz()));
                btn(g,x+135,y+77,78,"Close",()->Stasis.selected=null);
            }
        } else drawTip(g);
    }
    public static void drawTip(GuiGraphics g) {
        if(!visible || !TIPS.on() || hidden()) return;
        int x=x(g,NX,234),y=y(g,NY,90);
        panel(g,x,y,234,90,PANEL);
        text(g,"PEARL HELPER    /    TIP",x+8,y+7,MINT);
        int row=y+23;
        for(var line:mc.font.split(net.minecraft.network.chat.Component.literal(tipText()),216)) {
            g.drawString(mc.font,line,x+8,row,WHITE,false);row+=10;
        }
        text(g,"Hold "+key("interact")+" to click",x+8,y+50,GREY);
        btn(g,x+8,y+63,92,"Got it",()->visible=false);
        btn(g,x+105,y+63,121,"Disable tips",()->{TIPS.value=0;visible=false;Config.save();});
        g.fill(x+6,y+85,x+6+(int)Math.clamp(222*(until-now())/(DURATION.value*1000L),0L,222L),y+86,MINT);
    }
}
