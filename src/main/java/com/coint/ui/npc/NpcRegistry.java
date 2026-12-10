package com.coint.ui.npc;

import com.coint.ui.CointUiMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Entity type registration for the quest NPC. */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NpcRegistry {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, CointUiMod.MOD_ID);

    public static final RegistryObject<EntityType<NpcEntity>> NPC =
            ENTITIES.register("npc", () -> EntityType.Builder
                    .of(NpcEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .updateInterval(10)
                    .build("npc"));

    public static final RegistryObject<EntityType<TextLabelEntity>> TEXT_LABEL =
            ENTITIES.register("text_label", () -> EntityType.Builder
                    .of(TextLabelEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .build("text_label"));

    public static final RegistryObject<EntityType<com.coint.ui.leaderboard.LeaderboardScreenEntity>> LEADERBOARD =
            ENTITIES.register("leaderboard", () -> EntityType.Builder
                    .of(com.coint.ui.leaderboard.LeaderboardScreenEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .clientTrackingRange(12)
                    .updateInterval(20)
                    .build("leaderboard"));

    private NpcRegistry() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(NPC.get(), NpcEntity.createAttributes().build());
    }
}
