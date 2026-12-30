package dev.canalpa.academy;

import java.util.Arrays;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Optics.*;

final class Terminal extends Screen {
    static final String[] TABS={"SKILL TREE","LOADOUT","DEVELOPER"};
    static final int[] X={138,276,431,582,715,277,431,582,555};
    static final int[] Y={361,258,258,258,347,502,416,416,549};
    static final String[] LABELS={"Arc Generation","Charging","Movement","Manipulation","Detection",
        "Bioelectricity","Thunder Bolt","Railgun","Thunderfall"};
    private final Layer board=new Layer("network",800,720);
    private final Layer panel=new Layer("readout",480,720);
    int tab=tree.energy()>=0?2:0;
    Skill selected=Skill.ARC;
    int output=tree.output();
    boolean dragging;

    Terminal() {super(Component.literal("Electromaster"));}
    @Override public boolean isPauseScreen() {return false;}
    @Override public void removed() {board.release();panel.release();}
    static String keyFor(Skill k) {
        return label(k==Skill.ARC?arc:k==Skill.MOVE?magnet:k==Skill.RAIL?rail:aux);
    }
    static String binding(Skill k) {
        return knows(k) && (!k.auxiliary() || k==equipped())?keyFor(k):"";
    }
    private Skill hover(double x,double y) {
        for(Skill k:Skill.ALL) {
            int i=k.ordinal();
            if(tab==0 && Math.abs(x-X[i])<59 && y>Y[i]-40 && y<Y[i]+65) return k;
            if(tab==1 && x>=93+(i%3)*221 && x<307+(i%3)*221 && y>=220+(i/3)*129 && y<341+(i/3)*129) return k;
            if(tab==2 && x>=411 && x<753 && y>=222+i*42 && y<262+i*42) return k;
        }
        return null;
    }
    private void graph(Optics o,Skill hot) {
        o.glow(395,389,341,0x2b097fff);
        for(int x=97;x<762;x+=18) for(int y=197;y<603;y+=18)
            o.rect(x,y,1.25,1.25,0x4269c3ff);
        for(int j=0;j<4;j++) o.arc(421,381,125+j*34,10+j*30,293,1,0x1158baff);
        for(Skill k:Skill.ALL) for(Skill.Gate gate:k.gates) {
            int i=k.ordinal(),j=gate.parent().ordinal();
            int x=X[j],y=Y[j],dx=X[i],dy=Y[i];
            boolean focus=k==selected || gate.parent()==selected;
            int c=tree.proficiency()[j]>=gate.percent()?(focus?ICE:0xaa5caedf):0x655686a1;
            double[] p;
            if(k==Skill.STRIKE && gate.parent()==Skill.ARC) p=new double[]{x,y,359,y,dx,dy};
            else if(k==Skill.PULL && gate.parent()==Skill.ARC) p=new double[]{x,y,x,219,162,195,406,195,dx,220,dx,dy};
            else if(k==Skill.STRIKE && gate.parent()==Skill.CURRENT) p=new double[]{x,y,327,y,dx,dy};
            else if(k==Skill.BODY && gate.parent()==Skill.CURRENT) p=new double[]{x,y,230,311,230,452,dx,dy};
            else p=new double[]{x,y,dx,dy};
            if(focus) o.line(0x2456abff,6,p);
            o.line(c,focus?1.8:1.2,p);
        }
        for(Skill k:Skill.ALL) {
            int i=k.ordinal(),x=X[i],y=Y[i];
            boolean active=k==selected, learned=knows(k), ready=k.available(tree.proficiency());
            int c=active?WHITE:learned || ready?ICE:0xff759bb3;
            o.glow(x,y,active?83:51,active?0xb52490ff:learned?0x67459eff:0x33000000);
            int r=active?37:32;
            o.fill(active?0xf6c6f3ff:0xf5082239,x-r,y,x-r*.5,y-r*.866,x+r*.5,y-r*.866,x+r,y,x+r*.5,y+r*.866,x-r*.5,y+r*.866);
            o.line(c,1.6,x-r,y,x-r*.5,y-r*.866,x+r*.5,y-r*.866,x+r,y,x+r*.5,y+r*.866,x-r*.5,y+r*.866,x-r,y);
            for(int v=0;v<6;v++) o.arc(x,y,r+5,60*v+8,44,active?2:1,active?WHITE:LINE);
            o.icon(x,y,k,active?DARK:c,active?1.25:1);
            String key=binding(k);
            if(!key.isBlank() || ready) {
                o.rect(x+19,y-38,23,19,ICE);
                o.mid(ready?"+":key,x+30,y-24,MEDIUM,12,DARK);
            }
            String name=LABELS[i];
            float w=o.width(name,MEDIUM,15);
            o.rect(x-w*.5-6,y+40,w+12,21,0xcf071d33);
            o.mid(name,x,y+56,MEDIUM,15,learned || active?WHITE:MUTED);
        }
    }
    private void loadout(Optics o,Skill hot) {
        for(Skill k:Skill.ALL) {
            int i=k.ordinal(),x=93+(i%3)*221,y=220+(i/3)*129;
            boolean active=k==selected;
            int c=active?DARK:knows(k)?WHITE:MUTED;
            o.wash(x,y,214,121,active?WHITE:k==hot?0xbb196ba2:0x80306085,active?ICE:0x65235471);
            o.icon(x+31,y+34,k,active?DARK:ICE,.96);
            String b=binding(k);
            o.right(!knows(k)?"LOCKED":b.isBlank()?"AVAILABLE":"KEY   "+b,x+196,y+34,MEDIUM,13,c);
            o.text(LABELS[i],x+16,y+87,TITLE,21,c);
            o.rect(x+16,y+102,180,3,0x603c7ea1);
            o.rect(x+16,y+102,1.8*Math.max(0,tree.proficiency()[i]),3,active?DARK:ICE);
        }
    }
    private void developer(Optics o,Skill hot) {
        boolean online=tree.energy()>=0;
        o.text(online?"CONNECTED":"OFFLINE",98,247,MEDIUM,15,ICE);
        o.text(online?tree.energy()+" / 15":"Ability Developer",98,288,TITLE,32,WHITE);
        for(int i=0;i<15;i++) o.rect(98+18*i,310,15,6,i<tree.energy()?ICE:LINE);
        o.wrap(online?"Use redstone dust for three charge or Current Charging for one. Stay within six blocks during a lesson.":
            "Craft a Developer and open it with an empty hand. Feed it redstone dust to start learning.",98,352,268,16,WHITE);
        o.text("CRAFTING GRID",98,471,MEDIUM,13,ICE);
        String[] grid={"Iron","Quartz","Iron","Copper","Amethyst","Copper","Iron","Redstone","Iron"};
        for(int i=0;i<9;i++) {
            int x=98+90*(i%3),y=482+29*(i/3);
            o.rect(x,y,87,26,0x55347bb3);
            o.mid(grid[i],x+43,y+18,MEDIUM,14,WHITE);
        }
        o.text("Use ingots and an amethyst shard.",98,590,BODY,14,MUTED);
        for(Skill k:Skill.ALL) {
            int i=k.ordinal(),y=222+i*42;
            boolean active=k==selected;
            o.rect(411,y,342,39,active?ICE:hot==k?0x983185ba:0x7025537e);
            o.icon(434,y+19,k,active?DARK:ICE,.63);
            o.text(k.title,458,y+25,MEDIUM,15,active?DARK:WHITE);
            String state=knows(k)?"Ready":k.available(tree.proficiency())?k.tier+" charge":"Locked";
            o.right(state,741,y+24,MEDIUM,13,active?DARK:ICE);
        }
    }
    private void left(Optics o,Skill hot) {
        o.wash(64,42,736,54,0xc5104069,0x95345472);
        o.rect(64,42,59,54,ICE);
        o.icon(93,69,Skill.ARC,DARK,1.05);
        for(int i=0;i<3;i++) {
            int x=128+i*224;
            o.rect(x,42,220,54,i==tab?0xd03893ca:0x68012343);
            o.mid(TABS[i],x+110,76,MEDIUM,18,i==tab?WHITE:ICE);
            if(i==tab) o.rect(x,93,220,3,WHITE);
        }
        o.rule(64,41,736);o.rule(64,97,736);
        o.wash(77,110,715,515,0xd108203a,0xd0051629);
        o.text(tab==0?"Electromaster":tab==1?"Skill loadout":"Ability Developer",100,157,TITLE,34,WHITE);
        o.right("LEVEL   0"+Skill.level(tree.proficiency()),760,153,MEDIUM,17,ICE);
        o.rect(99,176,663,1,LINE);
        switch(tab) {
            case 1 -> loadout(o,hot);
            case 2 -> developer(o,hot);
            default -> graph(o,hot);
        }
        o.rect(77,633,715,43,0xdb082037);
        o.text(tab==2?"Select a skill to develop.":tab==1?"Select a skill and equip it on "+label(aux)+".":
            tree.creative()?"Creative mode    /    All skills unlocked":"Train your skills, then learn at a Developer.",100,660,MEDIUM,15,MUTED);
        o.right(compact?"HUD   MINI":"HUD   FULL",657,660,MEDIUM,14,ICE);
        o.right(reduced?"FX   LOW":"FX   FULL",763,660,MEDIUM,14,ICE);
        o.rule(77,677,715);
    }
    private void meter(Optics o,int x,int y,String name,String value) {
        o.text(name,x,y,BODY,15,MUTED);o.right(value,x+158,y,MEDIUM,16,WHITE);
    }
    private boolean equip() {return knows(selected) && selected.auxiliary() && selected!=equipped();}
    private boolean learn() {
        return tree.energy()>=0 && (tree.creative() || (selected.available(tree.proficiency()) && tree.energy()>=selected.tier));
    }
    private void right(Optics o,boolean hover) {
        Skill k=selected;
        int xp=tree.proficiency()[k.ordinal()];
        o.wash(0,42,416,54,0xc410416a,0xc0061c39);
        o.text(tree.energy()>=0?"DEVELOPER    /    "+tree.energy()+" CHARGE":"CANALPA     /     "+cp+" CP",33,75,MEDIUM,17,ICE);
        o.line(WHITE,2,376,60,394,78);o.line(WHITE,2,376,78,394,60);
        o.rule(0,41,416);o.rule(0,97,416);
        o.wash(0,110,404,515,0xdd06182e,0xe70b2841);
        o.glow(320,165,178,0x47388dff);
        o.icon(341,172,k,0x3372d9ff,2.92);
        o.rect(0,110,3,515,BLUE);
        o.text("TIER  0"+k.tier+"     /     "+(xp>=0?"LEARNED":k.available(tree.proficiency())?"AVAILABLE":"LOCKED"),
            32,148,MEDIUM,14,ICE);
        o.text(k.title,32,192,TITLE,Math.min(32,10400f/o.width(k.title,TITLE,32)),WHITE);
        o.wrap(k.description.formatted(keyFor(k)),32,225,341,16,WHITE);
        o.rect(32,312,340,1,LINE);
        if(k==Skill.ARC) {
            var setting=new Discharge.Setting(output);
            o.text("DISCHARGE POWER",32,350,MEDIUM,15,ICE);
            o.right(output+"%",372,351,TITLE,24,WHITE);
            double handle=42+3.26*output;
            for(int i=0;i<=20;i++) o.rect(42+i*16.3,386,1,i%5==0?8:4,LINE);
            o.rect(42,372,326,4,LINE);o.rect(42,372,handle-42,4,ICE);
            o.glow(handle,374,27,0x896ccfff);
            o.arc(handle,374,7,0,360,4,WHITE);o.arc(handle,374,3,0,360,6,BLUE);
            meter(o,32,433,"Cost",setting.cost()+" CP");meter(o,214,433,"Damage",""+setting.damage());
            meter(o,32,469,"Range",setting.range()+" m");meter(o,214,469,"Spread",setting.chance()+"%");
            meter(o,32,505,"Jump radius",setting.spread()+" m");meter(o,214,505,"Max jumps",""+setting.jumps());
        } else {
            meter(o,32,349,"Cost",k.cost+" CP");
            meter(o,214,349,"Recovery",String.format(java.util.Locale.ROOT,"%.1f s",k.cooldown/20f));
            o.text("PREREQUISITES",32,397,MEDIUM,14,ICE);
            int y=430;
            for(Skill.Gate gate:k.gates) {
                int n=tree.proficiency()[gate.parent().ordinal()];
                o.text(gate.parent().title,32,y,BODY,16,WHITE);
                o.right(gate.percent()==0?(n>=0?"Learned":"Required"):Math.max(0,n)+" / "+gate.percent()+"%",
                    372,y,MEDIUM,15,n>=gate.percent()?ICE:HOT);
                y+=31;
            }
            if(Skill.level(tree.proficiency())+1<k.tier) o.text("Learn a tier "+(k.tier-1)+" skill first.",32,y,BODY,15,HOT);
            if(k==Skill.RAIL && Skill.level(tree.proficiency())>=3) o.text("8 coins = 1 copper ingot + 1 gold nugget",32,508,BODY,15,ICE);
        }
        o.rect(32,533,340,1,LINE);
        o.text(xp<0?"DEVELOPMENT COST":"PROFICIENCY",32,570,MEDIUM,14,ICE);
        o.right(xp<0?k.tier+" charge":xp+"%",372,570,MEDIUM,17,WHITE);
        o.rect(32,588,340,5,LINE);
        o.rect(32,588,3.4*Math.max(0,xp),5,ICE);
        boolean enabled=tree.study()<0 && (equip() || learn());
        o.wash(0,633,404,43,enabled?(hover?WHITE:ICE):0xed123857,enabled?0xff51b5f8:0xde0e304f);
        String action=tree.study()>=0?"DEVELOPING   "+(int)(100-100d*tree.remaining()/Skill.ALL[tree.study()].duration())+"%":
            equip()?"EQUIP ON   "+label(aux):learn()?tree.creative()?"CALIBRATE":"LEARN SKILL":
            xp>=0?"EQUIPPED    /    "+keyFor(k):!k.available(tree.proficiency())?"LOCKED":
            tree.energy()<0?"OPEN AN ABILITY DEVELOPER":"ADD REDSTONE DUST";
        o.mid(action,202,661,MEDIUM,16,enabled?DARK:ICE);
        o.rule(0,677,404);
    }
    static double pixelScale() {
        return Math.min(3,Math.min(mc.getWindow().getWidth()/1280d,mc.getWindow().getHeight()/720d));
    }
    double ux(double x) {return (x/width-.5)*mc.getWindow().getWidth()/pixelScale()+640;}
    double uy(double y) {return (y/height-.5)*mc.getWindow().getHeight()/pixelScale()+360;}
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        double scale=pixelScale(),x=mc.getWindow().getWidth()*.5-640*scale,y=mc.getWindow().getHeight()*.5-360*scale;
        Skill hot=hover(ux(mx),uy(my));
        boolean over=ux(mx)>=800 && ux(mx)<=1204 && uy(my)>=633 && uy(my)<=676;
        int common=Objects.hash(Arrays.hashCode(tree.proficiency()),tree.equipped(),tree.energy(),tree.creative(),selected);
        g.fillGradient(0,0,width,height,0x50022240,0x6e031123);
        board.show(g,x,y,scale,Objects.hash(common,hot,tab,compact,reduced),o -> left(o,hot));
        panel.show(g,x+800*scale,y,scale,Objects.hash(common,output,cp,over,tree.study(),tree.remaining()),o -> right(o,over));
    }
    private void slider(double x) { output=Math.clamp(Math.round((x-842)/3.26),0,100); }
    private void apply() {
        if(output!=tree.output()) send.accept(new Protocol.Action(Protocol.POWER+output));
        dragging=false;
    }
    private void execute() {
        if(tree.study()>=0) return;
        if(equip()) send.accept(new Protocol.Action(Protocol.EQUIP+selected.ordinal()));
        else if(learn()) send.accept(new Protocol.Action(Protocol.LEARN+selected.ordinal()));
        else if(!knows(selected)) tab=2;
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0) return false;
        double mx=ux(x),my=uy(y);
        Skill k=hover(mx,my);
        if(k!=null) selected=k;
        else if(my>=42 && my<97 && mx>=64 && mx<800) tab=Math.max(0,(int)((mx-128)/224));
        else if(my>=42 && my<97 && mx>1152 && mx<1216) onClose();
        else if(selected==Skill.ARC && mx>=826 && mx<=1184 && my>=355 && my<=398) {
            dragging=true; slider(mx);
        } else if(my>=633 && my<677) {
            if(mx>=800 && mx<=1204) execute();
            else if(mx>=550 && mx<=675) compact=!compact;
            else if(mx>675 && mx<792) reduced=!reduced;
        } else return false;
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy) {
        if(!dragging) return false;
        slider(ux(x));return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        if(!dragging) return false;
        slider(ux(x)); apply(); return true;
    }
    @Override public void onClose() { if(dragging) apply(); super.onClose(); }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(guide.matches(key,scan)) {onClose();return true;}
        if(key==264 || key==265) {
            selected=Skill.ALL[(selected.ordinal()+(key==264?1:8))%9];return true;
        }
        if(selected==Skill.ARC && (key==262 || key==263)) {
            output=Math.clamp(output+(key==262?5:-5),0,100);apply();return true;
        }
        if(key==257) {execute();return true;}
        return super.keyPressed(key,scan,mods);
    }
    static void overlay(GuiGraphics g) {Sight.render(g);}
}
