package cn.sbwturretblocks.mixin;

import cn.sbwturretblocks.TurretBlockEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The temporary real entity used while a player is riding a turret block must
 * not be written to the world save. The block entity is the single source of
 * truth and stores the same entity NBT itself.
 */
@Mixin(Entity.class)
public abstract class EntityShouldSaveMixin {
    @Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
    private void sbwturretblocks$skipCrewEntitySave(CallbackInfoReturnable<Boolean> callback) {
        Entity self = (Entity) (Object) this;
        if (self.getPersistentData().getBoolean(TurretBlockEntity.CREW_ENTITY_TAG)) {
            callback.setReturnValue(false);
        }
    }
}
