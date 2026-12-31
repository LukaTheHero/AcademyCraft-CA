package dev.canalpa.academy;

import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Optics.*;

final class Terminal extends Screen {
    static final String[] TABS={"PASSIVE TREE","ARSENAL","DEVELOPER"};
    private final Layer board=new Layer("network",800,720),panel=new Layer("readout",480,720);
    int tab=tree.energy()>=0?2:0;
    Node selected=Node.ARC;
    int output=tree.output(),limit=tree.limit();
    boolean dragging,panning;
    double zoom=1,panX,panY,grabX,grabY;
    Terminal() {super(Component.literal("Electromaster"));}
    @Override public boolean isPauseScreen() {return false;}
    @Override public void removed() {board.release();panel.release();}
    static String keyFor(Skill k) {return bind(k);}
    static String fitted(String key,int len) {return key.length()>len?key.substring(0,len-1)+"…":key;}
    int x(Node n) {return (int)Math.round(432+panX+(n.x-4)*72*zoom);}
    int y(Node n) {return (int)Math.round(399+panY+n.y*52*zoom);}
    int points() {return Node.points(tree.nodes(),tree.xp());}
    boolean available(Node n) {return n.reachable(tree.nodes()) && points()>0;}
    Node hover(double x,double y) {
        if(tab==0 && x>78 && x<791 && y>185 && y<613)
            for(Node n:Node.ALL) if(Math.hypot(x-x(n),y-y(n))<(n.skill!=null?24:17)*Math.sqrt(zoom)) return n;
        for(Skill k:Skill.ALL) {
            int i=k.ordinal();
            if(tab==1 && x>=93+(i%3)*221 && x<307+(i%3)*221 && y>=220+(i/3)*129 && y<341+(i/3)*129) return k.node();
            if(tab==2 && x>=411 && x<753 && y>=222+i*42 && y<262+i*42) return k.node();
        }
        return null;
    }
    void edge(Optics o,Node n,Node parent) {
        boolean lit=n.has(tree.nodes()),focus=n==selected || parent==selected;
        double[] line={x(n),y(n),x(parent),y(parent)};
        if(lit || focus) o.line(0x3353b7ff,5,line);
        o.line(focus?WHITE:lit?BLUE:LINE,focus?2.2:1.3,line);
    }
    void graph(Optics o,Node hot) {
        var clip=o.g.getClip();o.g.clipRect(78,185,713,430);
        o.glow(405,410,385,0x350682ff);
        for(int x=95;x<784;x+=18) for(int y=193;y<610;y+=18) o.rect(x,y,1.25,1.25,0x4769c3ff);
        for(int j=0;j<5;j++) {
            int center=(int)Math.round(432+panX+(j*2-4)*72*zoom);
            o.arc(center,(int)(399+panY),61*zoom,0,360,1,0x23449dd7);
        }
        for(Node n:Node.ALL) {
            if(n.parent!=null) edge(o,n,n.parent);
            if(n.other!=null) edge(o,n,n.other);
        }
        for(Node n:Node.ALL) {
            int x=x(n),y=y(n);
            boolean skill=n.skill!=null,known=n.has(tree.nodes()),focus=n==selected || n==hot;
            int c=focus?WHITE:known?ICE:available(n)?0xffffd490:0xff739abb;
            double r=(skill?21:n==Node.ORIGIN?15:11)*Math.sqrt(zoom);
            if(known || focus) o.glow(x,y,r*2.1,focus?0xaa36baff:0x552a98ee);
            if(skill) {
                o.fill(focus?WHITE:0xff0a2138,x-r,y,x-r*.5,y-r*.866,x+r*.5,y-r*.866,x+r,y,x+r*.5,y+r*.866,x-r*.5,y+r*.866);
                o.line(c,1.6,x-r,y,x-r*.5,y-r*.866,x+r*.5,y-r*.866,x+r,y,x+r*.5,y+r*.866,x-r*.5,y+r*.866,x-r,y);
                o.icon(x,y,n.skill,focus?DARK:c,r/26);
                String label=n==Node.STRIKE && tree.nova()?"Wave":n.skill.shortName;
                float w=o.width(label,MEDIUM,13);
                o.rect(x-w/2-3,y+r-2,w+6,16,0xef041527);
                o.mid(label,x,(int)(y+r+10),MEDIUM,13,known?WHITE:MUTED);
            } else {
                o.arc(x,y,r*.5,0,360,r+.2,DARK);
                o.arc(x,y,r,0,360,1.6,c);
                if(n==Node.NOVA || n==Node.SIEGE || n==Node.SAND) o.arc(x,y,r+3,0,360,1,0xffedc481);
                String symbol=switch(n) {
                    case CAPACITY,RESERVE -> "+";
                    case SURGE,OUTPUT -> "↑";
                    case NOVA -> "";
                    case ORIGIN -> "E";
                    case SAND -> "Fe";
                    case SIEGE -> "M";
                    case TEMPO,RESTART -> "»";
                    case EARTH,COOL -> "−";
                    default -> "";
                };
                if(n==Node.NOVA) {
                    o.arc(x,y,2,0,360,2,c);
                    for(int a=0;a<360;a+=90) o.arc(x,y,r*.64,a+10,68,1.6,c);
                } else if(!symbol.isEmpty()) o.mid(symbol,x,y+5,MEDIUM,14,c);
                else {
                    double d=r*.46;
                    o.fill(known?c:LINE,x,y-d,x+d,y,x,y+d,x-d,y);
                }
            }
            if(focus) for(int i=0;i<4;i++) o.arc(x,y,r+5,12+i*90,42,2,WHITE);
        }
        o.g.setClip(clip);
        if(hot!=null) {
            int w=(int)o.width(hot.title,MEDIUM,14)+26;
            int x=Math.clamp(x(hot)-w/2,81,784-w), y=y(hot)>249?y(hot)-59:y(hot)+39;
            o.rect(x,y,w,26,0xfa041323);o.rect(x,y,w,1,ICE);
            o.mid(hot.title,x+w/2,y+18,MEDIUM,14,WHITE);
        }
    }
    private void loadout(Optics o,Node hot) {
        for(Skill k:Skill.ALL) {
            int i=k.ordinal(),x=93+(i%3)*221,y=220+(i/3)*129;
            boolean active=k.node()==selected;
            int c=active?DARK:knows(k)?WHITE:MUTED;
            o.wash(x,y,214,121,active?WHITE:k.node()==hot?0xbb196ba2:0x80306085,active?ICE:0x65235471);
            o.icon(x+31,y+34,k,active?DARK:ICE,.96);
            o.right(bind(k),x+198,y+36,MEDIUM,Math.min(14,1860f/o.width(bind(k),MEDIUM,14)),c);
            String name=k==Skill.BODY?"Bioelectricity":k==Skill.STRIKE && tree.nova()?"Shockwave":k.title;
            o.text(name,x+16,y+78,TITLE,Math.min(20,3600f/o.width(name,TITLE,20)),c);
            o.text(knows(k)?"ACTIVE":"LOCKED",x+16,y+103,MEDIUM,13,c);
        }
    }
    private void developer(Optics o,Node hot) {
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
            boolean active=k.node()==selected;
            o.rect(411,y,342,39,active?ICE:hot==k.node()?0x983185ba:0x7025537e);
            o.icon(434,y+19,k,active?DARK:ICE,.63);
            o.text(k==Skill.STRIKE && tree.nova()?"Shockwave":k.title,458,y+25,MEDIUM,15,active?DARK:WHITE);
            String state=knows(k)?"Ready":available(k.node())?k.tier+" charge":"Locked";
            o.right(state,741,y+24,MEDIUM,13,active?DARK:ICE);
        }
    }
    private void left(Optics o,Node hot) {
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
        o.text(tab==0?"Electromaster":tab==1?"Active powers":"Ability Developer",100,157,TITLE,34,WHITE);
        o.right(tree.creative()?"CREATIVE   /   ALL NODES":"LV 0"+Node.level(tree.nodes())+"    /    "+points()+" POINTS    /    "+tree.xp()+" XP",760,153,MEDIUM,15,ICE);
        o.rect(99,176,663,1,LINE);
        switch(tab) {
            case 1 -> loadout(o,hot);
            case 2 -> developer(o,hot);
            default -> graph(o,hot);
        }
        o.rect(77,633,715,43,0xdb082037);
        o.text(tab==2?"Select a skill to develop.":tab==1?"All learned powers are active. Rebind in Controls.":
            "Drag to pan    /    Scroll to zoom    /    Right-click to reset",100,660,MEDIUM,14,MUTED);
        o.right(compact?"HUD   MINI":"HUD   FULL",657,660,MEDIUM,14,ICE);
        o.right(reduced?"FX   LOW":"FX   FULL",763,660,MEDIUM,14,ICE);
        o.rule(77,677,715);
    }
    private void meter(Optics o,int x,int y,String name,String value) {
        o.text(name,x,y,BODY,15,MUTED);o.right(value,x+158,y,MEDIUM,16,WHITE);
    }
    boolean study() {
        return selected.skill!=null && tree.energy()>=0 && (tree.creative() ||
            (available(selected) && (tree.infinite() || tree.energy()>=selected.skill.tier)));
    }
    String parentName() {
        return selected.parent==null?"":selected.parent.title+(selected.other!=null?" or "+selected.other.title:"");
    }
    private void right(Optics o,boolean over) {
        Skill k=selected.skill;
        boolean owned=selected.has(tree.nodes());
        boolean alt=selected==Node.NOVA && owned;
        long bits=tree.nodes();
        o.wash(0,42,416,54,0xc410416a,0xc0061c39);
        o.text(tree.energy()>=0?"DEVELOPER    /    "+tree.energy()+" CHARGE":"CANALPA     /     "+(tree.infinite()?"INF":cp+" CP"),33,75,MEDIUM,17,ICE);
        o.line(WHITE,2,376,60,394,78);o.line(WHITE,2,376,78,394,60);
        o.rule(0,41,416);o.rule(0,97,416);
        o.wash(0,110,404,515,0xdd06182e,0xe70b2841);
        o.glow(320,165,178,0x47388dff);
        o.icon(341,172,k==null?Skill.ARC:k,0x3372d9ff,2.92);
        o.rect(0,110,3,515,BLUE);
        String kind=k!=null?"TIER 0"+k.tier:selected==Node.NOVA?"ALTERNATE":Math.abs(selected.y)<1?"GLOBAL":"PASSIVE";
        o.text(kind+"     /     "+(owned?"LEARNED":available(selected)?"AVAILABLE":"LOCKED"),32,148,MEDIUM,14,ICE);
        String title=k==Skill.STRIKE && tree.nova()?"Shockwave":selected.title;
        o.text(title,32,192,TITLE,Math.min(32,10400f/o.width(title,TITLE,32)),WHITE);
        String desc=k==Skill.STRIKE && tree.nova()?"Press "+bind(k)+" to release a 360° shockwave. Disable Pulse Inversion to restore Thunder Bolt.":
            selected==Node.SIEGE?"Lift solid metal with "+bind(Skill.MOVE)+". Hold "+bind(Skill.RAIL)+" for one second, then release. Consumes metal to tunnel through terrain. Never accepts stone or dirt.":
            k==Skill.RAIL && Node.SIEGE.has(bits)?"Toss a coin with right-click or "+bind(k)+" and tap "+bind(k)+" at FIRE. For Mass Driver lift metal with "+bind(Skill.MOVE)+", hold "+bind(k)+" for one second and release.":
            k==null?selected.description:k.description.formatted(bind(k));
        o.wrap(desc,32,225,341,16,WHITE);
        o.rect(32,312,340,1,LINE);
        if(k==Skill.ARC || k==Skill.MOVE) {
            boolean arc=k==Skill.ARC;
            var a=new Discharge.Setting(output,bits,cp);
            int cap=Node.capacity(bits);
            o.text(arc?"DISCHARGE POWER":"BLOCK LIMIT",32,350,MEDIUM,15,ICE);
            o.right(arc?output+"%":limit+" / "+cap,372,351,TITLE,24,WHITE);
            double handle=42+326*(arc?output*.01:(limit-1d)/Math.max(1,cap-1));
            for(int i=0;i<=20;i++) o.rect(42+i*16.3,386,1,i%5==0?8:4,LINE);
            o.rect(42,372,326,4,LINE);o.rect(42,372,handle-42,4,ICE);
            o.glow(handle,374,27,0x896ccfff);o.arc(handle,374,7,0,360,4,WHITE);o.arc(handle,374,3,0,360,6,BLUE);
            if(arc) {
                meter(o,32,433,"Cost",Node.cost(bits,a.cost())+" CP");meter(o,214,433,"Damage",""+a.damage());
                meter(o,32,469,"Range",a.range()+" m");meter(o,214,469,"Spread",a.chance()+"%");
                meter(o,32,505,"Jump radius",a.spread()+" m");meter(o,214,505,"Max jumps",""+a.jumps());
            } else {
                meter(o,32,432,"Metal",Node.cost(bits,140+45*(limit-1))+" CP");
                meter(o,214,432,"Earth",Node.SAND.has(bits)?Node.cost(bits,190+45*(limit-1))+" CP":"Locked");
                o.wrap(cap==1?"Unlock Twin Poles to raise the lift limit.":cap==2?"Salvo raises your maximum to four blocks.":
                    "Lift adjacent metal, ore or earth blocks. Release a volley with "+bind(k)+".",32,467,338,15,WHITE);
            }
        } else {
            if(k!=null) {
                meter(o,32,349,"Cost",Node.cost(bits,k.cost)+" CP");
                meter(o,214,349,"Recovery",String.format(java.util.Locale.ROOT,"%.1f s",Node.cooldown(bits,k.cooldown)/20f));
                o.text("KEYBIND",32,394,MEDIUM,14,ICE);
                o.right(fitted(bind(k),24),372,394,MEDIUM,16,WHITE);
            } else {
                meter(o,32,349,"Max CP",""+Node.cp(bits));meter(o,214,349,"Damage",Math.round(Node.damage(bits,cp,100))+"%");
                o.text("CLASS EXPERIENCE",32,394,MEDIUM,14,ICE);o.right(tree.xp()+" / "+Node.MAX_XP,372,394,MEDIUM,15,WHITE);
            }
            o.text("PATH",32,446,MEDIUM,14,ICE);
            o.wrap(selected.parent==null?"Start here":parentName(),32,474,336,16,WHITE);
        }
        o.rect(32,533,340,1,LINE);
        o.text(owned?"CLASS XP":selected.reachable(bits)?"UNLOCK COST":"NEEDS",32,570,MEDIUM,14,ICE);
        String cost=owned?tree.xp()+" / "+Node.MAX_XP:!selected.reachable(bits)?parentName():"1 point"+(k!=null?"  +  "+k.tier+" charge":"");
        o.right(cost,372,570,MEDIUM,Math.min(16,3330f/o.width(cost,MEDIUM,16)),WHITE);
        o.rect(32,588,340,5,LINE);
        o.rect(32,588,340d*tree.xp()/Node.MAX_XP,5,ICE);
        boolean enabled=tree.study()<0 && (alt || study() || available(selected));
        o.wash(0,633,404,43,enabled?(over?WHITE:ICE):0xed123857,enabled?0xff51b5f8:0xde0e304f);
        String action=tree.study()>=0?"DEVELOPING   "+(int)(100-100d*tree.remaining()/Node.ALL[tree.study()].skill.duration())+"%":
            alt?(tree.nova()?"DISABLE SHOCKWAVE":"ENABLE SHOCKWAVE"):study()?tree.creative()?"CALIBRATE":"LEARN SKILL":
            owned?k==null?"ACTIVE":"ACTIVE   /   "+fitted(bind(k),20):!selected.reachable(bits)?"SHOW PATH":points()==0?"EARN CLASS XP":
            k==null?"UNLOCK PASSIVE":tree.energy()<0?"OPEN A DEVELOPER":"ADD REDSTONE DUST";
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
        Node hot=hover(ux(mx),uy(my));
        boolean over=ux(mx)>=800 && ux(mx)<=1204 && uy(my)>=633 && uy(my)<=676;
        int common=Objects.hash(tree.nodes(),tree.xp(),tree.nova(),tree.infinite(),skills.stream().map(FieldClient::label).toList(),tree.energy(),tree.creative(),selected);
        g.fillGradient(0,0,width,height,0x50022240,0x6e031123);
        board.show(g,x,y,scale,Objects.hash(common,hot,tab,compact,reduced,zoom,panX,panY),o -> left(o,hot));
        panel.show(g,x+800*scale,y,scale,Objects.hash(common,output,limit,cp,over,tree.study(),tree.remaining()),o -> right(o,over));
    }

    void slider(double x) {
        double v=Math.clamp((x-842)/326,0,1);
        if(selected==Node.ARC) output=(int)Math.round(v*100);
        else limit=1+(int)Math.round(v*(Node.capacity(tree.nodes())-1));
    }
    void apply() {
        if(selected==Node.ARC) send.accept(new Protocol.Action(Protocol.POWER+output));
        else send.accept(new Protocol.Action(Protocol.LIMIT+limit));
        dragging=false;
    }
    void execute() {
        if(tree.study()>=0) return;
        if(selected==Node.NOVA && selected.has(tree.nodes())) send.accept(new Protocol.Action(Protocol.INVERT));
        else if(study() || (selected.skill==null && available(selected)))
            send.accept(new Protocol.Action(Protocol.LEARN+selected.ordinal()));
        else if(!selected.has(tree.nodes())) {
            if(!selected.reachable(tree.nodes())) {tab=0;selected=selected.parent;resetView();}
            else if(selected.skill!=null) tab=2;
        }
    }
    void resetView() {panX=panY=0;zoom=1;}
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy) {
        if(tab!=0 || ux(x)>795) return false;
        double old=zoom;
        zoom=Math.clamp(zoom+sy*.16,1,2.35);
        panX=(ux(x)-432)*(1-zoom/old)+panX*zoom/old;
        panY=(uy(y)-399)*(1-zoom/old)+panY*zoom/old;
        clampView();return true;
    }
    void clampView() {
        double a=(zoom-1)*324,b=(zoom-1)*214;
        panX=Math.clamp(panX,-a,a);panY=Math.clamp(panY,-b,b);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button==1) {resetView();return true;}
        if(button!=0) return false;
        double mx=ux(x),my=uy(y);Node n=hover(mx,my);
        if(n!=null) selected=n;
        else if(my>=42 && my<97 && mx>=64 && mx<800) tab=Math.max(0,(int)((mx-128)/224));
        else if(my>=42 && my<97 && mx>1152 && mx<1216) onClose();
        else if((selected==Node.ARC || selected==Node.MOVE) && mx>=826 && mx<=1184 && my>=355 && my<=398) {
            dragging=true; slider(mx);
        } else if(my>=633 && my<677) {
            if(mx>=800 && mx<=1204) execute();
            else if(mx>=550 && mx<=675) compact=!compact;
            else if(mx>675 && mx<792) reduced=!reduced;
        } else if(tab==0 && mx<790) {panning=true;grabX=mx-panX;grabY=my-panY;}
        else return false;
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy) {
        if(panning) {panX=ux(x)-grabX;panY=uy(y)-grabY;clampView();return true;}
        if(!dragging) return false;
        slider(ux(x));return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        panning=false;
        if(!dragging) return false;
        slider(ux(x));apply();return true;
    }
    @Override public void onClose() {if(dragging) apply();super.onClose();}
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(guide.matches(key,scan)) {onClose();return true;}
        if(key==264 || key==265) {
            int i=selected.skill==null?0:selected.skill.ordinal();
            selected=Node.skills[(i+(key==264?1:8))%9];return true;
        }
        if((key==262 || key==263) && (selected==Node.ARC || selected==Node.MOVE)) {
            if(selected==Node.ARC) output=Math.clamp(output+(key==262?5:-5),0,100);
            else limit=Math.clamp(limit+(key==262?1:-1),1,Node.capacity(tree.nodes()));
            apply();return true;
        }
        if(key==257) {execute();return true;}
        return super.keyPressed(key,scan,mods);
    }
    static void overlay(GuiGraphics g) {Sight.render(g);}
}
