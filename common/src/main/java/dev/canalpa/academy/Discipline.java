package dev.canalpa.academy;

/** Hotkey slots stay stable as the player's class changes. Every class has a separate save. */
final class Discipline {
    static final String[] names={"No class","Electromancer","Meltdowner","Teleporter","Vector Manipulator"};
    static final String[][] abilities={null,null,
        {"Electron Bomb","Mining Ray","Scatter Bomb","Light Shield","Jet Engine","Ray Barrage","Expert Mining Ray","Meltdowner","Electron Missile"},
        {"Threatening Teleport","Penetrate Teleport","Mark Teleport","Shift Teleport","Location Teleport","Flashing","Flesh Ripping","Spatial Exchange","Event Horizon"},
        {"Directed Shock","Ground Shock","Vector Acceleration","Vector Deviation","Directed Blastwave","Storm Wing","Blood Retrograde","Vector Reflection","Plasma Cannon"}};
    static final String[][] help={null,null,
        {"Focus a green electron lance on the first target.","Harvest a block at a distance with the tool in your main hand.","Split an electron cluster among nearby targets.","Burn approaching projectiles out of the air.","Ride an electron stream into the air.","Sweep a fan of rays through a crowd.","Excavate a three by three face with your held tool.","Melt a line through terrain. The beam stops at protected blocks.","Launch a burst of guided electrons at every visible target in range."},
        {"Send one offhand item through a rift to strike a target. The item lands at their feet.","Cross a wall to the first clear space behind it.","Blink to the face of the block you are aiming at.","Move a solid block one space along your facing direction.","Sneak to save your position. Cast again to return within the same dimension.","Flash through the air in the direction you face.","Fold space inside a single close target.","Trade places with the target in your sights.","Pull visible enemies into a spatial rupture ahead of you."},
        {"Redirect an impact into your opponent at close range.","Lift a line of enemies with a ground wave.","Launch yourself along your aim.","Deflect incoming projectiles and soften physical impacts.","Drive a shock front through enemies and soft terrain.","Fly on four vortices. Steer with your view.","Reverse circulation in a nearby target.","Send incoming projectiles back along your aim.","Compress air to plasma and detonate it at the point of impact."}};
    static String shortName(int id,Skill k) {
        String[] labels=switch(id){
            case 2 -> new String[]{"Bomb","Mine","Scatter","Shield","Jet","Barrage","Drill","Melt","Missile"};
            case 3 -> new String[]{"Throw","Phase","Mark","Shift","Recall","Flash","Rip","Swap","Rift"};
            case 4 -> new String[]{"Shock","Quake","Dash","Divert","Blast","Wing","Blood","Reflect","Plasma"};
            default -> null;
        };
        return labels==null?k.shortName:labels[k.ordinal()];
    }
    static String title(int id,Node n) {
        if(id<2) return n.title;
        if(n.skill!=null)return abilities[id][n.skill.ordinal()];
        return switch(n) {
            case CROWN -> new String[]{"","","Critical Mass","Folded Space","Momentum"}[id];
            case RESERVE -> new String[]{"","","Electron Store","Pocket Dimension","Flywheel"}[id];
            case SUSTAIN -> new String[]{"","","Radiation Intensify","Dimensional Folding","Kinetic Return"}[id];
            case ROAM -> new String[]{"","","Overcritical","Gravity Well","Plasma Bloom"}[id];
            case FRAME -> new String[]{"","","Silicon Prism","Space Fluctuation","Slipstream"}[id];
            case MOTOR -> new String[]{"","","Split lens","Afterstep","Tailwind"}[id];
            case IMPACT -> new String[]{"","","Refraction","Remote Grip","Inertia"}[id];
            case SAND -> new String[]{"","","Mirror lattice","Weightless","Vector Shell"}[id];
            case DRAW -> new String[]{"","","Mining Luck","Thin Veil","Seismic Echo"}[id];
            default -> {
                Node root=n.parent;
                while(root!=null && root.skill==null)root=root.parent;
                yield root==null?n.title:title(id,root)+(root==n.parent?"  I":"  II");
            }
        };
    }
    static Node root(Node n){while(n!=null && n.skill==null)n=n.parent;return n;}
    static String details(int id,Node n) {
        if(id<2)return n.skill==null?n.description:n.description.replace("%s","the bound key");
        if(n.skill!=null)return help[id][n.skill.ordinal()];
        if(root(n)==null)return n==Node.RESERVE?"+250 maximum CP.":n.description;
        if(n==Node.SUSTAIN)return switch(id){case 2->"Radiation makes subsequent beam hits stronger for four seconds.";case 3->"Space folding adds 20% to all class damage.";default->"Hits restore 24 CP.";};
        if(n==Node.FRAME)return switch(id){case 2->"Barrage strikes up to eight targets.";case 3->"Every third successful attack deals double damage.";default->"Storm Wing lasts four extra seconds.";};
        if(n==Node.DRAW && id==2)return "Mining Ray occasionally yields a second raw ore drop.";
        if(n==Node.ROAM)return "Double the ultimate's area of influence.";
        if(n==Node.IMPACT || n==Node.SAND || n==Node.MOTOR)return "Reduce this ability's CP cost by 20%.";
        return n.parent.skill!=null?"Extend range or duration by 30%.":"Reduce cooldown by 35%.";
    }
}
