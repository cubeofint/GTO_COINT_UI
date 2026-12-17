package com.coint.ui;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Virtual/display items used by the COINT UI systems. */
public final class UiItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointUiMod.MOD_ID);

    /**
     * Display stack for privilege case rewards: one item with custom-model-data variants per
     * privilege tier (see {@code models/item/privilege_card*.json}).
     */
    public static final RegistryObject<Item> PRIVILEGE_CARD = ITEMS.register("privilege_card",
            () -> new Item(new Item.Properties().stacksTo(1)));

    private UiItems() {}
}
