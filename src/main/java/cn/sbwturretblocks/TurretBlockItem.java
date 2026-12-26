package cn.sbwturretblocks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class TurretBlockItem extends BlockItem {
    private final TurretKind kind;

    public TurretBlockItem(Block block, Properties properties, TurretKind kind) {
        super(block, properties);
        this.kind = kind;
    }

    public TurretKind kind() {
        return kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip." + TurretKind.MOD_ID + ".crew")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip." + TurretKind.MOD_ID + ".claim")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip." + TurretKind.MOD_ID + ".pack")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip." + TurretKind.MOD_ID + ".resupply")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip." + TurretKind.MOD_ID + ".logic")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
