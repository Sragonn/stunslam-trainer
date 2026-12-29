package dev.stunslam.mixin;

import dev.stunslam.Trainer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void stunslam$attack(CallbackInfoReturnable<Boolean> cir) {
        Trainer.onAttack((Minecraft) (Object) this);
    }
}
