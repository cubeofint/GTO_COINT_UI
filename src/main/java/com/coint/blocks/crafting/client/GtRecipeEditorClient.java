package com.coint.blocks.crafting.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point for the GT multiblock recipe editor. */
public final class GtRecipeEditorClient {
    private GtRecipeEditorClient() {}

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new GtRecipeEditorScreen());
    }
}
