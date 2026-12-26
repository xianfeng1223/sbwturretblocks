package cn.sbwturretblocks;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

public final class TurretBlocks {
    public static final String MOD_ID = TurretKind.MOD_ID;

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final Map<TurretKind, DeferredHolder<Block, TurretBlock>> TURRET_BLOCKS =
            new EnumMap<>(TurretKind.class);
    public static final Map<TurretKind, DeferredHolder<Item, TurretBlockItem>> TURRET_ITEMS =
            new EnumMap<>(TurretKind.class);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TurretBlockEntity>> TURRET_BLOCK_ENTITY;
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB;

    static {
        for (TurretKind kind : TurretKind.values()) {
            TurretBlocks.TURRET_BLOCKS.put(kind, BLOCKS.register(
                    kind.blockId(),
                    () -> new TurretBlock(kind, BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion())
            ));
        }

        TURRET_BLOCK_ENTITY = BLOCK_ENTITIES.register("turret", () ->
                BlockEntityType.Builder.of(TurretBlockEntity::new, turretBlockArray()).build(null));

        for (TurretKind kind : TurretKind.values()) {
            TURRET_ITEMS.put(kind, ITEMS.register(
                    kind.blockId(),
                    () -> new TurretBlockItem(TURRET_BLOCKS.get(kind).get(), new Item.Properties(), kind)
            ));
        }

        CREATIVE_TAB = CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MOD_ID))
                .icon(() -> new ItemStack(TURRET_ITEMS.get(TurretKind.LASER_TOWER).get()))
                .displayItems((parameters, output) ->
                        TURRET_ITEMS.values().forEach(holder -> output.accept(holder.get())))
                .build());
    }

    private TurretBlocks() {
    }

    private static Block[] turretBlockArray() {
        Block[] blocks = new Block[TurretKind.values().length];
        int i = 0;
        for (TurretKind kind : TurretKind.values()) {
            blocks[i++] = TURRET_BLOCKS.get(kind).get();
        }
        return blocks;
    }

    public static void register(IEventBus modBus) {
        // Blocks must be registered before the block entity type supplier is evaluated.
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        CREATIVE_TABS.register(modBus);
    }

    public static TurretBlock block(TurretKind kind) {
        return TURRET_BLOCKS.get(kind).get();
    }

    @Nullable
    public static TurretKind kindOf(Block block) {
        return block instanceof TurretBlock turretBlock ? turretBlock.kind() : null;
    }
}
