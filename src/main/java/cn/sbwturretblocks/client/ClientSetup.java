package cn.sbwturretblocks.client;

import cn.sbwturretblocks.TurretBlocks;
import cn.sbwturretblocks.TurretKind;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = TurretKind.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                TurretBlocks.TURRET_BLOCK_ENTITY.get(),
                TurretBlockRenderer::new);
    }
}
