package com.coint.blocks.crafting.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point for the workbench recipe editor. */
public final class RecipeEditorClient {
    private RecipeEditorClient() {}

    public static void open() {
        open(9);
    }

    public static void open(int tier) {
        Minecraft minecraft = Minecraft.getInstance();
        // Commands run on the server thread; screen changes must happen on the client thread.
        minecraft.execute(() -> minecraft.setScreen(new RecipeEditorScreen(tier)));
    }
}
