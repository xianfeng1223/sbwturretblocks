package cn.sbwturretblocks;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Cleans up a temporary real turret entity when the block entity that owns it
 * no longer exists (for example after a Sable sub-level is removed or the
 * plot chunk is unloaded without running our normal block-removal path).
 */
@EventBusSubscriber(modid = TurretKind.MOD_ID)
public final class TurretEntityLifecycleHandler {
    private TurretEntityLifecycleHandler() {
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide || !(entity instanceof VehicleEntity vehicle)) {
            return;
        }
        if (!vehicle.getPersistentData().getBoolean(TurretBlockEntity.CREW_ENTITY_TAG)) {
            return;
        }
        if (!vehicle.getPersistentData().contains(TurretBlockEntity.CREW_ENTITY_POS_TAG)) {
            discardOrphan(vehicle);
            return;
        }

        BlockPos pos = BlockPos.of(vehicle.getPersistentData().getLong(TurretBlockEntity.CREW_ENTITY_POS_TAG));
        Level level = entity.level();
        if (level.getBlockEntity(pos) instanceof TurretBlockEntity turret
                && turret.managedEntity() == vehicle) {
            return;
        }

        discardOrphan(vehicle);
    }

    private static void discardOrphan(VehicleEntity vehicle) {
        if (ModList.get().isLoaded("sable")) {
            SableCompat.detachEntity(vehicle);
        }
        vehicle.ejectPassengers();
        vehicle.getPersistentData().remove(TurretBlockEntity.CREW_ENTITY_TAG);
        vehicle.getPersistentData().remove(TurretBlockEntity.CREW_ENTITY_POS_TAG);
        vehicle.discard();
    }
}
