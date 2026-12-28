package nl.nxthxn.phone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class PhoneClient implements ClientModInitializer {
    static UUID callId;
    static String callName;
    static long callStart;
    static int shutter;

    @Override
    public void onInitializeClient() {
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.pocketphone.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_U, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null) {
                callId = null;
                shutter = 0;
                return;
            }
            while (open.consumeClick()) mc.gui.setScreen(new PhoneScreen());
            if (shutter > 0 && --shutter == 0) Photos.capture(mc);
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("pocketphone", "mini_phone"),
                (graphics, delta) -> miniPhone(graphics));
    }

    static String clock() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    /** Small phone in the bottom left while a call is running. */
    private static void miniPhone(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (callId == null || shutter > 0 || mc.level == null || mc.gui.screen() != null) return;
        int x = 8, y = g.guiHeight() - 118;
        g.fill(x, y, x + 64, y + 110, 0xFF5A1010);
        g.fill(x + 2, y + 2, x + 62, y + 108, 0xFF1C1F2B);
        g.text(mc.font, clock(), x + 5, y + 5, 0xFFFFFFFF);
        drawCall(g, x + 4, y + 16, x + 60, y + 104, 30);
    }

    static void drawCall(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int size) {
        Minecraft mc = Minecraft.getInstance();
        int mid = (x0 + x1) / 2;
        g.centeredText(mc.font, mc.font.plainSubstrByWidth(callName, x1 - x0), mid, y0, 0xFFFFFFFF);
        Player friend = mc.level.getPlayerByUUID(callId);
        String status;
        if (System.currentTimeMillis() - callStart < 2000) {
            status = "Calling...";
        } else if (friend == null) {
            status = "No signal";
        } else {
            status = "\u2764 " + (int) Math.ceil(friend.getHealth());
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0 + 22, x1, y1, size, 0.0625F,
                    mid, (y0 + y1) / 2.0F, friend);
        }
        g.centeredText(mc.font, status, mid, y0 + 11, 0xFFFF6B6B);
    }
}
