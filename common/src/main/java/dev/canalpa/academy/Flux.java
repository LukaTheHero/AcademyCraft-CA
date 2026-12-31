package dev.canalpa.academy;

public final class Flux {
    public static final int MOVE_COST=140, ROCK_COST=190, RAIL_COST=320;
    public static final int MAX=1000, CHARGE_TICKS=20, WINDOW=18, CATCH=34;
    public int cp=MAX, heat, recovery, lockout, arcCD, moveCD, railCD;
    long nodes=Node.START;
    boolean infinite;
    int max() {return Node.cp(nodes);}
    boolean ready(int cost) {return infinite || (cp>=Node.cost(nodes,cost) && lockout==0);}
    void refill() {cp=max();heat=lockout=recovery=0;}
    void fill(){refill();arcCD=moveCD=railCD=0;}
    void spend(int cost,int strain) {
        if(infinite) {refill();return;}
        cp=Math.max(0,cp-Node.cost(nodes,cost));
        recovery=Node.RESTART.has(nodes)?14:26;
        heat=Math.min(100,heat+(Node.COOL.has(nodes)?Math.round(.8f*strain):strain));
        if(heat==100) lockout=Node.EARTH.has(nodes)?35:70;
    }
    void tick() {
        if(arcCD>0) arcCD--;
        if(moveCD>0) moveCD--;
        if(railCD>0) railCD--;
        if(infinite) {refill();return;}
        if(lockout>0 && --lockout==0) heat=0;
        if(recovery>0) recovery--;
        else {
            cp=Math.min(max(),cp+(Node.RETURN.has(nodes)?10:8));
            if(lockout==0) heat=Math.max(0,heat-(Node.EARTH.has(nodes)?2:1));
        }
    }
}
