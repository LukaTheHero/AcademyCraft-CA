package dev.canalpa.academy.mixin;

import dev.canalpa.academy.ShaderLink;
import java.nio.file.Path;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.irisshaders.iris.shaderpack.include.IncludeGraph",remap=false)
abstract class IrisLighting {
    @Inject(method="readFile",at=@At("RETURN"),cancellable=true,require=0)
    private static void academycraft$lighting(Path file,CallbackInfoReturnable<String> cir) {
        String original=cir.getReturnValue();
        if(original==null) return;
        String modified=ShaderLink.lighting(file,original);
        if(modified!=original) cir.setReturnValue(modified);
    }
}
