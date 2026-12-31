package dev.canalpa.academy;

/** Original low and high mastery cooldowns, in ticks. Tree modifiers replace individual practice. */
final class CastRules {
    static final int[][] BASE={ {},{15,12,22,60,900,900,120,300,400},
        {20,40,60,240,60,100,60,300,700},{30,50,30,100,30,900,90,120,400},
        {60,80,80,120,80,30,90,120,1000}};
    static final int[][] MASTER={ {},{5,12,16,40,400,600,50,160,240},
        {10,20,35,120,30,40,30,140,400},{15,30,1,60,20,400,40,60,240},
        {20,40,50,60,50,10,40,60,600}};
    static int ticks(int id,Skill k,long nodes){
        int i=k.ordinal(),earned=0,total=0;
        for(Node n:Node.ALL)if(n.skill==null && Discipline.root(n)==k.node()){
            total++;
            if(n.has(nodes))earned++;
        }
        float progress=(float)earned/Math.max(1,total);
        int low=BASE[id][i],high=MASTER[id][i];
        return Math.max(1,Node.cooldown(nodes,Math.round(low+(high-low)*progress)));
    }
    static boolean destructive(int id,Skill k){
        return switch(id){
            case 1-> k==Skill.RAIL;
            case 2-> k==Skill.CURRENT || k==Skill.STRIKE || k==Skill.RAIL;
            case 4-> k==Skill.SCAN;
            default-> false;
        };
    }
    static boolean held(int id,Skill k,long nodes){
        return id==1 && (k==Skill.CURRENT || k==Skill.ARC && Node.SUSTAIN.has(nodes));
    }
}
