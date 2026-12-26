package cn.sbwturretblocks;

import com.atsuishio.superbwarfare.data.gun.AmmoConsumer;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.entity.vehicle.base.ArtilleryEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.AutoAimableEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.item.container.ContainerBlockItem;
import com.atsuishio.superbwarfare.tools.RangeTool;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * Server-side controller for a turret block.
 *
 * <p>The original Superb Warfare turret entity is kept as a private, non-world
 * virtual entity so all of its existing AI, aiming, firing, energy and ammo
 * logic keeps working without placing a real entity in the level. The block
 * entity only persists/presents it and supplies the small amount of extra
 * logic needed for the large, crew-operated guns that have no built-in
 * auto-aim.</p>
 *
 * <p>While a player is riding, this virtual entity is temporarily added to the
 * level so Superb Warfare's own seat and gun-control logic can run. It is
 * marked non-saving and removed as soon as all passengers dismount.</p>
 */
public class TurretBlockEntity extends BlockEntity {
    private static final String TAG_KIND = "TurretKind";
    private static final String TAG_ENTITY = "Entity";
    private static final String TAG_AUTO_MODE = "AutoMode";
    private static final String TAG_OWNER = "Owner";
    private static final String TAG_REAL_ENTITY_ACTIVE = "EntityActive";
    private static final String LEGACY_TAG_CREWED = "Crewed";

    /**
     * Marker placed on the temporary real entity used for riding or for Sable
     * moving-structure compatibility. Our Mixin makes entities carrying this
     * marker non-saving, so the block's stored NBT remains the single source of
     * truth across world saves.
     */
    public static final String CREW_ENTITY_TAG = "sbwturretblocks:crew_entity";
    public static final String CREW_ENTITY_POS_TAG = "sbwturretblocks:crew_pos";

    private static final double AUTO_RANGE_LIMIT = 128.0D;
    private static final double AIM_TOLERANCE_DEGREES = 2.0D;
    private static final boolean SABLE_AVAILABLE = ModList.get().isLoaded("sable");

    @Nullable
    private TurretKind kind;
    @Nullable
    private CompoundTag entityTag;
    @Nullable
    private VehicleEntity virtualEntity;
    @Nullable
    private Entity clientDisplay;

    private boolean autoMode;
    /**
     * True while the turret entity has been added to the level as a real
     * entity. This happens while a player is riding, and permanently while the
     * block is part of a Sable / Create: Aeronautics sub-level. The real entity
     * is marked non-saving; the block entity stores its NBT.
     */
    private boolean realEntityActive;
    private boolean entityHadInvulnerable;
    private boolean entityForcedInvulnerable;
    @Nullable
    private UUID owner;
    private int fireCooldown;
    private int scanCooldown;
    @Nullable
    private LivingEntity manualTarget;

    public TurretBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, TurretBlocks.kindOf(state.getBlock()));
    }

    public TurretBlockEntity(BlockPos pos, BlockState state, @Nullable TurretKind kind) {
        super(TurretBlocks.TURRET_BLOCK_ENTITY.get(), pos, state);
        this.kind = kind;
    }

    @Nullable
    public TurretKind kind() {
        return kind;
    }

    /**
     * Initialise a freshly placed block from the entity data stored in a
     * Superb Warfare container item/block entity.
     */
    public void initializeFromContainer(TurretKind newKind, @Nullable CompoundTag storedTag) {
        this.kind = newKind;
        this.entityTag = storedTag != null ? storedTag.copy() : null;
        this.autoMode = false;
        this.owner = null;
        this.manualTarget = null;
        this.clientDisplay = null;
        this.realEntityActive = false;
        this.entityForcedInvulnerable = false;
        if (this.virtualEntity != null) {
            this.virtualEntity.discard();
            this.virtualEntity = null;
        }
        this.setChanged();
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);

        if (kind != null) {
            tag.putString(TAG_KIND, kind.id());
        }
        tag.putBoolean(TAG_AUTO_MODE, autoMode);
        tag.putBoolean(TAG_REAL_ENTITY_ACTIVE, realEntityActive);
        if (owner != null) {
            tag.putUUID(TAG_OWNER, owner);
        }

        CompoundTag turretTag = saveTurretEntity();
        if (turretTag != null) {
            tag.put(TAG_ENTITY, turretTag);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);

        if (kind == null && tag.contains(TAG_KIND)) {
            kind = TurretKind.byEntityId(ResourceLocation.tryParse(tag.getString(TAG_KIND)));
        }
        if (tag.contains(TAG_ENTITY)) {
            entityTag = tag.getCompound(TAG_ENTITY).copy();
        }
        autoMode = tag.getBoolean(TAG_AUTO_MODE);
        realEntityActive = tag.getBoolean(TAG_REAL_ENTITY_ACTIVE)
                || tag.getBoolean(LEGACY_TAG_CREWED);
        if (tag.hasUUID(TAG_OWNER)) {
            owner = tag.getUUID(TAG_OWNER);
        }

        // Data was replaced (initial sync or a later block update): drop the
        // cached display entity so the renderer rebuilds it from the new data.
        if (clientDisplay != null) {
            clientDisplay = null;
        }
        if (virtualEntity != null) {
            virtualEntity.discard();
            virtualEntity = null;
        }
    }

    @Nullable
    private CompoundTag saveTurretEntity() {
        if (virtualEntity != null) {
            return copyEntityNbtForStorage(virtualEntity);
        }
        return entityTag != null ? entityTag.copy() : null;
    }

    /**
     * Copies the entity NBT without our temporary crew marker and without the
     * invulnerability override used only while a player is riding the real
     * entity. This keeps the saved block/container data equivalent to the
     * original turret's data.
     */
    private CompoundTag copyEntityNbtForStorage(VehicleEntity vehicle) {
        boolean hadCrewMarker = vehicle.getPersistentData().getBoolean(CREW_ENTITY_TAG);
        boolean hadCrewPos = vehicle.getPersistentData().contains(CREW_ENTITY_POS_TAG);
        boolean wasForcedInvulnerable = entityForcedInvulnerable && vehicle.isInvulnerable();

        if (hadCrewMarker) {
            vehicle.getPersistentData().remove(CREW_ENTITY_TAG);
        }
        if (hadCrewPos) {
            vehicle.getPersistentData().remove(CREW_ENTITY_POS_TAG);
        }
        if (wasForcedInvulnerable) {
            vehicle.setInvulnerable(entityHadInvulnerable);
        }

        CompoundTag copy;
        try {
            copy = vehicle.saveWithoutId(new CompoundTag());
        } finally {
            if (hadCrewMarker) {
                vehicle.getPersistentData().putBoolean(CREW_ENTITY_TAG, true);
            }
            if (hadCrewPos) {
                vehicle.getPersistentData().putLong(CREW_ENTITY_POS_TAG, worldPosition.asLong());
            }
            if (wasForcedInvulnerable) {
                vehicle.setInvulnerable(true);
            }
        }
        return copy;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithFullMetadata(registries);
    }

    // ------------------------------------------------------------------
    // Virtual Superb Warfare turret
    // ------------------------------------------------------------------

    @Nullable
    public VehicleEntity getOrCreateVirtualEntity() {
        if (virtualEntity != null) {
            return virtualEntity;
        }
        if (kind == null || level == null) {
            return null;
        }

        EntityType<?> type = EntityType.byString(kind.entityId().toString()).orElse(null);
        if (type == null) {
            return null;
        }

        Entity created = type.create(level);
        if (!(created instanceof VehicleEntity vehicle)) {
            if (created != null) {
                created.discard();
            }
            return null;
        }

        if (entityTag != null) {
            try {
                vehicle.load(entityTag.copy());
            } catch (RuntimeException exception) {
                SuperbWarfareTurretBlocks.LOGGER.warn("Failed to load stored {} turret data at {}",
                        kind.id(), worldPosition, exception);
            }
        }

        placeEntity(vehicle);
        vehicle.setNoGravity(true);
        vehicle.noPhysics = true;
        vehicle.setDeltaMovement(Vec3.ZERO);
        vehicle.setYRot(getBlockState().getValue(TurretBlock.FACING).toYRot());
        vehicle.setXRot(0.0F);
        vehicle.setOldPosAndRot();

        virtualEntity = vehicle;
        return vehicle;
    }

    private void placeEntity(VehicleEntity vehicle) {
        BlockState state = this.getBlockState();
        vehicle.setPos(
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + TurretBlock.BASE_HEIGHT,
                worldPosition.getZ() + 0.5D
        );
        if (state.hasProperty(TurretBlock.FACING)) {
            vehicle.setYRot(state.getValue(TurretBlock.FACING).toYRot());
        }
    }

    public void discardVirtualEntity() {
        if (virtualEntity != null) {
            if (SABLE_AVAILABLE) {
                SableCompat.detachEntity(virtualEntity);
            }
            if (virtualEntity.isAddedToLevel()) {
                virtualEntity.ejectPassengers();
                virtualEntity.getPersistentData().remove(CREW_ENTITY_TAG);
                if (entityForcedInvulnerable) {
                    virtualEntity.setInvulnerable(entityHadInvulnerable);
                }
            }
            virtualEntity.discard();
            virtualEntity = null;
        }
        realEntityActive = false;
        entityForcedInvulnerable = false;
        manualTarget = null;
    }

    private void anchorEntity(VehicleEntity vehicle) {
        vehicle.setPos(
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + TurretBlock.BASE_HEIGHT,
                worldPosition.getZ() + 0.5D
        );
        vehicle.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Makes sure the turret is a real, world-ticked entity. A non-null
     * {@code sableWorldBase} means the block currently lives in a Sable
     * sub-level; the entity is then spawned at the sub-level's world position
     * and registered with Sable's entity tracking so it moves with the ship.
     */
    @Nullable
    private VehicleEntity ensureRealEntity(ServerLevel serverLevel, @Nullable Vec3 sableWorldBase) {
        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null) {
            return null;
        }
        if (vehicle.isAddedToLevel()) {
            if (sableWorldBase != null && SABLE_AVAILABLE) {
                SableCompat.syncEntity(this, vehicle);
            }
            return vehicle;
        }

        boolean hadInvulnerable = vehicle.isInvulnerable();
        vehicle.getPersistentData().putBoolean(CREW_ENTITY_TAG, true);
        vehicle.getPersistentData().putLong(CREW_ENTITY_POS_TAG, worldPosition.asLong());
        vehicle.setInvulnerable(true);
        vehicle.setNoGravity(true);
        vehicle.noPhysics = true;
        vehicle.setDeltaMovement(Vec3.ZERO);
        if (sableWorldBase != null) {
            vehicle.setPos(sableWorldBase);
        } else {
            anchorEntity(vehicle);
        }

        if (!serverLevel.addFreshEntity(vehicle)) {
            vehicle.getPersistentData().remove(CREW_ENTITY_TAG);
            vehicle.setInvulnerable(hadInvulnerable);
            return null;
        }

        entityHadInvulnerable = hadInvulnerable;
        entityForcedInvulnerable = !hadInvulnerable;
        realEntityActive = true;
        if (sableWorldBase != null && SABLE_AVAILABLE) {
            SableCompat.syncEntity(this, vehicle);
        }
        this.setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        return vehicle;
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (kind == null) {
            kind = TurretBlocks.kindOf(state.getBlock());
            if (kind == null) {
                return;
            }
        }

        // Real entities are deliberately not saved. Clean up references that
        // were removed externally, and drop a stale active flag after reload.
        if (virtualEntity != null && virtualEntity.isRemoved()) {
            virtualEntity = null;
            realEntityActive = false;
            entityForcedInvulnerable = false;
            this.setChanged();
            serverLevel.sendBlockUpdated(pos, state, state, 3);
        }
        if (realEntityActive && (virtualEntity == null || !virtualEntity.isAddedToLevel())) {
            realEntityActive = false;
            entityForcedInvulnerable = false;
            this.setChanged();
            serverLevel.sendBlockUpdated(pos, state, state, 3);
        }

        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null) {
            return;
        }

        // Create: Aeronautics (Sable) moves blocks inside sub-level plots. In
        // that case use a real SBW entity registered with Sable's tracking, so
        // its world position and the turret's targeting/projectiles move with
        // the structure instead of staying at the plot coordinates.
        Vec3 sableWorldBase = SABLE_AVAILABLE ? SableCompat.worldBasePosition(this) : null;
        boolean sable = sableWorldBase != null;

        if (sable && !vehicle.isAddedToLevel()) {
            vehicle = ensureRealEntity(serverLevel, sableWorldBase);
            if (vehicle == null) {
                return;
            }
        }

        if (vehicle.isAddedToLevel()) {
            if (!realEntityActive) {
                realEntityActive = true;
                this.setChanged();
                serverLevel.sendBlockUpdated(pos, state, state, 3);
            }
            vehicle.getPersistentData().putLong(CREW_ENTITY_POS_TAG, pos.asLong());

            if (sable && SABLE_AVAILABLE) {
                // Sable owns the entity's world transform while it is in the
                // sub-level. Re-apply tracking and the ship-aligned base yaw.
                SableCompat.syncEntity(this, vehicle);
            } else {
                if (SABLE_AVAILABLE) {
                    SableCompat.detachEntity(vehicle);
                }
                anchorEntity(vehicle);
            }
            vehicle.noPhysics = true;
            vehicle.setNoGravity(true);
            if (entityForcedInvulnerable) {
                vehicle.setInvulnerable(true);
            }

            if (!sable && vehicle.getPassengers().isEmpty()) {
                // Not on a moving structure and everyone has left: go back to
                // the block-only virtual turret.
                convertBackToVirtual(serverLevel, pos, state);
                return;
            }

            if (!(vehicle instanceof AutoAimableEntity) && vehicle.getPassengers().isEmpty()) {
                tickManualAuto(serverLevel, vehicle);
            }

            syncActiveState(serverLevel, pos, state);
            if (serverLevel.getGameTime() % 20L == 0L) {
                this.setChanged();
            }
            return;
        }

        // Normal path: the turret entity exists only in memory and is ticked
        // from this block entity ticker.
        placeEntity(vehicle);
        vehicle.setDeltaMovement(Vec3.ZERO);
        vehicle.noPhysics = true;

        try {
            vehicle.tick();
        } catch (RuntimeException exception) {
            SuperbWarfareTurretBlocks.LOGGER.error("Turret block {} at {} failed to tick; removing it",
                    kind, pos, exception);
            this.discardVirtualEntity();
            serverLevel.removeBlock(pos, false);
            return;
        }

        anchorEntity(vehicle);

        if (vehicle.isRemoved()) {
            this.discardVirtualEntity();
            return;
        }

        if (!(vehicle instanceof AutoAimableEntity) && vehicle.getFirstPassenger() == null) {
            tickManualAuto(serverLevel, vehicle);
        }

        syncActiveState(serverLevel, pos, state);

        if (serverLevel.getGameTime() % 20L == 0L) {
            this.setChanged();
        }
    }

    private void syncActiveState(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.hasProperty(TurretBlock.ACTIVE)
                && state.getValue(TurretBlock.ACTIVE) != isTurretActive()) {
            BlockState newState = state.setValue(TurretBlock.ACTIVE, isTurretActive());
            level.setBlock(pos, newState, Block.UPDATE_ALL);
            level.sendBlockUpdated(pos, newState, newState, Block.UPDATE_ALL);
        }
    }

    // ------------------------------------------------------------------
    // Interaction
    // ------------------------------------------------------------------

    /**
     * Handles shift + empty-hand on the block. Auto-aim towers use their
     * original claim/toggle interaction; the large guns get a small automatic
     * fire mode for when no player is sitting in them.
     */
    public InteractionResult claimOrToggleAuto(Player player) {
        if (level == null || level.isClientSide) {
            return InteractionResult.PASS;
        }

        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null) {
            return InteractionResult.PASS;
        }

        if (vehicle instanceof AutoAimableEntity auto) {
            UUID existingOwner = auto.getOwnerUUID();
            if (existingOwner != null && !existingOwner.equals(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.sbwturretblocks.not_owner"), true);
                return InteractionResult.FAIL;
            }
            InteractionResult result = auto.interact(player, InteractionHand.MAIN_HAND);
            if (result.consumesAction()) {
                this.setChanged();
            }
            return result;
        }

        if (owner != null && !owner.equals(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.sbwturretblocks.not_owner"), true);
            return InteractionResult.FAIL;
        }

        if (owner == null) {
            owner = player.getUUID();
        }
        autoMode = !autoMode;
        manualTarget = null;
        player.displayClientMessage(Component.translatable(autoMode
                ? "message.sbwturretblocks.auto_on"
                : "message.sbwturretblocks.auto_off"), true);
        this.setChanged();
        return InteractionResult.SUCCESS;
    }

    public boolean isTurretActive() {
        if (virtualEntity instanceof AutoAimableEntity auto) {
            return auto.getActive();
        }
        return autoMode;
    }

    public boolean isEntityActive() {
        return realEntityActive;
    }

    /** The real entity currently managed by this block, if any. */
    @Nullable
    VehicleEntity managedEntity() {
        return virtualEntity;
    }

    /** True while at least one player is riding the turret's real entity. */
    public boolean hasPassengers() {
        return virtualEntity != null && !virtualEntity.getPassengers().isEmpty();
    }

    /**
     * Sits the player in the turret. For this the original Superb Warfare
     * entity has to briefly be added to the level, because Minecraft can only
     * carry passengers on entities and SBW's own seat/gun-control code expects
     * that entity to be present. The entity inherits the block's stored NBT,
     * is never saved, and is removed again as soon as every player has
     * dismounted (unless Sable keeps it alive to move with a ship).
     */
    public InteractionResult mountPlayer(Player player, InteractionHand hand) {
        if (level == null || level.isClientSide || kind == null || player.isSpectator() || player.isCrouching()) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null || vehicle.isRemoved() || vehicle.getMaxPassengers() <= 0 || vehicle.isWreck()) {
            return InteractionResult.PASS;
        }

        Vec3 sableWorldBase = SABLE_AVAILABLE ? SableCompat.worldBasePosition(this) : null;
        boolean sable = sableWorldBase != null;
        if (!vehicle.isAddedToLevel()) {
            vehicle = ensureRealEntity(serverLevel, sableWorldBase);
            if (vehicle == null) {
                return InteractionResult.FAIL;
            }
        }

        InteractionResult result;
        try {
            // Uses SBW's original seat rules: max passengers, team checks,
            // driver handling, etc.
            result = vehicle.interact(player, hand);
        } catch (RuntimeException exception) {
            SuperbWarfareTurretBlocks.LOGGER.warn("Could not mount player on turret block {} at {}",
                    kind, worldPosition, exception);
            if (!sable && vehicle.getPassengers().isEmpty()) {
                convertBackToVirtual(serverLevel, worldPosition, getBlockState());
            }
            return InteractionResult.FAIL;
        }

        if (!sable && vehicle.getPassengers().isEmpty()) {
            // Nobody actually mounted (no free seat, blocked by team rules,
            // etc.) - restore the block-only virtual turret.
            convertBackToVirtual(serverLevel, worldPosition, getBlockState());
        }
        return result;
    }

    private void convertBackToVirtual(ServerLevel level, BlockPos pos, BlockState state) {
        if (virtualEntity != null) {
            if (SABLE_AVAILABLE) {
                SableCompat.detachEntity(virtualEntity);
            }
            entityTag = copyEntityNbtForStorage(virtualEntity);
            if (virtualEntity.isAddedToLevel()) {
                virtualEntity.ejectPassengers();
                virtualEntity.getPersistentData().remove(CREW_ENTITY_TAG);
                if (entityForcedInvulnerable) {
                    virtualEntity.setInvulnerable(entityHadInvulnerable);
                }
            }
            virtualEntity.discard();
            virtualEntity = null;
        }

        realEntityActive = false;
        entityForcedInvulnerable = false;
        manualTarget = null;
        this.setChanged();
        level.sendBlockUpdated(pos, state, state, 3);
    }

    /**
     * Allows a player to supply ammunition or energy while sneaking and
     * holding a suitable item. Ammunition is taken from the player's inventory
     * through Superb Warfare's own gun-data reload path; energy is transferred
     * from any item exposing NeoForge's item energy capability.
     */
    public boolean tryReloadOrCharge(Player player, ItemStack held) {
        if (level == null || level.isClientSide || held.isEmpty()) {
            return false;
        }
        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null) {
            return false;
        }

        try {
            if (tryReloadAmmo(vehicle, player, held)) {
                this.setChanged();
                return true;
            }
            if (tryChargeEnergy(vehicle, player, held)) {
                this.setChanged();
                return true;
            }
        } catch (RuntimeException exception) {
            SuperbWarfareTurretBlocks.LOGGER.warn("Could not resupply turret block {} at {}",
                    kind, worldPosition, exception);
        }
        return false;
    }

    private boolean tryReloadAmmo(VehicleEntity vehicle, Player player, ItemStack held) {
        for (GunData gunData : vehicle.getGunDataMap().values()) {
            int magazine = gunData.get(GunProp.MAGAZINE);
            if (magazine <= 0 || gunData.ammo.get() >= magazine) {
                continue;
            }

            List<AmmoConsumer> consumers = gunData.get(GunProp.AMMO_CONSUMER);
            for (int i = 0; i < consumers.size(); i++) {
                if (!consumers.get(i).isAmmoItem(held)) {
                    continue;
                }
                if (gunData.countBackupAmmo(player) <= 0) {
                    continue;
                }
                // Make the held ammunition the selected type before asking
                // Superb Warfare to do its normal magazine reload.
                gunData.selectedAmmoType.set(i);
                gunData.reloadAmmo(player);
                player.displayClientMessage(
                        Component.translatable("message.sbwturretblocks.ammo_loaded"), true);
                return true;
            }
        }
        return false;
    }

    private boolean tryChargeEnergy(VehicleEntity vehicle, Player player, ItemStack held) {
        IEnergyStorage source = held.getCapability(Capabilities.EnergyStorage.ITEM);
        if (source == null) {
            return false;
        }
        IEnergyStorage target = vehicle.getEnergyStorage();
        int available = source.extractEnergy(source.getEnergyStored(), true);
        if (available <= 0) {
            return false;
        }
        int accepted = target.receiveEnergy(available, false);
        if (accepted <= 0) {
            return false;
        }
        source.extractEnergy(accepted, false);
        player.displayClientMessage(
                Component.translatable("message.sbwturretblocks.energy_charged"), true);
        return true;
    }

    @Nullable
    public ItemStack makePackedContainer() {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        VehicleEntity vehicle = getOrCreateVirtualEntity();
        if (vehicle == null) {
            return ItemStack.EMPTY;
        }

        // Do not let our temporary no-save marker or invulnerability override
        // leak into the Superb Warfare container item's entity data.
        boolean hadCrewMarker = vehicle.getPersistentData().getBoolean(CREW_ENTITY_TAG);
        boolean hadCrewPos = vehicle.getPersistentData().contains(CREW_ENTITY_POS_TAG);
        boolean wasForcedInvulnerable = entityForcedInvulnerable && vehicle.isInvulnerable();
        if (hadCrewMarker) {
            vehicle.getPersistentData().remove(CREW_ENTITY_TAG);
        }
        if (hadCrewPos) {
            vehicle.getPersistentData().remove(CREW_ENTITY_POS_TAG);
        }
        if (wasForcedInvulnerable) {
            vehicle.setInvulnerable(entityHadInvulnerable);
        }
        try {
            return ContainerBlockItem.createInstance(vehicle);
        } finally {
            if (hadCrewMarker) {
                vehicle.getPersistentData().putBoolean(CREW_ENTITY_TAG, true);
            }
            if (hadCrewPos) {
                vehicle.getPersistentData().putLong(CREW_ENTITY_POS_TAG, worldPosition.asLong());
            }
            if (wasForcedInvulnerable) {
                vehicle.setInvulnerable(true);
            }
        }
    }

    // ------------------------------------------------------------------
    // Crewed artillery auto-fire
    // ------------------------------------------------------------------

    private void tickManualAuto(ServerLevel level, VehicleEntity vehicle) {
        if (!autoMode) {
            manualTarget = null;
            return;
        }
        if (fireCooldown > 0) {
            fireCooldown--;
        }
        if (vehicle.isWreck()) {
            manualTarget = null;
            return;
        }

        String weaponName = "Main";
        GunData gunData = vehicle.getGunData(weaponName);
        if (gunData == null) {
            return;
        }

        double range = Math.min(Math.max(gunData.get(GunProp.RANGE), 8), AUTO_RANGE_LIMIT);
        if (--scanCooldown <= 0 || !isCurrentTargetValid(level, range)) {
            scanCooldown = 5;
            manualTarget = findManualTarget(level, vehicle, range);
        }
        if (manualTarget == null) {
            return;
        }

        boolean energyGun = kind == TurretKind.ANNIHILATOR;
        int energyCost = gunData.get(GunProp.AMMO_COST_PER_SHOOT);
        if (energyGun) {
            if (vehicle.getEnergy() <= energyCost) {
                return;
            }
        } else if (vehicle.getAmmoCount(weaponName) <= 0) {
            return;
        }

        Vec3 shootPos = vehicle.getShootPos(weaponName, 1.0F);
        Vec3 targetPos = manualTarget.getBoundingBox().getCenter();
        Vec3 aimVector;
        if (energyGun) {
            aimVector = targetPos.subtract(shootPos);
        } else {
            aimVector = RangeTool.calculateFiringSolution(
                    shootPos,
                    targetPos,
                    manualTarget.getDeltaMovement(),
                    vehicle.getProjectileVelocity(weaponName),
                    vehicle.getProjectileGravity(weaponName));
            if (aimVector == null) {
                aimVector = targetPos.subtract(shootPos);
            }
        }
        if (aimVector.lengthSqr() < 1.0E-6D) {
            return;
        }

        Vec3 normalizedAim = aimVector.normalize();
        if (vehicle instanceof ArtilleryEntity artillery) {
            artillery.setLockTurret(false);
            artillery.setShootVec(new Vector3f(
                    (float) normalizedAim.x,
                    (float) normalizedAim.y,
                    (float) normalizedAim.z));
        }

        Vec3 actual = vehicle.getShootVec(weaponName, 1.0F);
        if (actual == null || actual.lengthSqr() < 1.0E-6D) {
            return;
        }
        double dot = Math.max(-1.0D, Math.min(1.0D, actual.normalize().dot(normalizedAim)));
        if (dot < Math.cos(Math.toRadians(AIM_TOLERANCE_DEGREES)) || fireCooldown > 0) {
            return;
        }

        int rpm = Math.max(1, vehicle.vehicleWeaponRpm(weaponName));
        int fireInterval = Math.max(1, (int) Math.ceil(20.0D / (rpm / 60.0D)));

        if (energyGun) {
            if (vehicle.getChargeProgress() < 1.0F) {
                return;
            }
            vehicle.vehicleShoot(null, weaponName, targetPos);
            fireCooldown = fireInterval;
        } else if (vehicle.getAmmoCount(weaponName) > 0) {
            vehicle.vehicleShoot(null, weaponName, targetPos);
            fireCooldown = fireInterval;
        }
    }

    private boolean isCurrentTargetValid(ServerLevel level, double range) {
        if (manualTarget == null) {
            return false;
        }
        if (!manualTarget.isAlive() || manualTarget.isSpectator()) {
            return false;
        }
        if (virtualEntity == null) {
            return false;
        }
        return manualTarget.distanceToSqr(virtualEntity) <= range * range
                && isHostile(level, manualTarget);
    }

    @Nullable
    private LivingEntity findManualTarget(ServerLevel level, VehicleEntity vehicle, double range) {
        Vec3 center = vehicle.getBoundingBox().getCenter();
        AABB search = new AABB(center, center).inflate(range);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                search,
                entity -> isHostile(level, entity));
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        Vec3 shootPos = vehicle.getShootPos("Main", 1.0F);
        for (LivingEntity candidate : candidates) {
            if (kind == TurretKind.ANNIHILATOR) {
                Vec3 target = candidate.getBoundingBox().getCenter();
                HitResult clip = level.clip(new ClipContext(
                        shootPos, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, vehicle));
                if (clip.getType() == HitResult.Type.BLOCK) {
                    continue;
                }
            }
            double distance = candidate.distanceToSqr(vehicle);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private boolean isHostile(ServerLevel level, LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        return entity instanceof Enemy;
    }

    // ------------------------------------------------------------------
    // Client display entity (used only by the block entity renderer)
    // ------------------------------------------------------------------

    @Nullable
    public Entity getClientDisplay(BlockState state) {
        if (level == null || !level.isClientSide) {
            return null;
        }
        if (clientDisplay == null) {
            if (kind == null) {
                kind = TurretBlocks.kindOf(state.getBlock());
            }
            if (kind == null) {
                return null;
            }
            EntityType<?> type = EntityType.byString(kind.entityId().toString()).orElse(null);
            if (type == null) {
                return null;
            }
            Entity created = type.create(level);
            if (created == null) {
                return null;
            }
            if (entityTag != null) {
                try {
                    created.load(entityTag.copy());
                } catch (RuntimeException exception) {
                    SuperbWarfareTurretBlocks.LOGGER.warn("Failed to load {} turret display data at {}",
                            kind.id(), worldPosition, exception);
                }
            }
            clientDisplay = created;
        }

        clientDisplay.setPos(
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + TurretBlock.BASE_HEIGHT,
                worldPosition.getZ() + 0.5D);
        clientDisplay.setYRot(state.getValue(TurretBlock.FACING).toYRot());
        clientDisplay.setXRot(0.0F);
        clientDisplay.setDeltaMovement(Vec3.ZERO);
        clientDisplay.setOldPosAndRot();
        clientDisplay.tickCount = (int) (level.getGameTime() & 0x7FFFFFFFL);
        return clientDisplay;
    }
}
