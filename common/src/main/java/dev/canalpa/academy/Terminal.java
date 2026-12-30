package dev.canalpa.academy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import static dev.canalpa.academy.FieldClient.*;

final class Terminal extends Screen {
    static final int ICE=0xff69f5ff, MINT=0xff85ffca, SUN=0xffffc46a, TEXT=0xffedf8ff,
        DIM=0xff97b4c9, INK=0xf0091422, EDGE=0xff28485c, ALERT=0xffff8266;
    int tab=1;
    static final String[] names={"Arc Generation","Magnet Manipulation","Railgun"};
    static final int[] tint={ICE,MINT,SUN};
    Terminal() { super(Component.literal("Electromaster")); }
    static void rect(GuiGraphics g,int x,int y,int w,int h,int c) {
        if(w>0 && h>0) g.fill(x,y,x+w,y+h,c);
    }
    static void text(GuiGraphics g,String s,int x,int y,int c) { g.drawString(mc.font,s,x,y,c,false); }
    static void right(GuiGraphics g,String s,int x,int y,int c) { text(g,s,x-mc.font.width(s),y,c); }
    static void mid(GuiGraphics g,String s,int x,int y,int c) { text(g,s,x-mc.font.width(s)/2,y,c); }
    static void line(GuiGraphics g,int x,int y,int ex,int ey,int c) {
        int n=Math.max(1,Math.max(Math.abs(ex-x),Math.abs(ey-y)));
        for(int i=0;i<=n;i++) rect(g,x+(ex-x)*i/n,y+(ey-y)*i/n,1,1,c);
    }
    static void ring(GuiGraphics g,int x,int y,int r,double first,double extent,int c) {
        int n=Math.max(1,(int)(Math.abs(extent)*r*1.25));
        for(int i=0;i<=n;i++) {
            double a=first+extent*i/n;
            rect(g,x+(int)Math.round(Math.cos(a)*r),y+(int)Math.round(Math.sin(a)*r),1,1,c);
        }
    }
    static void glyph(GuiGraphics g,int x,int y,int i,int c) {
        if(i==0) {
            for(int n=0;n<3;n++) {
                line(g,x+2+n,y-7,x-4+n,y+1,c);
                line(g,x-4+n,y+1,x+1+n,y-1,c);
                line(g,x+1+n,y-1,x-3+n,y+7,c);
            }
        } else if(i==1) {
            for(int k:new int[]{-1,1}) {
                line(g,x,y-6,x+6*k,y-3,c); line(g,x,y,x+6*k,y-3,c);
                line(g,x+6*k,y-3,x+6*k,y+3,c); line(g,x,y+6,x+6*k,y+3,c);
            }
            rect(g,x,y,1,6,c);
        } else {
            for(int k:new int[]{-1,0,1}) line(g,x-5,y+5+k*3,x+5,y-5+k*3,c);
        }
    }
    static void track(GuiGraphics g,int x,int y,int w,int h,double f,int c) {
        rect(g,x,y,w,h,0xff22384b);
        rect(g,x,y,(int)Math.round(w*Mth.clamp(f,0,1)),h,c);
        for(int i=1;i<10;i++) rect(g,x+i*w/10,y,1,h,0x9f071622);
    }
    static void overlay(GuiGraphics g) {
        int x=8,y=8,w=compact?105:148, h=compact?17:43;
        int color=lock>0?ALERT:ICE;
        g.fillGradient(x,y,x+w,y+h,0xea071524,0xbf0b1d2f);
        rect(g,x,y,2,h,color);
        if(!compact) {
            glyph(g,x+12,y+9,0,color);
            text(g,"ELECTROMASTER",x+23,y+5,TEXT);
            right(g,label(guide)+"  ›",x+w-6,y+5,color);
            text(g,lock>0?"OVERLOAD":"CP  "+cp,x+6,y+18,color);
            right(g,"MAG  L"+rank(),x+w-6,y+18,MINT);
        }
        int ty=y+(compact?4:30);
        track(g,x+6,ty,w-12,4,cp/1000d,color);
        track(g,x+6,ty+6,w-12,2,heat/100d,heat>75?ALERT:SUN);
        if(!compact) {
            int[] cds={arcCD,moveCD,railCD};
            int[] sleep={12,12,90};
            var controls=keys();
            for(int i=0;i<3;i++) {
                int bx=x+50*i, c=cds[i]>0?DIM:tint[i];
                rect(g,bx,y+h+2,48,18,0xda081727);
                glyph(g,bx+10,y+h+10,i,c);
                right(g,cds[i]>0?((cds[i]+19)/20)+"s":label(controls.get(i)),bx+42,y+h+7,c);
                rect(g,bx,y+h+19,(int)(48*(1-Mth.clamp((float)cds[i]/sleep[i],0,1))),1,c);
            }
        }
        int cx=g.guiWidth()/2, cy=g.guiHeight()/2;
        var charge=charges.get(me());
        if(charge!=null) {
            double f=Math.min(1,charge.age(0)/Flux.CHARGE_TICKS);
            ring(g,cx,cy,17,-Math.PI/2,6.28,0x9025475c);
            ring(g,cx,cy,17,-Math.PI/2,6.28*f,SUN);
            badge(g,cx,cy+26,f>=1?"RELEASE":"CHARGING",SUN);
        } else if(fields.containsKey(me())) {
            badge(g,cx,cy+25,label(magnet)+"  Place    •    Sneak + "+label(magnet)+"  Cancel",MINT);
        }
    }
    static void badge(GuiGraphics g,int x,int y,String s,int c) {
        int w=mc.font.width(s)+14;
        rect(g,x-w/2,y-4,w,16,0xdc051425);
        mid(g,s,x,y,c);
    }
    @Override public boolean isPauseScreen() {return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        int x=(width-312)/2,y=(height-212)/2,c=tint[tab];
        double phase=(tick+dt)*.028;
        g.fillGradient(0,0,width,height,0x9f031224,0xc9030b16);
        rect(g,x-1,y-1,314,214,EDGE);
        g.fillGradient(x,y,x+312,y+212,0xfd112638,0xfd060f1d);
        rect(g,x,y,312,2,c);
        text(g,"ACADEMYCRAFT",x+12,y+11,TEXT);
        right(g,"CANALPA  /  01",x+300,y+11,c);
        rect(g,x+12,y+27,288,1,EDGE);
        int cx=x+50,cy=y+75;
        for(int i=0;i<10;i++) {
            double a=i*Math.PI/5+phase;
            ring(g,cx,cy,33,a,.44,EDGE);
            ring(g,cx,cy,27,-a,.21,i%3==0?c:DIM);
        }
        ring(g,cx,cy,20,0,6.29,EDGE);
        ring(g,cx,cy,21,phase*2,2.1,c);
        g.pose().pushPose(); g.pose().translate(cx,cy,0); g.pose().scale(2,2,1);
        glyph(g,0,0,tab,c); g.pose().popPose();
        mid(g,"LV "+rank(),cx,y+114,MINT);
        text(g,"ELECTROMASTER",x+99,y+37,TEXT);
        for(int i=0;i<3;i++) {
            int yy=y+50+25*i;
            boolean hot=mx>=x+98 && mx<x+300 && my>=yy && my<yy+23;
            rect(g,x+98,yy,202,23,i==tab?0xff1b3d4c:hot?0xff152c3f:INK);
            if(i==tab) rect(g,x+98,yy,2,23,tint[i]);
            glyph(g,x+111,yy+11,i,tint[i]);
            text(g,names[i],x+124,yy+7,i==tab?TEXT:DIM);
            right(g,label(keys().get(i)),x+291,yy+7,tint[i]);
        }
        rect(g,x+12,y+128,288,1,EDGE);
        String[] title={"CHAIN DISCHARGE    /    90 CP","IRON SAND    /    "+moves+" OF 8 MOVES","LINEAR ACCELERATOR    /    320 CP"};
        text(g,title[tab],x+12,y+136,c);
        String action=label(keys().get(tab));
        String[] copy={
            "Tap "+action+" to strike a target within 15 blocks. The arc jumps once to a nearby hostile. Rest to recover CP. Full strain temporarily shuts down your powers.",
            "Tap "+action+" on metal, then tap a surface to move it. Sneak + "+action+" cancels. At level 5, you sense traces of iron sand in dirt and stone, so even earth answers your pull.",
            "Hold "+action+" for one second, then release. One iron ingot or block fuels a penetrating shot. Creative needs no ammo. Solid walls stop the beam."
        };
        g.drawWordWrap(mc.font,Component.literal(copy[tab]),x+12,y+149,289,TEXT);
        rect(g,x+12,y+188,288,1,EDGE);
        text(g,compact?"HUD  /  MINI":"HUD  /  FULL",x+12,y+196,ICE);
        mid(g,reduced?"FX  /  LOW":"FX  /  FULL",x+159,y+196,MINT);
        right(g,"ESC  /  EXIT",x+300,y+196,DIM);
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        double x=mx-(width-312)/2, y=my-(height-212)/2;
        if(button==0 && x>=98 && x<300 && y>=50 && y<125) {tab=(int)((y-50)/25); return true;}
        if(button==0 && y>=189 && y<=211 && x>=0 && x<312) {
            if(x<103) compact=!compact;
            else if(x<210) reduced=!reduced;
            else onClose();
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(guide.matches(key,scan)) {onClose();return true;}
        if(key==264 || key==265) {tab=(tab+(key==264?1:2))%3;return true;}
        return super.keyPressed(key,scan,mods);
    }
}
