package cn.sbwturretblocks;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(SuperbWarfareTurretBlocks.MOD_ID)
public final class SuperbWarfareTurretBlocks {
    public static final String MOD_ID = TurretKind.MOD_ID;
    public static final Logger LOGGER = LogUtils.getLogger();

    public SuperbWarfareTurretBlocks(IEventBus modBus, ModContainer modContainer) {
        TurretBlocks.register(modBus);
    }
}
