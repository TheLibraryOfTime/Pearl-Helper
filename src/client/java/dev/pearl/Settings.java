package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import static dev.pearl.Hud.*;
import static dev.pearl.Config.*;

final class Settings extends PanelScreen {
    private static final String[] TABS={"Intercept","Combat","Strike","Map","Trajectory","HUD"};
    private static final Config[] BEGIN={INTERCEPT,COMBAT,MODE,RADIUS,TRAJECTORY,ALERTS,NX};
    private static final Config[] ENGINES={INTER_ENGINE,null,STRIKE_ENGINE,MAP_ENGINE,LINE_ENGINE,null};
    private static final String[][] HELP={
        {"Initial impact estimate","Track pearl and match landing","Refined launch angles + tracking"},null,
        {"Classic ballistic solver","Sent movement + spread-aware arcs","Refine actual packet angles"},
        {"Fixed pivot camera","Cursor zoom and faster orbit","Terrain-aware range dome"},
        {"Tick updates, custom styles","Frame updates, solid line","Compare planned and server paths"},null};
    private boolean choosing;
    private int tab,scroll,drag;
    private boolean editor;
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
        int w=Math.min(width-14,380),h=Math.min(height-12,314);
        int l=(width-w)/2,top=(height-h)/2;
        panel(g,l,top,w,h,PANEL);
        text(g,"PEARL",l+12,top+11,MINT);
        text(g,"HELPER",l+49,top+11,WHITE);
        button(g,l+w-26,top+6,19,"x",false,this::onClose);
        g.fill(l+9,top+28,l+w-9,top+29,TILE);
        for(int i=0;i<TABS.length;i++) {
            int n=i;
            button(g,l+8,top+36+21*i,76,TABS[i],i==tab,()->{tab=n;scroll=0;});
        }
        button(g,l+8,top+h-27,76,"Edit HUD",false,()->editor=true);
        Config engine=ENGINES[tab];
        var rows=java.util.EnumSet.range(BEGIN[tab],Config.values()[BEGIN[tab+1].ordinal()-1])
                .stream().filter(Config::visible).toList();
        int extra=engine==null?0:22;
        int count=rows.size(),visible=(h-58-extra)/21;
        scroll=Math.clamp(scroll,0,Math.max(0,count-visible));
        int left=l+94,right=l+w-12;
        if(engine!=null) button(g,left,top+36,right-left,"Engine Version   /   "+engine.text(),false,()->choosing=true);
        for(int i=0;i<Math.min(visible,count-scroll);i++) {
            Config c=rows.get(scroll+i);
            int row=top+36+extra+i*21;
            Button b=new Button(left,row,right-left,19,n->{c.change(n);Config.save();});
            buttons.add(b);
            panel(g,left,row,right-left,19,b.contains(x,y)?0xff31404b:0xff1a232e);
            text(g,c.label,left+6,row+6,WHITE);
            String val=c.choices.length==0?"-  "+c.text()+"  +":c.text();
            text(g,val,right-font.width(val)-6,row+6,c.on()||c.choices.length!=2?MINT:GREY);
            if(c.choices.length==0) {
                buttons.removeLast();
                buttons.add(new Button(left,row,right-left,19,n->{
                    c.change(n<0 || mx<right-21?-1:1); Config.save();
                }));
            }
        }
        if(count>visible) {
            int start=top+36+extra+scroll*visible*21/count;
            g.fill(right+3,start,right+5,start+visible*visible*21/count,MINT);
        }
        text(g,tab==1?"0 s disables a condition":tab==0?"Friends "+friends.size()+"    Targets "+targets.size():
                "LMB / RMB   Change     Scroll   List",left,top+h-17,GREY);
        if(choosing && engine!=null) {
            buttons.clear();
            g.nextStratum();
            g.fill(0,0,width,height,0xb0080d14);
            int px=width/2-114,py=height/2-59;
            panel(g,px,py,228,118,TILE);
            text(g,"Engine Version",px+12,py+10,MINT);
            int hover=engine.value;
            for(int i=0;i<3;i++) {
                int version=i;
                button(g,px+10,py+26+22*i,208,engine.choices[i]+(i==2?"  (recommended)":""),engine.value==i,()->{
                    engine.select(version); choosing=false; scroll=0;
                });
                if(buttons.getLast().contains(x,y)) hover=i;
            }
            text(g,HELP[tab][hover],px+11,py+98,WHITE);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        scroll-=(int)Math.signum(dy); return true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(super.mouseClicked(e,twice)) return true;
        if(choosing) { choosing=false; return true; }
        if(!editor) return false;
        for(int i=1;i<=2;i++) {
            int w=i==1?196:135,h=i==1?22:38;
            dx=e.x()-(width-w)*(i==1?NX:HX).value/100;
            dy=e.y()-(height-h)*(i==1?NY:HY).value/100;
            if(dx>=0 && dx<w && dy>=0 && dy<h) { drag=i; return true; }
        }
        return false;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double x,double y) {
        if(drag==0) return false;
        (drag==1?NX:HX).value=Math.clamp((int)Math.round((e.x()-dx)*100/(width-(drag==1?196:135))),0,100);
        (drag==1?NY:HY).value=Math.clamp((int)Math.round((e.y()-dy)*100/(height-(drag==1?22:38))),0,100);
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) { drag=0; return true; }
}
