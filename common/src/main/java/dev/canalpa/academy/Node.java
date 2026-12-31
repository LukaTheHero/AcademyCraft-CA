package dev.canalpa.academy;

/** Electromaster's global circuit, with independent branches at each tier. */
enum Node {
    ORIGIN(null,0,0,"Awakening","Spend class points along any connected path. One point every 30 XP. Learn new powers at the Developer."),
    CAPACITY(ORIGIN,1,-.45,"Capacitor","+25% maximum CP."),
    OUTPUT(ORIGIN,1,.45,"Amplifier","+12% damage from all powers."),
    RETURN(CAPACITY,2,0,"Induction","Recover 25% more CP per tick.",OUTPUT),
    COOL(RETURN,3,-.45,"Heat sink","All powers build 20% less strain."),
    TEMPO(RETURN,3,.45,"Fast switch","All cooldowns are 15% shorter."),
    RESERVE(COOL,4,0,"Deep reserve","+250 maximum CP. Recover 60 CP on a successful chain.",TEMPO),
    SURGE(RESERVE,5,-.45,"Live wire","Gain another 15% damage on all abilities."),
    EARTH(RESERVE,5,.45,"Grounding","Overload lasts half as long. Strain dissipates twice as fast."),
    CORE(SURGE,6,0,"Superconductor","All abilities cost 15% less CP.",EARTH),
    RESTART(CORE,7,-.45,"Cold start","CP regeneration starts 12 ticks sooner."),
    FIELD(CORE,7,.45,"Far field","+20% range for aimed powers and scans."),
    CROWN(RESTART,8,0,"Storm heart","Gain 20% damage while above half CP.",FIELD),

    ARC(ORIGIN,0,-1.5,Skill.ARC),
    FORK(ARC,0,-2.55,"Forked path","Arc can jump to two additional targets."),
    ION(FORK,0,-3.55,"Ion trail","Add four blocks of chain reach. Set distance in Quick Tune."),
    CURRENT(ORIGIN,0,1.5,Skill.CURRENT),
    TRANSFER(CURRENT,0,2.55,"Twin cells","Deposit 2,000 RF per Current Charging cast."),
    DRAW(TRANSFER,0,3.55,"Reclamation","Draw 65 CP instead of 40 per 1,000 RF."),
    PULL(RETURN,2,-1.5,Skill.PULL),
    VECTOR(PULL,2,-2.55,"Slingshot","Pull from 8 blocks farther and accelerate 30% faster."),
    GLIDE(VECTOR,2,-3.55,"Air brake","Double the duration of slow falling."),
    MOVE(RETURN,2,1.5,Skill.MOVE),
    PAIR(MOVE,1.4,2.55,"Twin poles","Lift up to two adjacent blocks in one cast."),
    SALVO(PAIR,1.4,3.55,"Salvo","Lift up to four blocks. Adjust the count on Magnet Manipulation."),
    IMPACT(MOVE,2.6,2.55,"Kinetic drive","+60% impact damage and higher launch velocity."),
    SAND(SALVO,2.6,3.55,"Iron sand","Trace iron in dirt and stone lets you lift them and use them as movement anchors. Earth cannot fuel Railgun.",IMPACT),
    SCAN(RESERVE,4,-1.5,Skill.SCAN),
    SONAR(SCAN,4,-2.55,"Resonance","Increase the radius of metal detection from 10 to 15 blocks."),
    MEMORY(SONAR,4,-3.55,"Afterimage","Metal signals persist for twice as long."),
    BODY(RESERVE,4,1.5,Skill.BODY),
    PULSE(BODY,4,2.55,"Pacemaker","Bioelectric enhancement lasts 6 seconds longer."),
    REPAIR(PULSE,4,3.55,"Second wind","Immediately heal three hearts on activation."),
    STRIKE(CORE,6,-1.5,Skill.STRIKE),
    STUN(STRIKE,6,-2.55,"Paralysis","Double the duration of Thunder Bolt's slowing effect."),
    NOVA(STUN,6,-3.55,"Pulse inversion","ALTERNATE   Replace the vertical strike with a 360° electric shockwave. Knock enemies away within nine blocks. Toggle here anytime."),
    RAIL(CORE,6,1.5,Skill.RAIL),
    BORE(RAIL,6,2.55,"Linear motor","+25% Railgun damage and 15 blocks of additional range."),
    SIEGE(BORE,6,3.55,"Mass driver","Lift solid metal blocks with Magnet Manipulation. Hold Railgun for one second and release to consume them and bore through terrain. More metal widens the tunnel."),
    STORM(CROWN,8,-1.5,Skill.STORM),
    EYE(STORM,8,-2.55,"Cyclone eye","Extend Storm's adjustable radius from 10 to 16 blocks."),
    FLASH(EYE,8,-3.55,"Flashover","Thunderfall lands in one second and deals 25% more damage."),
    SUSTAIN(ARC,.86,-2.55,"Live current","Hold Arc to sustain the discharge. Each pulse spends CP."),
    ROAM(EYE,7.1,-3.55,"Stormfront","ALTERNATE   A moving storm surrounds you. Five volleys sweep in every direction as you move."),
    MOTOR(BODY,3.17,2.55,"Motor cortex","Tune your running speed and jump height independently."),
    FRAME(MOTOR,3.17,3.55,"Muscle lattice","Tune punch damage, armor and toughness independently.");

    static final Node[] ALL=values(),skills=new Node[Skill.ALL.length];
    static final long FULL=(1L<<ALL.length)-1;
    static final long START=ORIGIN.bit()|ARC.bit();
    static final int PER_POINT=30,MAX_XP=(ALL.length-2)*PER_POINT;
    static { for(Node n:ALL) if(n.skill!=null) skills[n.skill.ordinal()]=n; }
    final Node parent,other;
    final double x,y;
    final String title,description;
    final Skill skill;
    Node(Node from,double x,double y,String title,String description,Node... via) {
        this.parent=from;this.other=via.length==0?null:via[0];this.x=x;this.y=y;
        this.title=title;this.description=description;this.skill=null;
    }
    Node(Node from,double x,double y,Skill k) {
        this.parent=from;other=null;this.x=x;this.y=y;
        title=k.title;description=k.description;skill=k;
    }
    long bit() {return 1L<<ordinal();}
    boolean has(long bits) {return (bits&bit())!=0;}
    // The branches stay independent of other actives. Each class enters a different side of the global circuit.
    Node gate(int discipline) {
        if(skill==null || this==ARC || this==STORM)return parent;
        return switch(discipline) {
            case 2 -> switch(this){case CURRENT->CAPACITY;case PULL->OUTPUT;case SCAN->TEMPO;case BODY->SURGE;case RAIL->RESTART;default->parent;};
            case 3 -> switch(this){case PULL->OUTPUT;case MOVE->CAPACITY;case SCAN->COOL;case BODY->TEMPO;case STRIKE->SURGE;case RAIL->EARTH;default->parent;};
            case 4 -> switch(this){case CURRENT->OUTPUT;case MOVE->TEMPO;case SCAN->SURGE;case BODY->EARTH;case STRIKE->RESTART;case RAIL->FIELD;default->parent;};
            default -> parent;
        };
    }
    boolean reachable(long bits) {return reachable(bits,1);}
    boolean reachable(long bits,int discipline) {
        Node gate=gate(discipline);
        return !has(bits) && gate!=null && (gate.has(bits) || other!=null && other.has(bits));
    }
    static int points(long bits,int xp) {return Math.max(0,xp/PER_POINT+2-Long.bitCount(bits));}
    static int capacity(long bits) {return SALVO.has(bits)?4:PAIR.has(bits)?2:1;}
    static int level(long bits) {return CROWN.has(bits)?5:CORE.has(bits)?4:RESERVE.has(bits)?3:RETURN.has(bits)?2:1;}
    static int range(long bits,int base) {return FIELD.has(bits)?Math.round(base*1.2f):base;}
    static int cp(long bits) {return 1000+(CAPACITY.has(bits)?250:0)+(RESERVE.has(bits)?250:0);}
    static int cost(long bits,int base) {return CORE.has(bits)?Math.round(.85f*base):base;}
    static int cooldown(long bits,int base) {return TEMPO.has(bits)?Math.round(base*.85f):base;}
    static float damage(long bits,int cp,float amount) {
        return amount*(1+(OUTPUT.has(bits)?.12f:0)+(SURGE.has(bits)?.15f:0)+(CROWN.has(bits)&&cp>cp(bits)/2?.20f:0));
    }
}
