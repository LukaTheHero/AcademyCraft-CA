package dev.canalpa.academy;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Optics.*;

/** Client-only view. Server-side permissions, range and stored RF are authoritative. */
final class AppsScreen extends Screen {
    static final Layer panel=new Layer("apps",624,402);
    Protocol.Pulse pulse;
    int readings;
    boolean former,ports;
    final int mask;
    int page;
    final List<String> rows=new ArrayList<>();
    String title,info="";
    AppsScreen(Protocol.Pulse msg){
        super(Component.literal("Academy Terminal"));
        pulse=msg;mask=msg.data();
        show(msg.kind()==Protocol.INSPECT?5:mask==0?1:0);
    }
    void update(Protocol.Pulse next){
        if(page==5 && pulse.from().equals(next.from()) && !pulse.equals(next)){pulse=next;show(5);}
    }
    @Override public void tick(){
        if(page==5){
            if(mc.player==null || mc.player.distanceToSqr(pulse.from())>64 || mc.level.getBlockState(BlockPos.containing(pulse.from())).isAir()){onClose();return;}
            if(++readings%10==0)send.accept(new Protocol.Action(Protocol.READ_GAUGES));
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    void show(int index){
        page=index;rows.clear();
        switch(index){
            case 0->{
                title="Academy Terminal";
                info="Applications   /   "+label(terminal);
                rows.addAll(List.of("Field guide","Skill tree","Frequency transmitter","Media player","Settings","About"));
            }
            case 1->{
                title="Field guide";
                info="Induction and training";
                rows.addAll(List.of("Power a Developer with RF or redstone. Choose Awaken.",
                    "Carry one Induction Factor to pick your class. Otherwise it is random.",
                    "Find factors in dungeon, temple, mineshaft and library chests.",
                    "Using abilities earns class XP. Every 30 XP grants one point.",
                    "Visit a Developer for lessons and level-ups. Use "+label(tune)+" to tune skills.",
                    "At LV 3, hold a Magnetic Coil at an Advanced Developer with a new factor."));
            }
            case 2->{
                title="Settings";info="Display";rows.add("Compact HUD");rows.add("Reduced effects");
            }
            case 3->{
                title="Media player";info="Field recordings   /   Sound effects";
                rows.addAll(List.of("Arc discharge","Corona","Thunder","Railgun","Coin toss","Gravitational lift"));
            }
            case 4->{
                title="AcademyCraft";info="Canalpa Edition   /   NeoForge 1.21.1";
                rows.addAll(List.of("An independent continuation of AcademyCraft.",
                    "In memory of the original creator and with thanks to the contributors.",
                    "Free software   /   GPL v3"));
            }
            default->{
                var state=mc.level.getBlockState(BlockPos.containing(pulse.from()));
                title=state.getBlock().getName().getString();
                String name=state.getBlock() instanceof Grid.Machine m?m.name:"";
                info=String.format(Locale.ROOT,"%,d  /  %,d RF",(int)pulse.to().x,(int)pulse.to().y);
                former=name.equals("metal_former");ports=former || name.equals("imag_fusor") || name.equals("cat_engine") || name.equals("phase_gen");
                int mode=(pulse.data()>>4)&3,elapsed=(pulse.data()>>6)&127,liquid=(int)pulse.to().z/10000;
                if(ports)info+="     /     In "+((pulse.data()>>13)&127)+"     /     Out "+((pulse.data()>>20)&127);
                switch(name){
                    case "cat_engine","phase_gen"->{
                        rows.add(name.equals("cat_engine")?"Fuel with coal or charcoal.":"Fuel with phase matter or a filled Matter Unit.");
                        rows.add("Fuel remaining   /   "+((int)pulse.to().z%10000)+" cycles");
                        if(name.equals("phase_gen"))rows.add(liquid+" / 16000 mB");
                    }
                    case "metal_former"->{
                        rows.add("Mode   /   "+List.of("Plate","Incise","Etch","Refine").get(mode)+"     •     "+(elapsed*100/60)+"%");
                        switch(mode){
                            case 0->rows.addAll(List.of("Iron or constraint ingot    /    Matching plate","Copper ingot    /    Magnetic coil","2 reinforced plates    /    3 Railgun Coins"));
                            case 1->rows.addAll(List.of("Reinforced plate or rail    /    6 or 2 needles","Silicon ingot    /    2 wafers","Wafer    /    4 silicon pieces"));
                            case 2->rows.addAll(List.of("Wafer    /    Silbarn","Data chip    /    Calculation chip"));
                            case 3->rows.addAll(List.of("Imaginary silicon ore    /    4 ingots","Constraint metal    /    2 ingots","Resonance or crystal ore    /    3 or 4 crystals"));
                        }
                    }
                    case "imag_fusor"->rows.addAll(List.of("Phase liquid   /   "+liquid+" of 16,000 mB    •    "+elapsed+" ticks",
                        "Silicon piece    /    Silicon ingot        •        Iron    /    Constraint ingot",
                        "Low crystal + 3,000 mB    /    Normal crystal","Normal crystal + 8,000 mB    /    Pure crystal"));
                    case "ability_interferer"->rows.add("Apply a redstone signal to disrupt abilities within 12 blocks.");
                    case "solar_gen"->rows.add("Requires a clear view of the sky in daylight.");
                    case "windgen_main","windgen_base"->rows.add("Place the rotor above a pillar on a turbine base in open sky.");
                    default->{
                        rows.add("Wireless receivers   /   "+(pulse.data()&15));
                        rows.add("Use the Frequency Transmitter on a source, then on its receiver.");
                        rows.add("Sneak while linking to clear the source's connections.");
                    }
                }
                if(ports)rows.add("Collect input and output");
            }
        }
    }
    boolean locked(int row){return page==0 && row>0 && row<4 && (mask&(1<<row))==0;}
    void paint(Optics o,int hot){
        o.round(1,1,620,398,19,0x995787aa);o.round(2,2,618,396,18,0xf5061427);
        o.text(title.toUpperCase(Locale.ROOT),29,54,TITLE,32,WHITE);
        o.right(page!=0 && mask!=0 && page!=5?"BACK":"CLOSE",590,49,MEDIUM,14,ICE);
        o.text(info,30,82,MEDIUM,15,ICE);
        o.round(30,94,560,3,1,LINE);
        if(page==5)o.round(30,94,560*pulse.to().x/Math.max(1,pulse.to().y),3,1,ICE);
        for(int i=0;i<rows.size();i++){
            int y=113+i*44;
            boolean active=page==0 || page==2 || page==3 || page==5 && (former && i==0 || ports && i==rows.size()-1);
            o.round(26,y,568,38,8,active && hot==i && !locked(i)?0xff1c4e78:0x90203953);
            String line=rows.get(i);
            o.text(line,39,y+25,BODY,Math.min(15,8060f/o.width(line,BODY,15)),locked(i)?MUTED:WHITE);
            if(locked(i))o.right("INSTALL APP",578,y+25,MEDIUM,13,MUTED);
            else if(page==2)o.right((i==0?compact:reduced)?"ON":"OFF",578,y+25,MEDIUM,14,ICE);
            else if(active)o.right("›",578,y+25,MEDIUM,22,ICE);
        }
    }
    double scale(){return Terminal.pixelScale();}
    double px(double x){return (x/width-.5)*mc.getWindow().getWidth()/scale()+312;}
    double py(double y){return (y/height-.5)*mc.getWindow().getHeight()/scale()+201;}
    int row(double x,double y){return px(x)>26 && px(x)<594 && py(y)>=113?(int)((py(y)-113)/44):-1;}
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        int hot=row(x,y);
        panel.show(g,mc.getWindow().getWidth()*.5-312*scale(),mc.getWindow().getHeight()*.5-201*scale(),scale(),
            Objects.hash(pulse,page,hot,compact,reduced),o->paint(o,hot));
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(b!=0)return false;
        if(px(x)>515 && px(x)<610 && py(y)>17 && py(y)<65){
            if(page!=0 && page!=5 && mask!=0)show(0);else onClose();return true;
        }
        int i=row(x,y);if(i<0 || i>=rows.size() || locked(i))return false;
        if(page==0)switch(i){
            case 0->show(1);
            case 1->{if(tree.discipline()>0)mc.setScreen(new Terminal());else show(1);}
            case 2->{send.accept(new Protocol.Action(Protocol.TRANSMIT));onClose();}
            case 3->show(3);
            case 4->show(2);
            case 5->show(4);
        }
        else if(page==5){
            if(former && i==0)send.accept(new Protocol.Action(Protocol.MODE));
            if(ports && i==rows.size()-1)send.accept(new Protocol.Action(Protocol.TAKE));
        }
        else if(page==2){if(i==0)compact=!compact;else reduced=!reduced;}
        else if(page==3)mc.getSoundManager().play(SimpleSoundInstance.forUI(
            List.of(Audio.ARC,Audio.CORONA,Audio.THUNDER,Audio.RAIL,Audio.COIN,Audio.LIFT).get(i),1f));
        return true;
    }
}
