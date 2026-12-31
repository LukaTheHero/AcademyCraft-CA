package dev.canalpa.academy;
enum Tuning {
    SPREAD("Chain reach",Node.ARC,10,24), STORM("Storm radius",Node.STORM,7,16),
    RUN("Speed",Node.MOTOR,30,100), JUMP("Jump",Node.MOTOR,35,100),
    FORCE("Melee",Node.FRAME,30,100), ARMOR("Armor",Node.FRAME,40,100), TOUGH("Toughness",Node.FRAME,40,100);
    final String label; final Node gate; final int base,max;
    Tuning(String name,Node gate,int base,int max){this.label=name;this.gate=gate;this.base=base;this.max=max;}
    static int[] defaults(){return java.util.Arrays.stream(values()).mapToInt(t -> t.base).toArray();}
    int limit(long bits){return this==SPREAD?(Node.ION.has(bits)?24:20):this==STORM&&!Node.EYE.has(bits)?10:max;}
    int min(){return this==STORM?3:0;}
    int get(int[] settings,long bits){return gate.has(bits)?Math.clamp(settings[ordinal()],min(),limit(bits)):base;}
    int action(int value){return Protocol.TUNE+ordinal()*101+value;}
}
