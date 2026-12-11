package com.coint.blocks.crafting.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point for the workbench recipe editor. */
public final class RecipeEditorClient {
    private RecipeEditorClient() {}

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new RecipeEditorScreen());
    }
}
