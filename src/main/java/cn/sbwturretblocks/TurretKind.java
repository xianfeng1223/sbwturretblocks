package cn.sbwturretblocks;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * The Superb Warfare stationary turrets that a packed turret container can hold.
 *
 * <p>Type 63 rocket truck, TOW tripod and mortar are intentionally excluded: they are
 * crew-operated / reloadable field systems rather than fixed turrets.</p>
 */
public enum TurretKind {
    LASER_TOWER("laser_tower", "laser_tower_icon", 1.0F),
    HPJ_11("hpj_11", "hpj_11_icon", 1.0F),
    WAVEFORCE_TOWER("waveforce_tower", "waveforce_tower_icon", 1.0F),
    MK_42("mk_42", "mk_42_icon", 1.0F),
    MLE_1934("mle_1934", "mle_1934_icon", 1.0F),
    BL_132("bl_132", "bl_132_icon", 1.0F),
    ANNIHILATOR("annihilator", "annihilator_icon", 1.0F);

    public static final String MOD_ID = "sbwturretblocks";
    public static final String SBW_NAMESPACE = "superbwarfare";

    private static final Map<ResourceLocation, TurretKind> BY_ENTITY = new HashMap<>();

    static {
        for (TurretKind kind : values()) {
            BY_ENTITY.put(kind.entityId, kind);
        }
    }

    private final String id;
    private final ResourceLocation entityId;
    private final String iconTexture;
    private final float renderScale;

    TurretKind(String id, String iconTexture, float renderScale) {
        this.id = id;
        this.entityId = ResourceLocation.fromNamespaceAndPath(SBW_NAMESPACE, id);
        this.iconTexture = iconTexture;
        this.renderScale = renderScale;
    }

    /** Registry path used for our block, item and block entity data. */
    public String id() {
        return id;
    }

    public String blockId() {
        return id + "_block";
    }

    public ResourceLocation entityId() {
        return entityId;
    }

    /** Superb Warfare vehicle icon texture path, e.g. mk_42_icon. */
    public String iconTexture() {
        return iconTexture;
    }

    /**
     * Render scale of the original turret model. Always 1.0: the block renders
     * at exactly the same size as the original Superb Warfare entity.
     */
    public float renderScale() {
        return renderScale;
    }

    public String blockTranslationKey() {
        return "block." + MOD_ID + "." + blockId();
    }

    @Nullable
    public static TurretKind byEntityId(ResourceLocation id) {
        return BY_ENTITY.get(id);
    }

    @Nullable
    public static TurretKind byEntityType(EntityType<?> type) {
        return BY_ENTITY.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }
}
