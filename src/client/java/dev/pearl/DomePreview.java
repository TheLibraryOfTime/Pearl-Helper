package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.Items;
import java.util.*;
import static dev.pearl.Pearl.*;
import static dev.pearl.Config.*;
import static dev.pearl.Hud.*;
import static dev.pearl.InterceptMath.*;

final class DomePreview extends PanelScreen {
    private final Screen parent;
    private double angle=.55,tilt=.43,zoom=1;
    private boolean outer,sliding;
    private long demo;
    private int sliderStart,sliderWidth;
    private List<V> arc=List.of();
    private Result result;
    DomePreview(Screen parent) { super("Iron Dome");this.parent=parent; }
    @Override public void onClose() { mc.setScreen(parent); }
    private void simulate() {
        var points=new ArrayList<V>();
        V p=new V(-Math.min(PROTECT.value*.8,14),1.5,0),v=new V(1.05,.8,.25);
        for(int i=0;i<80 && p.y()>0;i++) {
            points.add(p);v=v.add(new V(0,-.03,0)).mul(.99f);p=p.add(v);
        }
        arc=points;
        var input=new Input(new V(0,1.62,0),new V(0,0,0),new V(0,0,0),0,1,
                PROTECT.value,MINIMUM.value,.3125,.3125,STRATEGY.value,CONFIDENCE.value,ANALYSE.on());
        var options=InterceptMath.solve(points,input);
        result=options.isEmpty()?null:options.getFirst();demo=now();
    }
    private int cx,cy;
    private double scale;
    private Pt project(V v) {
        double x=v.x()*Math.cos(angle)-v.z()*Math.sin(angle),z=v.z()*Math.cos(angle)+v.x()*Math.sin(angle);
        return new Pt((float)(cx+x*scale),(float)(cy+(z*Math.sin(tilt)-v.y()*Math.cos(tilt))*scale));
    }
    private void shell(GuiGraphics g,double radius,int colour) {
        Pt[] last=new Pt[48];
        for(int i=0;i<=8;i++) {
            double b=Math.PI*i/16,r=radius*Math.cos(b);
            Pt prev=null,first=null;
            for(int j=0;j<48;j++) {
                double a=j*Math.PI/24;
                var pt=project(new V(r*Math.cos(a),radius*Math.sin(b),r*Math.sin(a)));
                if(j==0) first=pt;
                if(i!=8) line(g,prev,pt,colour,1);
                if(j%4==0) line(g,last[j],pt,colour,1);
                last[j]=prev=pt;
            }
            if(i!=8) line(g,prev,first,colour,1);
        }
    }
    private void item(GuiGraphics g,Pt p,net.minecraft.world.item.Item type) {
        g.renderFakeItem(type.getDefaultInstance(),Math.round(p.x())-8,Math.round(p.y())-8);
    }
    @Override public void render(GuiGraphics g,int x,int y,float t) {
        super.render(g,x,y,t);
        g.fill(0,0,width,height,0xf5101923);
        int bottom=height-62;
        cx=width/2;cy=30+(int)((bottom-30)*.66);
        double radius=outer?Math.max(DETECT.value,PROTECT.value):PROTECT.value;
        scale=zoom*Math.min(width*.43,(bottom-30)*.60)/(outer?Math.max(32,DETECT.value):32+radius*2/3);
        g.enableScissor(0,28,width,bottom);
        // Orthographic grass plane and world-space grid, rotated with the dome.
        int horizon=Math.max(28,cy-(int)(32*scale*Math.sin(tilt)*1.3));
        g.fillGradient(0,horizon,width,bottom,0xff26422d,0xff476e39);
        var random=new Random(1450);
        for(int i=0;i<650;i++) {
            int gx=random.nextInt(width),gy=horizon+random.nextInt(Math.max(1,bottom-horizon));
            g.fill(gx,gy,gx+3,gy+1,random.nextBoolean()?0x325dc047:0x30122710);
        }
        double step=Math.max(1,Math.ceil(10/scale)),limit=step*30;
        for(double a=-step*30;a<=step*30;a+=step) {
            line(g,project(new V(a,0,-limit)),project(new V(a,0,limit)),0x264fbc88,1);
            line(g,project(new V(-limit,0,a)),project(new V(limit,0,a)),0x264fbc88,1);
        }
        if(outer) shell(g,DETECT.value,0x5979bfff);
        int color=colors[ICOLOR.value];
        shell(g,PROTECT.value,(color&0xffffff)|(IALPHA.value*255/100<<24));
        Pt base=new Pt(cx,cy),edge=project(new V(PROTECT.value,0,0));
        line(g,base,edge,color,2);
        text(g,PROTECT.value+" m",(int)((cx+edge.x())/2),(int)((cy+edge.y())/2)-11,WHITE);
        if(me!=null) {
            int size=Math.clamp((int)scale,10,40);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,cx-size*2,cy-2*size,cx+size*2,cy+2,
                    size,0,cx+(float)Math.sin(angle)*70,cy-size,me);
        }
        if(demo!=0 && !arc.isEmpty()) {
            int tick=(int)((now()-demo)/115);
            int end=result==null?arc.size()-1:result.ticks()+1;
            int n=Math.min(end,tick);
            for(int i=1;i<=n;i++) line(g,project(arc.get(i-1)),project(arc.get(i)),GOLD,2);
            item(g,project(arc.get(n)),Items.ENDER_PEARL);
            if(result!=null && n>0) {
                V from=new V(0,1.62,0),to=from.add(result.aim().mul(1.5*(n-1)));
                line(g,project(from),project(to),WHITE,2);
                item(g,project(to),Items.WIND_CHARGE);
                if(n==end) text(g,"Predicted contact",8,35,MINT);
            } else if(result==null) text(g,"No clear solution",8,35,GOLD);
            if(tick>end+20) demo=0;
        }
        g.disableScissor();
        g.nextStratum();
        text(g,"IRON DOME   /   PREVIEW",9,10,MINT);
        button(g,width-63,5,55,"Back",false,this::onClose);
        sliderStart=112;sliderWidth=width-166;
        text(g,"Protection radius",10,bottom+9,WHITE);
        int handle=sliderStart+sliderWidth*(PROTECT.value-PROTECT.min)/(PROTECT.max-PROTECT.min);
        g.fill(sliderStart,bottom+12,sliderStart+sliderWidth,bottom+14,GREY);
        g.fill(sliderStart,bottom+12,handle,bottom+14,MINT);g.fill(handle-2,bottom+8,handle+2,bottom+18,WHITE);
        text(g,PROTECT.value+" m",width-45,bottom+9,MINT);
        button(g,8,bottom+23,77,"Test shot",true,this::simulate);
        button(g,90,bottom+23,88,"Scan "+DETECT.value+"m",outer,()->outer=!outer);
        button(g,183,bottom+23,42,"Top",false,()->tilt=1.54);
        button(g,230,bottom+23,50,"Reset",false,()->{angle=.55;tilt=.43;zoom=1;});
        text(g,"Drag to orbit   /   Scroll to zoom   /   Avatar enlarged",9,bottom+47,GREY);
    }
    private void adjust(double x) {
        PROTECT.value=Math.clamp((int)Math.round(PROTECT.min+(x-sliderStart)*(PROTECT.max-PROTECT.min)/sliderWidth),PROTECT.min,PROTECT.max);
        demo=0;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(e.y()>height-62 && e.y()<height-41) { sliding=true;adjust(e.x());return true; }
        return super.mouseClicked(e,twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if(sliding) adjust(e.x());
        else { angle+=dx*.015;tilt=Math.clamp(tilt+dy*.01,.12,1.54); }
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {sliding=false;return true;}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        zoom=Math.clamp(zoom*Math.exp(.12*dy),.35,5);return true;
    }
}
