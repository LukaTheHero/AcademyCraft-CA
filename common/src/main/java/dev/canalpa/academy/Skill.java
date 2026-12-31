package dev.canalpa.academy;

import java.util.Locale;

enum Skill {
    ARC("Arc Generation","Arc",1,90,12,"Tap %s to fire. Jumps can strike nearby mobs. Water conducts full damage for 20 blocks through the pool, including you."),
    CURRENT("Current Charging","Charge",1,60,12,"Aim at a pod and press %s to deposit charge. Sneak to draw power back."),
    PULL("Magnet Movement","Pull",2,85,22,"Press %s to pull yourself toward metal within 18 blocks. Slow falling cushions your landing."),
    MOVE("Magnet Manipulation","Lift",2,140,12,"Press %s to lift blocks, then again to throw them through enemies. Sneak and press to return them. Iron Sand unlocks earth."),
    SCAN("Metal Detection","Scan",3,120,120,"Press %s to trace metal through rock for five seconds. Up to 24 signals appear around you."),
    BODY("Bioelectricity Enhancement","Body",3,200,340,"Press %s to accelerate your nerves for 12 seconds. Gain speed, strength, jump height, resistance and regeneration."),
    STRIKE("Thunder Bolt","Bolt",4,200,48,"Press %s to strike within 24 blocks. The impact slows nearby hostiles. Walls shield creatures from the shock."),
    RAIL("Railgun","Rail",4,320,90,"Toss a Railgun Coin from your main hand with right-click or %s. Tap again at FIRE. Craft eight from one copper ingot and one gold nugget."),
    STORM("Thunderfall","Storm",5,520,220,"Press %s to mark a target. Two seconds later, lightning tears through a seven-block radius. Press again to cancel.");
    static final Skill[] ALL=values();
    final String title,shortName,description;
    final int tier,cost,cooldown;
    Skill(String title,String shortName,int tier,int cost,int cooldown,String description) {
        this.title=title; this.shortName=shortName; this.tier=tier;
        this.cost=cost; this.cooldown=cooldown; this.description=description;
    }
    String key() {return name().toLowerCase(Locale.ROOT);}
    int duration() {return 40+tier*10;}
    Node node() {return Node.skills[ordinal()];}
}
