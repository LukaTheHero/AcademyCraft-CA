package dev.canalpa.academy.mixin;

import dev.canalpa.academy.ShaderLink;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CommonUniforms",remap=false)
abstract class IrisUniforms {
    @Inject(method="addNonDynamicUniforms",at=@At("TAIL"),require=0)
    private static void academycraft$lights(@Coerce Object uniforms,@Coerce Object map,@Coerce Object directives,
            @Coerce Object notifier,CallbackInfo ci) {
        ShaderLink.register(uniforms);
    }
}
