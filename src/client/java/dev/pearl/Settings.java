package dev.pearl;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.*;
import java.util.*;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;
import static dev.pearl.Pearl.*;

final class Settings extends PanelScreen {
    private static final String[] TABS={"Intercept","Combat","Strike","Map","Trajectory","Landing ESP","Throw Assist","Projectiles","HUD","Keybinds","Iron Dome","Stasis Finder","Waypoints","Notifications"};
    private static final Config[] BEGIN={INTERCEPT,COMBAT,MODE,CAMERA,TRAJECTORY,ESP,ASSIST,PEARLS,ALERTS,IRON,IRON,STASIS,MARKERS,TIPS,NX};
    private static final String[] CATEGORIES={"Automation","Pearl Strike","Visuals","Detection","Interface"};
    private static final int[][] PAGES={{0,10,6,1},{2,3},{4,5,7},{11,12},{8,13,9}};
    private static final String[][] HISTORY={
        {"Initial forecast only","No angle refinement","Updated prediction + refined angles"},null,
        {"No spread analysis","Less precise launch angles","Movement + refined angles"},
        {"Fixed zoom pivot","Dome stops at player height","Terrain dome + dual controls"},
        {"Updates once per tick","No planned / actual comparison","Live paths + visual offset"}};
    private static final Map<Config,String> GROUPS=Map.of(LOOK,"Freecam",RADIUS,"World",OFFSET,"Line position",
            FIRED,"In flight",DISTANCE,"Limits",WATERMARK,"Watermark",INEW,"Detection filters",COMPENSATE,"Prediction",SAFE,"Safety",INOTIFY,"Display");
    private int tab=TAB.value,nav=-1,drag,sliderX,sliderW;
    private boolean editor,history,editingPrefix;
    private Config slider;
    private KeyMapping listening;
    private Button capture;
    private double dx,dy;
    Settings(boolean hud) { super("Pearl Helper"); editor=hud; }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        super.render(g,x,y,partial);
        g.fill(0,0,width,height,0x99050910);
        if(editor) {
            Hud.draw(g,true);
            button(g,width/2-34,height-24,68,"Done",true,()->editor=false);
            return;
        }
        int w=Math.min(width-14,418),h=Math.min(height-12,340);
        int l=(width-w)/2,top=(height-h)/2;
        panel(g,l,top,w,h,PANEL);
        text(g,"PEARL",l+12,top+11,MINT);
        text(g,"HELPER   "+RELEASE,l+49,top+11,WHITE);
        button(g,l+w-26,top+6,19,"x",false,this::onClose);
        g.fill(l+9,top+28,l+w-9,top+29,TILE);
        var pages=new ArrayList<Integer>();
        for(int i=0;i<PAGES.length;i++) {
            pages.add(-1-i);
            if(!folded.contains(CATEGORIES[i])) for(int id:PAGES[i]) pages.add(id);
        }
        int visibleTabs=Math.min(pages.size(),(h-66)/20);
        if(nav==-1) nav=pages.indexOf(tab)-visibleTabs/2;
        nav=Math.clamp(nav,0,pages.size()-visibleTabs);
        for(int i=0;i<visibleTabs;i++) {
            int n=pages.get(nav+i);
            if(n<0) {
                String category=CATEGORIES[-1-n];
                text(g,(folded.contains(category)?"+ ":"- ")+category,l+10,top+41+20*i,MINT);
                buttons.add(new Button(l+8,top+36+20*i,80,18,a->{if(!folded.add(category)) folded.remove(category);}));
                continue;
            }
            button(g,l+8,top+36+20*i,80,TABS[n],n==tab,()->{TAB.value=tab=n;history=false;});
        }
        if(visibleTabs<pages.size()) {
            int start=top+36+nav*20*visibleTabs/pages.size();
            g.fill(l+89,start,l+91,start+20*visibleTabs*visibleTabs/pages.size(),MINT);
            button(g,l+w-76,top+6,21,"^",false,()->nav=Math.max(0,nav-1));
            button(g,l+w-52,top+6,21,"v",false,()->nav++);
        }
        button(g,l+8,top+h-27,80,"Edit HUD",false,()->editor=true);
        int left=l+96,right=l+w-12,base=top+36;
        if(tab<HISTORY.length && HISTORY[tab]!=null) {
            button(g,left,base,right-left,"Engine Version   /   V3   [Locked]",false,()->history=true);
            base+=22;
        }
        if(tab==9) {
            button(g,left,base,right-left,"Restore default keys",false,Commands::restore);
            base+=22;
        }
        if(tab==10) {
            button(g,left,base,right-left,"V1   /   Range preview + test shot",true,()->mc.setScreen(new DomePreview(this)));
            base+=22;
        }
        var rows=new ArrayList<Object>();
        if(tab==3) rows.add(HINTS);
        if(tab==13) rows.add(ALERTS);
        if(tab==9) {
            rows.add("Prefix"); rows.addAll(binds.values());
        } else {
            boolean hide=false;
            for(Config c:EnumSet.range(BEGIN[tab],Config.values()[BEGIN[tab+1].ordinal()-1])) {
                if(GROUPS.containsKey(c)) {
                    String group=GROUPS.get(c);
                    rows.add(group); hide=folded.contains(group);
                }
                if(!hide && c.visible()) rows.add(c);
            }
        }
        int visible=(top+h-base-22)/21,count=rows.size();
        scroll[tab]=Math.clamp(scroll[tab],0,Math.max(0,count-visible));
        for(int i=0;i<Math.min(visible,count-scroll[tab]);i++) {
            int row=base+i*21;
            Object item=rows.get(scroll[tab]+i);
            boolean hover=x>=left && x<right && y>=row && y<row+19;
            panel(g,left,row,right-left,19,hover?0xff31404b:0xff1a232e);
            if(item instanceof Config c) option(g,c,left,right,row);
            else if(tab==9) keyRow(g,item instanceof KeyMapping k?k:null,left,right,row);
            else {
                String name=item.toString();
                text(g,(folded.contains(name)?"+   ":"-   ")+name,left+6,row+6,MINT);
                buttons.add(new Button(left,row,right-left,19,n->{if(!folded.add(name))folded.remove(name);}));
                if(name.equals("Line position")) button(g,right-43,row+1,41,"Reset",false,()->{
                    for(Config opt:EnumSet.range(OFFSET,PERSPECTIVE)) opt.value=opt.initial;
                });
            }
        }
        if(count>visible) {
            int start=base+scroll[tab]*visible*21/count;
            g.fill(right+3,start,right+5,start+visible*visible*21/count,MINT);
        }
        String hint=switch(tab) {
            case 0 -> "Friends "+friends.size()+"    Targets "+targets.size();
            case 1 -> "0 s disables a condition";
            case 9 -> editingPrefix?"Type a character  /  Esc cancel":listening!=null?"Esc unbind  /  Click outside cancels":"Red = conflict    R = reset";
            default -> "LMB / RMB   Change     Scroll   List";
        };
        text(g,font.plainSubstrByWidth(hint,right-left),left,top+h-17,GREY);
        if(history) history(g);
    }
    private void history(GuiGraphics g) {
        buttons.clear(); g.nextStratum();
        g.fill(0,0,width,height,0xb0080d14);
        int x=width/2-118,y=height/2-62;
        panel(g,x,y,236,124,PANEL);
        text(g,TABS[tab]+"   /   Engine Version",x+10,y+11,MINT);
        button(g,x+209,y+6,18,"x",false,()->history=false);
        int hover=2;
        for(int i=0;i<3;i++) {
            int row=y+29+i*22;
            boolean over=mx>=x+10 && mx<x+226 && my>=row && my<row+19;
            if(over) hover=i;
            panel(g,x+10,row,216,19,over?0xff344150:TILE);
            text(g,"V"+(i+1)+(i<2?"    Legacy   /   Locked":"    Active   /   Locked"),x+18,row+6,i<2?0xff86939e:MINT);
            buttons.add(new Button(x+10,row,216,19,n->{}));
        }
        text(g,HISTORY[tab][hover],x+12,y+102,WHITE);
    }
    private void option(GuiGraphics g,Config c,int l,int r,int y) {
        boolean numeric=c.choices.length==0;
        String val=c==BOOST?fmt("%.1fx",c.value/10d):c.text();
        int gap=numeric?Math.min(104,(r-l)/2):font.width(val)+12;
        text(g,font.plainSubstrByWidth(c.label,r-l-gap-9),l+6,y+6,WHITE);
        text(g,val,r-font.width(val)-6,y+6,c.on()||c.choices.length!=2?MINT:GREY);
        int sx=r-gap,sw=gap-37;
        if(numeric) {
            int end=sx+(c.value-c.min)*sw/(c.max-c.min);
            g.fill(sx,y+9,sx+sw,y+11,GREY); g.fill(sx,y+9,end,y+11,MINT);
            g.fill(end-1,y+6,end+2,y+14,WHITE);
        }
        buttons.add(new Button(l,y,r-l,19,n->{
            if(numeric && n>0 && mx>=sx-2 && mx<=sx+sw+2) {
                slider=c; sliderX=sx; sliderW=sw; slide(mx);
            } else c.change(n);
            custom(c);
        }));
    }
    private void custom(Config c) { if(c==OX || c==OY || c==OZ) PRESET.value=4; }
    private void slide(double x) {
        slider.value=Math.clamp(slider.min+(int)Math.round((x-sliderX)*(slider.max-slider.min)/sliderW/slider.step)*slider.step,slider.min,slider.max);
        custom(slider);
    }
    private void keyRow(GuiGraphics g,KeyMapping key,int l,int r,int y) {
        String label=key==null?"Command prefix":net.minecraft.network.chat.Component.translatable(key.getName()).getString();
        String val=key==null?(editingPrefix?"Type...":prefix):key==listening?"Press a key":key.getTranslatedKeyMessage().getString();
        text(g,font.plainSubstrByWidth(label,r-l-106),l+5,y+6,WHITE);
        text(g,font.plainSubstrByWidth(val,74),r-98,y+6,key!=null && Commands.conflict(key)?RED:MINT);
        Button btn=new Button(l,y,r-l-23,19,n->{ listening=key; editingPrefix=key==null; });
        buttons.add(btn);
        if(key==null?editingPrefix:key==listening) capture=btn;
        button(g,r-22,y+1,21,"R",false,()->{
            if(key==null) prefix="+";
            else Commands.bind(key,key.getDefaultKey());
        });
    }
    private void stop() { editingPrefix=false; listening=null; capture=null; }
    @Override public boolean keyPressed(KeyEvent e) {
        if(listening!=null) {
            Commands.bind(listening,e.key()==256?InputConstants.UNKNOWN:InputConstants.getKey(e)); stop(); return true;
        }
        if(editingPrefix) { if(e.key()==256) stop(); return true; }
        if(history && e.key()==256) { history=false; return true; }
        return super.keyPressed(e);
    }
    @Override public boolean charTyped(CharacterEvent e) {
        if(!editingPrefix) return super.charTyped(e);
        if(validPrefix(e.codepointAsString())) { prefix=e.codepointAsString(); stop(); }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(history || editor || listening!=null || editingPrefix) return true;
        int n=(int)Math.signum(dy);
        if(x<(width-Math.min(width-14,418))/2+94) nav=Math.max(0,nav-n); else scroll[tab]-=n;
        return true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(listening!=null || editingPrefix) {
            if(listening!=null && (e.button()>1 || capture!=null && capture.contains(e.x(),e.y()))) {
                if(listening==binds.get("camera") && e.button()<2) chat("Camera: left and right mouse are reserved");
                else Commands.bind(listening,InputConstants.Type.MOUSE.getOrCreate(e.button()));
            }
            stop(); return true;
        }
        mx=(int)e.x(); my=(int)e.y();
        for(Button b:buttons.reversed()) if(b.contains(mx,my)) { b.action().accept(e.button()==1?-1:1); return true; }
        if(history) { history=false; return true; }
        if(!editor) return false;
        for(int i=5;i>=1;i--) {
            drag=i;
            dx=e.x()-(width-dragWidth())*dragX().value/100;
            dy=e.y()-(height-dragHeight())*dragY().value/100;
            if(dx>=0 && dx<dragWidth() && dy>=0 && dy<dragHeight()) return true;
        }
        drag=0; return false;
    }
    private Config dragX() { return switch(drag){case 1->NX;case 2->HX;case 3->WX;case 4->IX;default->SX;}; }
    private Config dragY() { return switch(drag){case 1->NY;case 2->HY;case 3->WY;case 4->IY;default->SY;}; }
    private int dragWidth() { return switch(drag){case 1->196;case 2->135;case 3->logoWidth();case 4->152;default->OverlayPanel.listWidth();}; }
    private int dragHeight() { return switch(drag){case 1->22;case 2->38;case 3->logoHeight();case 4->56;default->OverlayPanel.listHeight();}; }
    @Override public boolean mouseDragged(MouseButtonEvent e,double x,double y) {
        if(slider!=null) { slide(e.x()); return true; }
        if(drag==0) return false;
        dragX().value=Math.clamp((int)Math.round((e.x()-dx)*100/Math.max(1,width-dragWidth())),0,100);
        dragY().value=Math.clamp((int)Math.round((e.y()-dy)*100/Math.max(1,height-dragHeight())),0,100);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { drag=0; slider=null; return true; }
}
