package dev.stunslam.mixin;

import dev.stunslam.Trainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "handleDamageEvent", at = @At("HEAD"))
    private void stunslam$damage(DamageSource source, CallbackInfo ci) {
        Trainer.onDamage((LivingEntity) (Object) this, source.getEntity(), source.getMsgId());
    }
}
