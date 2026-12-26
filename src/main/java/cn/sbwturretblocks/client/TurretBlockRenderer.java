package cn.sbwturretblocks.client;

import cn.sbwturretblocks.TurretBlock;
import cn.sbwturretblocks.TurretBlockEntity;
import cn.sbwturretblocks.TurretKind;
import cn.sbwturretblocks.SuperbWarfareTurretBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders the original Superb Warfare turret model on top of our block by
 * asking the entity renderer registered by Superb Warfare to draw our private
 * client-side display entity. While a player is riding, the block's temporary
 * real SBW entity is rendered by its own normal entity renderer instead, so
 * the display entity is skipped to avoid drawing the turret twice.
 */
public class TurretBlockRenderer implements BlockEntityRenderer<TurretBlockEntity> {
    private static boolean loggedFailure;

    public TurretBlockRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void render(TurretBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        TurretKind kind = blockEntity.kind();
        if (kind == null || blockEntity.isEntityActive()) {
            return;
        }

        BlockState state = blockEntity.getBlockState();
        Entity display;
        try {
            display = blockEntity.getClientDisplay(state);
        } catch (RuntimeException exception) {
            logFailureOnce(blockEntity, exception);
            return;
        }
        if (display == null) {
            return;
        }

        EntityRenderer renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(display);
        if (renderer == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, TurretBlock.BASE_HEIGHT, 0.5D);
        poseStack.scale(kind.renderScale(), kind.renderScale(), kind.renderScale());
        try {
            renderer.render(display, display.getYRot(), partialTick, poseStack, bufferSource, packedLight);
        } catch (RuntimeException exception) {
            logFailureOnce(blockEntity, exception);
        } finally {
            poseStack.popPose();
        }
    }

    private static void logFailureOnce(TurretBlockEntity blockEntity, RuntimeException exception) {
        if (!loggedFailure) {
            loggedFailure = true;
            SuperbWarfareTurretBlocks.LOGGER.warn(
                    "Could not render turret block model at {}; the pedestal block model is still shown",
                    blockEntity.getBlockPos(), exception);
        }
    }
}
