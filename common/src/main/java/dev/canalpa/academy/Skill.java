package dev.canalpa.academy;

import java.util.Locale;

/** One source of truth for the dependency graph, training and the client terminal. */
enum Skill {
    ARC("Arc Generation","Arc",1,90,12,
        "Tap %s to fire. Arcs jump between mobs. Hitting water shocks everyone in that pool within 20 blocks at full damage, including you."),
    CURRENT("Current Charging","Current",1,60,12,
        "Aim at the Developer and tap %s to turn CP into charge. Sneak and tap to draw power back. Each deposit trains you.",
        new Gate(ARC,30)),
    PULL("Magnet Movement","Pull",2,85,22,
        "Tap %s to pull yourself toward metal up to 18 blocks away. Slow falling cushions your descent. Mastery also lets you anchor to earth.",
        new Gate(ARC,0),new Gate(CURRENT,70)),
    MOVE("Magnet Manipulation","Move",2,140,12,
        "Tap %s on metal, then a surface. Sneak to cancel. After 8 moves, traces of iron sand let you lift dirt and stone for 190 CP.",
        new Gate(PULL,50)),
    SCAN("Metal Detection","Scan",3,120,120,
        "Tap %s to trace metal through rock. For five seconds the nearest 24 signals appear within a 10 block radius.",
        new Gate(MOVE,100)),
    BODY("Bioelectricity Enhancement","Body",3,200,340,
        "Tap %s to stimulate your nerves for 12 seconds. Run faster, jump higher, resist damage and regenerate health.",
        new Gate(ARC,100),new Gate(CURRENT,100)),
    STRIKE("Thunder Bolt","Bolt",4,200,48,
        "Tap %s to strike a target within 24 blocks. The bolt stuns nearby hostiles. Walls shield creatures from the shock.",
        new Gate(ARC,0),new Gate(CURRENT,70)),
    RAIL("Railgun","Rail",4,320,90,
        "Hold %s for a second with an iron ingot or block. Or right-click a coin to toss it, then tap the key as it falls for a stronger shot.",
        new Gate(STRIKE,30),new Gate(MOVE,100)),
    STORM("Thunderfall","Storm",5,520,220,
        "Aim and tap %s to mark a point. After two seconds a storm hits within 7 blocks. Tap again to cancel. Terrain stays intact.",
        new Gate(STRIKE,100));

    static final Skill[] ALL=values();
    final String title,shortName,description;
    final int tier,cost,cooldown;
    final Gate[] gates;
    record Gate(Skill parent,int percent) {}
    Skill(String title,String shortName,int tier,int cost,int cooldown,String description,Gate... gates) {
        this.title=title; this.shortName=shortName; this.tier=tier;
        this.cost=cost; this.cooldown=cooldown; this.description=description; this.gates=gates;
    }
    boolean auxiliary() { return this!=ARC && this!=MOVE && this!=RAIL; }
    String key() { return name().toLowerCase(Locale.ROOT); }
    int duration() { return 40+tier*10; }
    static Skill at(int i) { return i>=0 && i<ALL.length?ALL[i]:null; }

    // A locked skill is -1. A learned, unused skill is 0.
    static int level(int[] xp) {
        int level=1;
        for(Skill skill:ALL) if(xp[skill.ordinal()]>=0) level=Math.max(level,skill.tier);
        return level;
    }
    boolean available(int[] xp) {
        if(xp[ordinal()]>=0 || level(xp)+1<tier) return false;
        for(Gate gate:gates) if(xp[gate.parent.ordinal()]<gate.percent) return false;
        return true;
    }
}
