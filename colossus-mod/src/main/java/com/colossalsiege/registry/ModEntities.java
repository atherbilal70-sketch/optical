package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.entity.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
    public static final EntityType<ColossusEntity> COLOSSUS = register("colossus",
            EntityType.Builder.create(ColossusEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8F, 2.1F).maxTrackingRange(10).trackingTickInterval(2));

    public static final EntityType<IronhideColossusEntity> IRONHIDE_COLOSSUS = register("ironhide_colossus",
            EntityType.Builder.create(IronhideColossusEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8F, 2.1F).maxTrackingRange(12).trackingTickInterval(2).makeFireImmune());

    public static final EntityType<BehemothColossusEntity> BEHEMOTH_COLOSSUS = register("behemoth_colossus",
            EntityType.Builder.create(BehemothColossusEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8F, 2.1F).maxTrackingRange(16).trackingTickInterval(2).makeFireImmune());

    public static final EntityType<ShifterColossusEntity> SHIFTER_COLOSSUS = register("shifter_colossus",
            EntityType.Builder.create(ShifterColossusEntity::new, SpawnGroup.MISC)
                    .dimensions(0.8F, 2.1F).maxTrackingRange(12).trackingTickInterval(1).disableSummon());

    public static final EntityType<GrappleHookEntity> GRAPPLE_HOOK = register("grapple_hook",
            EntityType.Builder.<GrappleHookEntity>create(GrappleHookEntity::new, SpawnGroup.MISC)
                    .dimensions(0.25F, 0.25F).maxTrackingRange(8).trackingTickInterval(1).disableSaving().disableSummon());

    public static final EntityType<ThunderSpearEntity> THUNDER_SPEAR = register("thunder_spear",
            EntityType.Builder.<ThunderSpearEntity>create(ThunderSpearEntity::new, SpawnGroup.MISC)
                    .dimensions(0.4F, 0.4F).maxTrackingRange(8).trackingTickInterval(1));

    public static final EntityType<BoulderEntity> BOULDER = register("boulder",
            EntityType.Builder.<BoulderEntity>create(BoulderEntity::new, SpawnGroup.MISC)
                    .dimensions(1.6F, 1.6F).maxTrackingRange(10).trackingTickInterval(1).disableSummon());

    private static <T extends net.minecraft.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        return Registry.register(Registries.ENTITY_TYPE, ColossalSiege.id(name), builder.build(name));
    }

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(COLOSSUS, AbstractColossusEntity.createColossusAttributes());
        FabricDefaultAttributeRegistry.register(IRONHIDE_COLOSSUS, AbstractColossusEntity.createColossusAttributes());
        FabricDefaultAttributeRegistry.register(BEHEMOTH_COLOSSUS, AbstractColossusEntity.createColossusAttributes());
        FabricDefaultAttributeRegistry.register(SHIFTER_COLOSSUS, AbstractColossusEntity.createColossusAttributes());
    }
}
