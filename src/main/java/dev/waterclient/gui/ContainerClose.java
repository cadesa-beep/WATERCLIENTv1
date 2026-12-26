package dev.waterclient.gui;

import dev.waterclient.config.Config;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

/** Adds a button that hides a container screen without telling the server it was closed. */
public final class ContainerClose {
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!Config.on("container.close") || !(screen instanceof AbstractContainerScreen<?>)) return;
            // setScreen skips onClose, which is what would send the close packet
            Screens.getButtons(screen).add(Button.builder(Component.literal("Close without packet"),
                    button -> client.setScreen(null)).bounds(4, 4, 130, 20).build());
        });
    }
}
