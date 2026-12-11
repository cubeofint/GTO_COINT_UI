package com.coint.blocks.crafting.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point for the GT multiblock recipe editor. */
public final class GtRecipeEditorClient {
    private GtRecipeEditorClient() {}

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        // Commands run on the server thread; screen changes must happen on the client thread.
        minecraft.execute(() -> minecraft.setScreen(new GtRecipeEditorScreen()));
    }
}
