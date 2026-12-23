package dev.pearl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import static dev.pearl.Hud.*;

abstract class PanelScreen extends Screen {
    record Button(int x,int y,int w,int h,IntConsumer action) {
        boolean contains(double mx,double my) { return mx>=x && mx<x+w && my>=y && my<y+h; }
    }
    final ArrayList<Button> buttons=new ArrayList<>();
    int mx,my;
    PanelScreen(String title) { super(Component.literal(title)); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t) {}
    @Override public void render(GuiGraphics g,int x,int y,float t) {
        buttons.clear(); mx=x; my=y;
    }
    void button(GuiGraphics g,int x,int y,int w,String label,boolean active,Runnable action) {
        Button btn=new Button(x,y,w,17,n->action.run());
        buttons.add(btn);
        boolean hover=btn.contains(mx,my);
        panel(g,x,y,w,17,active?(hover?0xff94ffde:MINT):(hover?0xff394955:TILE));
        text(g,label,x+(w-font.width(label))/2,y+5,active?0xff10221e:WHITE);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        for(var b:buttons) if(b.contains(e.x(),e.y())) {
            b.action.accept(e.button()==1?-1:1);
            return true;
        }
        return false;
    }
    @Override public void removed() { Config.save(); }
}
