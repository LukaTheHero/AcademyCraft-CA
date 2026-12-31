package dev.canalpa.academy;

import java.util.Locale;

enum Skill {
    ARC("Arc Generation","Arc",1,90,12,"Fire with %s. A near miss seeks targets within 2 blocks. Arc chains by distance. Water carries full damage, even back to you."),
    CURRENT("Current Charging","Charge",1,60,12,"Hold %s to supply RF to a machine. Sneak to draw RF into CP."),
    PULL("Magnet Movement","Pull",2,85,22,"Press %s to pull yourself toward metal within 18 blocks. Slow falling cushions your landing."),
    MOVE("Magnet Manipulation","Lift",2,140,12,"Press %s to lift blocks, then again to throw them through enemies. Sneak and press to return them. Iron Sand unlocks earth."),
    SCAN("EM-Vision","Vision",3,120,900,"Press %s to see ore deposits, living creatures and projectiles through walls. Press again to end the scan."),
    BODY("Bioelectricity Enhancement","Body",3,200,340,"Press %s to stimulate your muscles for 12 seconds. Tune speed, jump, attack, armor and toughness."),
    STRIKE("Thunder Bolt","Bolt",4,200,48,"Press %s to strike within 24 blocks. The impact slows nearby hostiles. Walls shield creatures from the shock."),
    RAIL("Railgun","Rail",4,320,90,"Toss a Railgun Coin from your main hand with right-click or %s. Right-click when FIRE appears. Craft eight from one copper ingot and one gold nugget."),
    STORM("Thunderfall","Storm",5,520,220,"Press %s to call down a storm. Set its size in Quick Tune. Press again to cancel.");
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
