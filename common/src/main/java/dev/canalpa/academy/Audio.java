package dev.canalpa.academy;
import net.minecraft.sounds.SoundEvent;
final class Audio {
    static final java.util.Map<String,SoundEvent> effects=new java.util.LinkedHashMap<>();
    static SoundEvent register(String name) {
        var sound=SoundEvent.createVariableRangeEvent(Protocol.id(name));effects.put(name,sound);return sound;
    }
    static final SoundEvent ARC=register("arc"),CORONA=register("corona"),THUNDER=register("thunder"),
        RAIL=register("rail"),COIN=register("coin"),WINDUP=register("windup"),LIFT=register("lift"),WAVE=register("wave");
}
