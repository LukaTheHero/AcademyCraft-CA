package dev.canalpa.academy;

/** Short recovery windows and accelerated progression for the first playtest. */
public final class Flux {
    public static final int ARC_COST=90, MOVE_COST=140, ROCK_COST=190, RAIL_COST=320;
    public static final int MAX=1000, CHARGE_TICKS=20, MAX_MOVES=8;
    public static final int WINDOW=18, CATCH=34;
    public int cp=MAX, heat, recovery, lockout, arcCD, moveCD, railCD;
    public static int level(int moves) { return 1 + Math.min(MAX_MOVES, Math.max(0,moves))/2; }
    public boolean ready(int cost) { return cp>=cost && lockout==0; }
    public void spend(int cost,int strain) {
        cp-=cost;
        recovery=26;
        heat=Math.min(100, heat+strain);
        if (heat==100) lockout=70;
    }
    public void tick() {
        if (arcCD>0) arcCD--;
        if (moveCD>0) moveCD--;
        if (railCD>0) railCD--;
        if (lockout>0) {
            if (--lockout==0) heat=0;
        }
        if (recovery>0) recovery--;
        else {
            cp=Math.min(MAX,cp+8);
            if (lockout==0 && heat>0) heat--;
        }
    }
}
