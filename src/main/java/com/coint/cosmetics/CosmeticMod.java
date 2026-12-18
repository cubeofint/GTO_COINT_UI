package com.coint.cosmetics;

import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.item.ArcanaHeadCosmetic;
import com.coint.cosmetics.item.ChrisAntlers;
import com.coint.cosmetics.item.CointThermovisor;
import com.coint.cosmetics.item.CointVisor;
import com.coint.cosmetics.item.CatPet;
import com.coint.cosmetics.item.Drakosha;
import com.coint.cosmetics.item.DroneBackpack;
import com.coint.cosmetics.item.FireAura;
import com.coint.cosmetics.item.FoxEars;
import com.coint.cosmetics.item.FoxTail;
import com.coint.cosmetics.item.MedalTrainee;
import com.coint.cosmetics.item.MedalVariation;
import com.coint.cosmetics.item.RespiratorHomyak;
import com.coint.cosmetics.item.RobotValera;
import com.coint.cosmetics.item.SnowAura;
import com.coint.cosmetics.item.SparkAura;
import com.coint.cosmetics.item.ValkyrieWings;
import com.coint.cosmetics.item.WinterFox;
import com.coint.cosmetics.item.WinterWings;
import com.coint.cosmetics.item.WhiteWinterScarf;
import com.coint.cosmetics.item.WrenchLegs;
import com.coint.cosmetics.network.CosmeticNetwork;
import com.coint.cosmetics.particle.CosmeticParticles;
import com.coint.cosmetics.sound.CosmeticSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CosmeticMod {
    public static final String MOD_ID = "coint_cosmetics";
    public static final Logger LOGGER = LoggerFactory.getLogger("COINT:Cosmetics");

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<Item> MEDAL_TRAINEE = ITEMS.register("medal_trainee",
            () -> new MedalTrainee(new Item.Properties().stacksTo(1)));

    // Same geometry/UV as the trainee medal, different texture per staff rank.
    public static final RegistryObject<Item> MEDAL_ADMIN = ITEMS.register("medal_admin",
            () -> new MedalVariation(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MEDAL_MODERATOR = ITEMS.register("medal_moderator",
            () -> new MedalVariation(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MEDAL_HELPER = ITEMS.register("medal_helper",
            () -> new MedalVariation(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MEDAL_CURATOR = ITEMS.register("medal_curator",
            () -> new MedalVariation(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MEDAL_GLMOD = ITEMS.register("medal_glmod",
            () -> new MedalVariation(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SNOW_AURA = ITEMS.register("snow_aura",
            () -> new SnowAura(new Item.Properties().stacksTo(1)));

    // Arcana Lite: donate head cosmetics and auras.
    public static final RegistryObject<Item> DEMON_HORNS = ITEMS.register("demon_horns",
            () -> new ArcanaHeadCosmetic(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> HALO = ITEMS.register("halo",
            () -> new ArcanaHeadCosmetic(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ICE_CROWN = ITEMS.register("ice_crown",
            () -> new ArcanaHeadCosmetic(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ROYAL_CROWN = ITEMS.register("royal_crown",
            () -> new ArcanaHeadCosmetic(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> FIRE_AURA = ITEMS.register("fire_aura",
            () -> new FireAura(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SPARK_AURA = ITEMS.register("spark_aura",
            () -> new SparkAura(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> WINTER_WINGS = ITEMS.register("winter_wings",
            () -> new WinterWings(new Item.Properties().stacksTo(1)));

    // Same geo/animation, different texture: the id drives textures/models/<id>.png.
    public static final RegistryObject<Item> WINTER_WINGS_RED_WHITE = ITEMS.register("winter_wings_krasnoe_i_beloe",
            () -> new WinterWings(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> WINTER_WINGS_BLACK_TEAL = ITEMS.register("winter_wings_black_and_teal",
            () -> new WinterWings(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> VALKYRIE_WINGS = ITEMS.register("valkyrie_wings",
            () -> new ValkyrieWings(new Item.Properties().stacksTo(1)));

    // Drone pack by Weaver's Cosmetics (Weaver_66), reworked for COINT. Free cosmetic.
    public static final RegistryObject<Item> DRONE_BACKPACK = ITEMS.register("drone_backpack",
            () -> new DroneBackpack(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> WINTER_FOX = ITEMS.register("winter_fox",
            () -> new WinterFox(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> DRAKOSHA = ITEMS.register("drakosha",
            () -> new Drakosha(new Item.Properties().stacksTo(1)));

    // COINT cats: Ryzhik the Maine Coon and five colourways (shared rig/animations, per-cat atlas).
    public static final RegistryObject<Item> CAT_RYZHIK = ITEMS.register("ryzhik",
            () -> new CatPet(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CAT_BARSIK = ITEMS.register("barsik",
            () -> new CatPet(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CAT_DYMOK = ITEMS.register("dymok",
            () -> new CatPet(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CAT_VASKA = ITEMS.register("vaska",
            () -> new CatPet(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CAT_UGOLEK = ITEMS.register("ugolek",
            () -> new CatPet(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CAT_SNEZHOK = ITEMS.register("snezhok",
            () -> new CatPet(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> FOX_EARS = ITEMS.register("fox_ears",
            () -> new FoxEars(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> FOX_TAIL = ITEMS.register("fox_tail",
            () -> new FoxTail(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> WHITE_WINTER_SCARF = ITEMS.register("white_winter_scarf",
            () -> new WhiteWinterScarf(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> CHRIS_ANTLERS = ITEMS.register("chris_antlers",
            () -> new ChrisAntlers(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> ROBOT_VALERA = ITEMS.register("robot_valera",
            () -> new RobotValera(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> WRENCH_LEGS = ITEMS.register("wrench_legs",
            () -> new WrenchLegs(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> COINT_VISOR = ITEMS.register("coint_visor",
            () -> new CointVisor(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> COINT_THERMOVIZOR = ITEMS.register("coint_thermovisor",
            () -> new CointThermovisor(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> RESPIRATOR_HOMYAK = ITEMS.register("respirator_homyak",
            () -> new RespiratorHomyak(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<CreativeModeTab> COSMETIC_TAB = TABS.register("cosmetic",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MOD_ID))
                    .icon(() -> new ItemStack(MEDAL_TRAINEE.get()))
                    // Cosmetics are managed only through /cointcosmetics. Keep the tab empty so
                    // EMI/NEI cannot list the raw models as obtainable items.
                    .displayItems((params, output) -> { })
                    .build());

    /** Called from {@code CointUiMod}: registers items/tabs/particles/sounds on the shared bus. */
    public static void init(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        CosmeticParticles.PARTICLES.register(modEventBus);
        CosmeticSounds.SOUNDS.register(modEventBus);

        CosmeticNetwork.register();
        com.coint.cosmetics.event.CosmeticPermissionSetup.register();

        LOGGER.info("COINT Cosmetics loaded!");
    }

    /** All registered items that can be worn as a cosmetic. */
    public static java.util.List<Item> allCosmetics() {
        return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValues().stream()
                .filter(item -> item instanceof CosmeticItem)
                .toList();
    }

    /** Looks up a cosmetic item by its registry path, e.g. {@code medal_trainee}. */
    public static java.util.Optional<Item> getCosmeticById(String id) {
        return allCosmetics().stream()
                .filter(item -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item).getPath().equals(id))
                .findFirst();
    }
}
