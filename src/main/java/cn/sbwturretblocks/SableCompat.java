package cn.sbwturretblocks;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.mixinterface.entity.entities_stick_sublevels.EntityStickExtension;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Optional Sable (Create: Aeronautics) integration.
 *
 * <p>This class is only loaded when the {@code sable} mod is installed. Sable
 * stores blocks inside sub-level plots and gives each sub-level a logical pose
 * that maps plot coordinates to the moving world position. A real SBW entity
 * can be made to follow that pose through Sable's entity tracking. The block
 * entity then keeps the real entity at the block's world-space position and
 * base orientation while Sable renders and moves it with the structure.</p>
 */
public final class SableCompat {
    private SableCompat() {
    }

    /**
     * @return the world-space position of the block's turret base when the
     * block is currently part of a Sable sub-level, otherwise {@code null}.
     */
    @Nullable
    public static Vec3 worldBasePosition(TurretBlockEntity blockEntity) {
        SubLevelAccess subLevel = SableCompanion.INSTANCE.getContaining(blockEntity);
        if (subLevel == null) {
            return null;
        }
        return subLevel.logicalPose().transformPosition(localBasePosition(blockEntity));
    }

    /**
     * Registers the real entity with Sable's entity tracking and places it at
     * the block's current world-space position. Safe to call repeatedly.
     */
    public static void syncEntity(TurretBlockEntity blockEntity, VehicleEntity vehicle) {
        SubLevelAccess access = SableCompanion.INSTANCE.getContaining(blockEntity);
        if (access == null) {
            detachEntity(vehicle);
            return;
        }

        Vec3 localBase = localBasePosition(blockEntity);
        Vec3 worldBase = access.logicalPose().transformPosition(localBase);

        if (vehicle instanceof EntityStickExtension stick) {
            stick.sable$setPlotPosition(localBase);
        }
        if (vehicle instanceof EntityMovementExtension movement && access instanceof SubLevel subLevel) {
            movement.sable$setTrackingSubLevel(subLevel);
        }

        // Keep the base facing aligned with the moving structure. This makes
        // the turret's relative aiming and the SBW entity rendering follow the
        // ship's heading; SBW's turret logic itself still operates in world
        // coordinates at the tracked entity.
        BlockState state = blockEntity.getBlockState();
        if (state.hasProperty(TurretBlock.FACING)) {
            float localYaw = state.getValue(TurretBlock.FACING).toYRot();
            Vec3 localForward = Vec3.directionFromRotation(0.0F, localYaw);
            Vec3 worldForward = access.logicalPose().transformNormal(localForward);
            if (worldForward.horizontalDistanceSqr() > 1.0E-8D) {
                float worldYaw = (float) Math.toDegrees(Math.atan2(-worldForward.x, worldForward.z));
                vehicle.setYRot(worldYaw);
            }
        }

        vehicle.setPos(worldBase);
        vehicle.setDeltaMovement(Vec3.ZERO);
    }

    /** Removes Sable entity-tracking state from the real entity. */
    public static void detachEntity(VehicleEntity vehicle) {
        if (vehicle instanceof EntityStickExtension stick) {
            stick.sable$setPlotPosition(null);
        }
        if (vehicle instanceof EntityMovementExtension movement) {
            movement.sable$setTrackingSubLevel(null);
        }
    }

    private static Vec3 localBasePosition(TurretBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new Vec3(
                pos.getX() + 0.5D,
                pos.getY() + TurretBlock.BASE_HEIGHT,
                pos.getZ() + 0.5D
        );
    }
}
