package cn.sbwturretblocks;

import com.atsuishio.superbwarfare.block.ContainerBlock;
import com.atsuishio.superbwarfare.block.entity.ContainerBlockEntity;
import com.atsuishio.superbwarfare.init.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Intercepts the crowbar "open container" action for Superb Warfare turret
 * containers and replaces the container with our turret block instead of
 * spawning a real turret entity.
 */
@EventBusSubscriber(modid = TurretKind.MOD_ID)
public final class TurretDeployHandler {
    private TurretDeployHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Level level = event.getLevel();
        if (level.isClientSide) {
            return;
        }
        Player player = event.getEntity();
        if (player.isSpectator()) {
            return;
        }

        ItemStack held = event.getItemStack();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        // All sneak interactions on one of our turret blocks must be handled
        // before vanilla's "sneak uses the held item instead of the block" rule.
        if (player.isShiftKeyDown() && state.getBlock() instanceof TurretBlock) {
            if (held.is(ModTags.Items.TOOLS_CROWBAR)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
                if (level instanceof ServerLevel serverLevel
                        && serverLevel.getBlockEntity(pos) instanceof TurretBlockEntity turret) {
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
                }
                return;
            }

            if (!held.isEmpty() && level instanceof ServerLevel serverLevel
                    && serverLevel.getBlockEntity(pos) instanceof TurretBlockEntity turret
                    && turret.tryReloadOrCharge(player, held)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.CONSUME);
            }
            return;
        }

        // Remaining interaction: crowbar-opening a Superb Warfare turret container.
        if (!held.is(ModTags.Items.TOOLS_CROWBAR)) {
            return;
        }
        if (!(state.getBlock() instanceof ContainerBlock)) {
            return;
        }
        if (state.getValue(ContainerBlock.OPENED)) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof ContainerBlockEntity container)) {
            return;
        }

        EntityType<?> entityType = container.entityType;
        if (entityType == null) {
            return;
        }
        TurretKind kind = TurretKind.byEntityType(entityType);
        if (kind == null) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);

        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        CompoundTag storedTag = container.entityTag != null
                ? container.entityTag.copy()
                : new CompoundTag();
        Direction facing = state.getValue(ContainerBlock.FACING);

        BlockState newState = TurretBlocks.block(kind).defaultBlockState()
                .setValue(TurretBlock.FACING, facing)
                .setValue(TurretBlock.ACTIVE, false);

        serverLevel.setBlockAndUpdate(pos, newState);
        if (serverLevel.getBlockEntity(pos) instanceof TurretBlockEntity turret) {
            turret.initializeFromContainer(kind, storedTag);
            serverLevel.sendBlockUpdated(pos, newState, newState, 3);
        }

        serverLevel.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS,
                0.8F, 0.85F + serverLevel.random.nextFloat() * 0.25F);
    }
}
