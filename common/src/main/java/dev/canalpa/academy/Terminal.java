package dev.canalpa.academy;

import java.util.*;
import java.awt.geom.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Optics.*;

/** Overdrive. Draw in device pixels and keep all pointer geometry in the same 1280x720 space. */
final class Terminal extends Screen {
    static final Layer board=new Layer("network",1280,720),small=new Layer("quick",373,347);
    boolean quick,dragging,panning;
    int tab=tree.energy()>=0?1:0;
    Node selected=Node.ARC;
    double zoom=1,panX,panY;
    int held=-1,preview;
    static final Node[] quickTabs={Node.ARC,Node.MOVE,Node.STORM,Node.BODY};
    Terminal(){this(false);}
    Terminal(boolean q){
        super(Component.literal("Ability Developer"));
        quick=q && tree.discipline()==1;
        if(quick)selected=last.node();
    }
    @Override public boolean isPauseScreen(){return false;}
    // Reuse the two texture IDs across screens. Iris can still reference the last GUI sampler.
    @Override public void removed(){if(held>=0)apply();}
    static double pixelScale(){return Math.min(3,Math.min(mc.getWindow().getWidth()/1280d,mc.getWindow().getHeight()/720d));}
    static void overlay(GuiGraphics g){Sight.render(g);}
    int id(){return tree.discipline();}
    int points(){return id()==0?0:Node.points(tree.nodes(),tree.xp());}
    String title(Node n){return Discipline.title(id(),n);}
    String description(Node n){
        return id()==1 && n.skill!=null?n.description.replace("%s",bind(n.skill)):Discipline.details(id(),n);
    }
    boolean known(Node n){return n.has(tree.nodes());}
    boolean alt(){return id()==1 && known(selected) && (selected==Node.NOVA || selected==Node.ROAM);}
    boolean available(){return id()>0 && tree.study()<0 && !tree.infinite() && selected.reachable(tree.nodes(),id()) && points()>0 && (selected.skill==null || tree.energy()>=1000*selected.skill.tier);}
    String action(){
        if(id()==0)return "NO CLASS ASSIGNED";
        if(tree.study()>=0)return "LEARNING   /   "+(tree.remaining()+19)/20+" s";
        if(alt())return (selected==Node.ROAM?tree.follow():tree.nova())?"DISABLE ALTERNATE":"ENABLE ALTERNATE";
        if(known(selected))return controls().isEmpty()?"LEARNED":"QUICK TUNE     /     "+label(tune);
        if(!selected.reachable(tree.nodes(),id()))return "REQUIRES   "+title(selected.gate(id())).toUpperCase(Locale.ROOT);
        if(points()==0)return "EARN "+(30-tree.xp()%30)+" XP FOR A POINT";
        if(selected.skill==null)return "UNLOCK     /     1 POINT";
        if(tree.energy()<0)return "CONNECT TO A DEVELOPER";
        return (available()?"LEARN    /    1 POINT    /    ":"NEEDS    ")+selected.skill.tier+",000 RF";
    }
    void execute(){
        if(alt())send.accept(new Protocol.Action(selected==Node.ROAM?Protocol.FOLLOW:Protocol.INVERT));
        else if(available())send.accept(new Protocol.Action(Protocol.LEARN+selected.ordinal()));
        else if(known(selected) && !controls().isEmpty()){quick=true; last=selected.skill;}
    }
    record Slider(String name,int value,int min,int max,int base,String unit){}
    List<Slider> controls(){
        List<Slider> list=new ArrayList<>();
        if(id()!=1 || !known(selected))return list;
        if(selected==Node.ARC)list.add(new Slider("Power",tree.output(),0,100,Protocol.POWER,"%"));
        if(selected==Node.MOVE)list.add(new Slider("Block limit",tree.limit(),1,Node.capacity(tree.nodes()),Protocol.LIMIT,""));
        for(Tuning t:Tuning.values()) {
            if(!known(t.gate) || Discipline.root(t.gate)!=selected)continue;
            list.add(new Slider(t.label,t.get(tree.tuning(),tree.nodes()),t.min(),t.limit(tree.nodes()),t.action(0),t.ordinal()<2?" m":"%"));
        }
        return list;
    }
    int nx(Node n){return (int)(420+panX+(n.x-4)*72*zoom);}
    int ny(Node n){return (int)(356+panY+n.y*50*zoom);}
    Node at(double x,double y) {
        if(quick){
            if(y>=38 && y<75 && x>14 && x<354)return quickTabs[(int)((x-14)/85)];
        } else if(tab==0 && x>=86 && x<754 && y>137 && y<576){
            for(Node n:Node.ALL)if(Math.hypot(x-nx(n),y-ny(n))<(n.skill==null?15:21)*Math.sqrt(zoom))return n;
        } else if(tab==1 && x>=104 && x<=370 && y>=171 && y<603)return Skill.ALL[(int)((y-171)/48)].node();
        return null;
    }
    void graph(Optics o,Node hot){
        var clip=o.g.getClip();o.g.clipRect(88,137,669,440);
        for(int x=103;x<750;x+=16)for(int y=148;y<576;y+=16)o.round(x,y,1.3,1.3,.65,0x4262b3e6);
        o.glow(nx(selected),ny(selected),138,0x304798ff);
        for(Node n:Node.ALL)for(Node parent:new Node[]{n.gate(id()),n.other})if(parent!=null){
            boolean lit=known(n),focus=selected==n || parent==selected;
            int x=nx(n),y=ny(n),px=nx(parent),py=ny(parent);
            o.line(lit?0x2743a6ee:0x1835a9ff,lit?6:3,x,y,px,py);
            o.line(focus?WHITE:lit?ICE:0x915080a5,focus?1.8:1,x,y,px,py);
        }
        for(Node n:Node.ALL){
            int x=nx(n),y=ny(n);boolean major=n.skill!=null,lit=known(n),focus=n==selected || hot==n;
            int c=focus?WHITE:lit?ICE:n.reachable(tree.nodes(),id())?BLUE:0xff547696;
            double r=(major?20:Discipline.root(n)==null?11:8)*Math.sqrt(zoom);
            if(lit || focus)o.glow(x,y,r*2.2,focus?0x9944beff:0x524dbaff);
            int sides=major?6:4;
            double[] polygon=new double[sides*2+2];
            for(int i=0;i<=sides;i++){double t=i*2*Math.PI/sides;polygon[2*i]=x+r*Math.sin(t);polygon[2*i+1]=y-r*Math.cos(t);}
            o.fill(focus?ICE:lit?0xff103f66:0xff061326,polygon);o.line(c,focus?2:1.3,polygon);
            if(major){
                o.icon(x,y,n.skill,focus?DARK:c,r/32);
                String name=id()==1?n.skill.shortName:Discipline.shortName(id(),n.skill);
                int yy=y+(int)(r+13);o.round(x-22,yy-11,44,14,4,0xfa051529);
                o.mid(name,x,yy,MEDIUM,Math.min(11,430f/o.width(name,MEDIUM,11)),lit?WHITE:MUTED);
            }else o.arc(x,y,2,0,360,2,focus?DARK:c);
        }
        o.g.setClip(clip);
        o.text("CLASS XP",110,604,MEDIUM,12,ICE);o.round(182,598,363,4,2,LINE);
        o.round(182,598,363d*tree.xp()/Node.MAX_XP,4,2,ICE);
        o.right(tree.xp()+" / "+Node.MAX_XP,719,604,MEDIUM,13,WHITE);
    }
    void lightning(Optics o,int x,int y,int width,int height){
        var clip=o.g.getClip();o.g.clipRect(x,y,width,height);
        o.glow(x+width*.55,y+height*.45,width*.55,0x663383ed);
        for(int a=10;a<width;a+=12)for(int b=7;b<height;b+=12)o.round(x+a,y+b,1.5,1.5,1,0x55498bcf);
        if(id()>1){
            double cx=x+width*.5,cy=y+height*.5;
            for(int i=0;i<17;i++){
                double r=43+i*9;
                if(id()==2){
                    o.line(i%4==0?ICE:LINE,1.5,x,cy+i*6-46,cx,cy,cx+width/2,cy+i*5-38);
                }else if(id()==3){
                    o.arc(cx,cy,r,26*i,255,i%3==0?2:1,i%3==0?ICE:LINE);
                }else{
                    int side=(i%2==0?1:-1);
                    o.line(i%4==0?ICE:LINE,2,cx+side*(r+58),cy-49,cx+side*r,cy,cx+side*(r+58),cy+49);
                }
            }
            o.g.setClip(clip);return;
        }
        var rng=new Random(19+selected.ordinal());
        for(int j=0;j<2;j++){
            double px=x,py=y+height*.86;
            for(int i=1;i<=42;i++){
                double xx=x+width*i/42d,yy=y+height*(.89-.81*i/42d+.078*Math.sin(i*.54)+.12*(rng.nextDouble()-.5));
                if(j==0){o.line(0x274baeff,11,px,py,xx,yy);o.line(0x7464ceff,4,px,py,xx,yy);}
                o.line(j==0?WHITE:ICE,j==0?1.35:.6,px,py,xx,yy);
                if(i%6==0)o.line(0x9857caff,1,xx,yy,xx-11,yy-13,xx-23,yy-11,xx-29,yy-23);
                px=xx;py=yy;
            }
        }
        o.g.setClip(clip);
    }
    void sliders(Optics o){
        List<Slider> sliders=controls();
        o.round(897,167,279,430,15,0xff0d2944);
        o.text("T U N I N G",917,197,MEDIUM,14,ICE);
        if(sliders.isEmpty()){
            o.icon(1037,315,selected.skill==null?Skill.ARC:selected.skill,ICE,2.4);
            o.mid(!known(selected)?"LOCKED":selected==Node.BODY?"UNLOCK MOTOR CORTEX":"FIXED OUTPUT",1037,412,MEDIUM,15,WHITE);return;
        }
        for(int i=0;i<sliders.size();i++){
            Slider t=sliders.get(i);int x=(int)(907+(i+.5)*258/sliders.size());
            int value=i==held?preview:t.value;
            double f=(double)(value-t.min)/Math.max(1,t.max-t.min),y=494-f*253;
            o.round(x-5,241,10,253,5,DARK);
            for(int m=0;m<=20;m++)o.rect(x+11,241+m*12.65,m%5==0?8:4,1,LINE);
            o.round(x-4,y,8,494-y,4,i%2==0?BLUE:ICE);
            o.glow(x,y,22,0xc54baeff);o.round(x-12,y-4,24,8,4,WHITE);
            o.mid(t.name,x,534,MEDIUM,sliders.size()>3?10:13,MUTED);
            o.mid(value+t.unit,x,570,TITLE,24,ICE);
        }
    }
    void draw(Optics o,Node hot){
        o.round(79,76,1122,556,24,0xdf609fc2);
        o.round(80,77,1120,554,23,0xff061528);
        o.round(81,78,1118,58,22,0xff102f4c);o.rect(81,108,1118,28,0xff102f4c);
        o.line(ICE,1.5,105,77,491,77,502,84,643,84,655,77,1018,77);
        o.line(LINE,1,82,136,1198,136);
        o.fill(ICE,105,118,118,94,127,94,114,118);
        o.fill(WHITE,119,118,130,98,142,118);
        o.text("ABILITY DEVELOPER",154,117,TITLE,31,WHITE);
        for(int i=0;i<2;i++){
            int x=405+i*142;o.round(x,92,136,32,8,tab==i?0xff20537b:0x44061022);
            o.mid(i==0?"SKILL TREE":"ABILITIES",x+68,113,MEDIUM,14,tab==i?WHITE:MUTED);
            if(tab==i)o.round(x+12,134,112,2,1,ICE);
        }
        o.text(points()+"  PTS",768,113,MEDIUM,15,ICE);
        o.right(tree.energy()<0?"OFFLINE":String.format(Locale.ROOT,"%,d RF",tree.energy()),1115,114,MEDIUM,16,ICE);
        o.round(1145,91,34,34,10,0xff193e60);o.mid("×",1162,115,BODY,23,WHITE);
        if(id()==0){
            o.mid("NO CLASS ASSIGNED",640,340,TITLE,41,WHITE);
            o.mid("An operator can assign a class with /academycraft class",640,380,BODY,17,ICE);return;
        }
        int x=tab==0?796:409,right=tab==0?1157:863,w=right-x;
        if(tab==0){
            graph(o,hot);o.round(766,152,418,460,16,0xff0c2540);
        }else{
            o.line(LINE,1,381,137,381,630);
            for(Skill k:Skill.ALL){
                int y=171+48*k.ordinal();boolean picked=selected==k.node();
                int c=picked?DARK:known(k.node())?WHITE:MUTED;
                o.round(102,y,260,42,9,picked?ICE:hot==k.node()?0xff23435c:0xff10243b);
                o.icon(123,y+20,k,c,.56);
                String name=title(k.node());o.text(name,145,y+26,MEDIUM,Math.min(15,2480f/o.width(name,MEDIUM,15)),c);
                String key=bind(k);o.right(key,348,y+26,MEDIUM,Math.min(13,375f/o.width(key,MEDIUM,13)),c);
            }
            sliders(o);
        }
        lightning(o,x,171,w,143);
        var root=Discipline.root(selected);
        o.glow(x+w*.51,240,68,0xff056dcd);
        o.icon(x+w/2,240,root==null?Skill.ARC:root.skill,WHITE,2.25);
        String rank=Discipline.names[id()].toUpperCase(Locale.ROOT)+"   /   LV 0"+Node.level(tree.nodes());
        o.text(rank,x,342,MEDIUM,13,ICE);
        if(selected.skill!=null)o.right(bind(selected.skill),right,342,MEDIUM,13,WHITE);
        String name=title(selected).toUpperCase(Locale.ROOT);
        o.text(name,x,393,TITLE,Math.min(41,40f*w/o.width(name,TITLE,41)),WHITE);
        o.wrap(description(selected),x,424,w,15,MUTED);
        if(selected.skill!=null){
            Skill k=selected.skill;
            int cost=id()==1 && k==Skill.ARC?new Discharge.Setting(tree.output()).cost():k.cost;
            String stats=Node.cost(tree.nodes(),cost)+" CP    /    TIER 0"+k.tier;
            if(id()==1 && k==Skill.ARC){
                var arc=new Discharge.Setting(tree.output(),tree.nodes(),cp);
                stats=Node.cost(tree.nodes(),cost)+" CP    /    "+arc.damage()+" DMG    /    "+arc.range()+" m    /    WATER "+(6+tree.output()*14/100)+" m";
            }
            o.text(stats,x,523,MEDIUM,14,ICE);
        }
        boolean can=alt() || available() || !controls().isEmpty();
        o.round(x,548,w,46,10,can?ICE:0xff1b3d58);
        String call=action();o.mid(call,x+w/2,577,MEDIUM,Math.min(16,(w-24)*16f/o.width(call,MEDIUM,16)),can?DARK:WHITE);
        if(tree.study()>=0)o.round(x,600,w*(1-tree.remaining()/(double)Node.ALL[tree.study()].skill.duration()),3,2,ICE);
    }

    void quickPanel(Optics o) {
        int height=112+46*Math.max(2,controls().size());
        o.round(0,0,369,height,17,0xc950bdf9);o.round(1,1,367,height-2,16,0xfa061629);
        o.text("QUICK TUNE",18,28,TITLE,23,WHITE);o.right(label(tune)+"   ×",348,28,MEDIUM,14,ICE);
        for(int i=0;i<4;i++){
            Node n=quickTabs[i];o.round(15+i*85,41,81,31,6,n==selected?ICE:0xff113353);
            o.mid(n.skill.shortName,55+i*85,62,MEDIUM,14,n==selected?DARK:known(n)?WHITE:MUTED);
        }
        List<Slider> list=controls();
        if(list.isEmpty())o.mid(known(selected)?"Unlock Motor cortex in the skill tree":"Learn "+title(selected)+" first",184,152,BODY,15,MUTED);
        for(int i=0;i<list.size();i++){
            Slider t=list.get(i);int y=110+i*46,value=held==i?preview:t.value;
            double f=(double)(value-t.min)/Math.max(1,t.max-t.min);
            o.text(t.name,22,y-6,MEDIUM,14,WHITE);o.right(value+t.unit,345,y-6,TITLE,19,ICE);
            o.round(22,y+6,323,4,2,LINE);o.round(22,y+6,323*f,4,2,BLUE);
            o.glow(22+323*f,y+8,14,0xcc16afff);o.round(19+323*f,y,6,16,3,WHITE);
        }
        o.text("SCROLL TO ADJUST   /   "+label(guide)+"   SKILL TREE",22,height-16,MEDIUM,11,ICE);
    }
    double left(){return quick?20*pixelScale():mc.getWindow().getWidth()*.5-640*pixelScale();}
    double top(){return quick?188*pixelScale():mc.getWindow().getHeight()*.5-360*pixelScale();}
    double ux(double x){return (x/width*mc.getWindow().getWidth()-left())/pixelScale();}
    double uy(double y){return (y/height*mc.getWindow().getHeight()-top())/pixelScale();}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        Node hot=at(ux(mx),uy(my));
        int key=Objects.hash(tree,selected,held,preview,hot,tab,panX,panY,zoom,skills.stream().map(FieldClient::label).toList());
        if(quick)small.show(g,left(),top(),pixelScale(),key,this::quickPanel);
        else {
            g.fillGradient(0,0,width,height,0x57002138,0x93042136);
            board.show(g,left(),top(),pixelScale(),key,o->draw(o,hot));
        }
    }
    int sliderIndex(double x,double y){
        int count=controls().size();if(count==0)return -1;
        if(quick)return x>12 && x<355 && y>=87 && y<87+46*count?(int)((y-87)/46):-1;
        return tab==1 && x>=907 && x<1165 && y>218 && y<517?(int)((x-907)*count/258):-1;
    }
    void update(double x,double y){
        var list=controls();if(held<0 || held>=list.size())return;
        var t=list.get(held);double f=Math.clamp(quick?(x-22)/323:(494-y)/253,0,1);
        preview=t.min+(int)Math.round(f*(t.max-t.min));
    }
    void apply(){
        var list=controls();
        if(held>=0 && held<list.size())send.accept(new Protocol.Action(list.get(held).base+preview));
        held=-1;
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        double a=ux(x),c=uy(y);if(b==1 && tab==0 && !quick){zoom=1;panX=panY=0;return true;}if(b!=0)return false;
        if(quick?a>309 && c<38:c>87 && c<130 && a>1139 && a<1191){onClose();return true;}
        if(id()==0)return true;
        if(!quick && c>=89 && c<=130 && a>=405 && a<689){
            tab=(int)((a-405)/142);if(tab==1 && selected.skill==null)selected=Discipline.root(selected)==null?Node.ARC:Discipline.root(selected);return true;
        }
        Node hit=at(a,c);if(hit!=null){selected=hit;if(id()==1 && Arrays.asList(quickTabs).contains(hit))last=hit.skill;return true;}
        held=sliderIndex(a,c);if(held>=0){update(a,c);return true;}
        if(!quick && c>=548 && c<=594 && (tab==0?a>=796 && a<=1157:a>=409 && a<=863)){execute();return true;}
        panning=!quick && tab==0 && a>85 && a<755 && c>137 && c<576;return panning;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(held>=0)update(ux(x),uy(y));
        else if(panning){panX+=ux(dx)-ux(0);panY+=uy(dy)-uy(0);clamp();}
        return true;
    }
    void clamp(){panX=Math.clamp(panX,-300*(zoom-1),300*(zoom-1));panY=Math.clamp(panY,-199*(zoom-1),199*(zoom-1));}
    @Override public boolean mouseReleased(double x,double y,int b){apply();panning=false;return true;}
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){
        int i=sliderIndex(ux(x),uy(y));
        if(i>=0){
            Slider t=controls().get(i);int v=Math.clamp(t.value+(int)Math.signum(sy)*(t.max==100?5:1),t.min,t.max);
            send.accept(new Protocol.Action(t.base+v));
        }else if(!quick && tab==0){zoom=Math.clamp(zoom+sy*.13,1,2.4);clamp();}
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(tune.matches(key,scan) && id()==1){
            if(quick)onClose();else{quick=true;selected=last.node();}return true;
        }
        if(guide.matches(key,scan)){
            if(quick){quick=false;tab=0;}else onClose();return true;
        }
        if(key==67){compact=!compact;return true;}
        if(key==70){reduced=!reduced;return true;}
        return super.keyPressed(key,scan,mods);
    }
}
