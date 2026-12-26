package cn.sbwturretblocks;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.init.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Routes sneak-interactions on the temporary real SBW entity (used while
 * riding or on a Sable moving structure) to the owning block's logic.
 *
 * <p>This prevents the real entity from being packed by Superb Warfare's own
 * crowbar interaction while the block stays behind, and keeps the block's
 * claim / auto-mode / resupply interactions reachable when the entity is
 * rendered on top of the block.</p>
 */
@EventBusSubscriber(modid = TurretKind.MOD_ID)
public final class TurretEntityInteractHandler {
    private TurretEntityInteractHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }

        Entity target = event.getTarget();
        if (!(target instanceof VehicleEntity vehicle)) {
            return;
        }
        if (!vehicle.getPersistentData().getBoolean(TurretBlockEntity.CREW_ENTITY_TAG)) {
            return;
        }
        if (!vehicle.getPersistentData().contains(TurretBlockEntity.CREW_ENTITY_POS_TAG)) {
            return;
        }

        BlockPos pos = BlockPos.of(vehicle.getPersistentData().getLong(TurretBlockEntity.CREW_ENTITY_POS_TAG));
        if (!(serverLevel.getBlockEntity(pos) instanceof TurretBlockEntity turret)
                || turret.managedEntity() != vehicle) {
            return;
        }

        Player player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }

        ItemStack held = event.getItemStack();
        if (player.isShiftKeyDown()) {
            if (held.is(ModTags.Items.TOOLS_CROWBAR)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                if (turret.hasPassengers()) {
                    player.displayClientMessage(Component.translatable(
                            "message.sbwturretblocks.crew_aboard"), true);
                    return;
                }
                ItemStack packed = turret.makePackedContainer();
                if (!packed.isEmpty()) {
                    if (!player.getInventory().add(packed)) {
                        player.drop(packed, false);
                    }
                    serverLevel.removeBlock(pos, false);
                    serverLevel.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS,
                            0.8F, 0.9F + serverLevel.random.nextFloat() * 0.2F);
                }
                return;
            }

            if (held.isEmpty()) {
                InteractionResult result = turret.claimOrToggleAuto(player);
                if (result.consumesAction() || result == InteractionResult.FAIL) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.CONSUME);
                }
                return;
            }

            if (turret.tryReloadOrCharge(player, held)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
            }
        }
    }
}
