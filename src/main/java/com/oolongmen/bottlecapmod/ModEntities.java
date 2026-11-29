package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * 实体类型注册。10 种瓶盖共用同一个实体类型，
 * 具体是哪一种由实体里携带的 ItemStack 决定。
 */
public final class ModEntities {

    public static final EntityType<BottleCapEntity> BOTTLE_CAP = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            BottleCapMod.id("bottle_cap"),
            EntityType.Builder
                    .<BottleCapEntity>of((type, level) -> new BottleCapEntity(type, level), MobCategory.MISC)
                    .sized(0.375F, 0.375F)
                    .clientTrackingRange(6)
                    .build("bottle_cap")
    );

    private ModEntities() {
    }

    /** 触发类加载，静态字段本身完成注册。 */
    public static void register() {
    }
}
