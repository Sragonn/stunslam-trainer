package dev.stunslam.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stunslam.Trainer;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public class KeyMappingMixin {
    @Inject(method = "click", at = @At("HEAD"))
    private static void stunslam$press(InputConstants.Key key, CallbackInfo ci) {
        Trainer.onPress(key.getName());
    }
}
