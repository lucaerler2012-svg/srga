package de.example.autototem.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Ablauf nach einem Totem-Pop:
 *  1. E      -> Inventar oeffnen
 *  2. Maus   -> auf das naechste Totem
 *  3. F      -> Totem in die Offhand tauschen
 *  4. Escape -> Inventar schliessen
 * Jeder Schritt laeuft in einem eigenen Tick (50 ms), also sehr schnell.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {

    @Unique private boolean autototem$hadTotem = false;
    @Unique private int autototem$state = 0;

    @Unique
    private static int autototem$findTotem(LocalPlayer p) {
        // InventoryMenu: 9-35 Inventar, 36-44 Hotbar
        for (int i = 36; i <= 44; i++)
            if (p.inventoryMenu.getSlot(i).getItem().is(Items.TOTEM_OF_UNDYING)) return i;
        for (int i = 9; i <= 35; i++)
            if (p.inventoryMenu.getSlot(i).getItem().is(Items.TOTEM_OF_UNDYING)) return i;
        return -1;
    }

    // setScreen heisst in manchen Versionen setScreenAndShow -> beides probieren
    @Unique
    private static void autototem$setScreen(Minecraft mc, Screen screen) {
        for (String name : new String[] {"setScreen", "setScreenAndShow"}) {
            try {
                Method m = Minecraft.class.getMethod(name, Screen.class);
                m.invoke(mc, screen);
                return;
            } catch (NoSuchMethodException ignored) {
            } catch (Exception e) {
                return;
            }
        }
    }

    // Mauszeiger optisch auf den Slot bewegen (nur Optik, Fehler werden ignoriert)
    @Unique
    private static void autototem$moveCursor(Minecraft mc, Screen screen, int slotIndex, LocalPlayer p) {
        try {
            Slot s = p.inventoryMenu.getSlot(slotIndex);
            Class<?> c = screen.getClass();
            int left = 0, top = 0;
            while (c != null) {
                try {
                    Field fl = c.getDeclaredField("leftPos");
                    Field ft = c.getDeclaredField("topPos");
                    fl.setAccessible(true);
                    ft.setAccessible(true);
                    left = fl.getInt(screen);
                    top = ft.getInt(screen);
                    break;
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
            Object window = Minecraft.class.getMethod("getWindow").invoke(mc);
            long handle;
            try {
                handle = (long) window.getClass().getMethod("handle").invoke(window);
            } catch (NoSuchMethodException e) {
                handle = (long) window.getClass().getMethod("getWindow").invoke(window);
            }
            double scale = ((Number) window.getClass().getMethod("getGuiScale").invoke(window)).doubleValue();
            GLFW.glfwSetCursorPos(handle, (left + s.x + 8) * scale, (top + s.y + 8) * scale);
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void autototem$tick(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null) return;

        boolean hasTotem = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);

        switch (autototem$state) {
            case 0 -> {
                // Totem war in der Offhand und ist jetzt weg = Pop
                if (autototem$hadTotem && !hasTotem && player.getOffhandItem().isEmpty()
                        && autototem$findTotem(player) != -1 && mc.screen == null) {
                    autototem$setScreen(mc, new InventoryScreen(player)); // Schritt 1: E
                    autototem$state = 1;
                }
            }
            case 1 -> {
                int slot = autototem$findTotem(player);
                if (slot != -1) {
                    if (mc.screen != null) autototem$moveCursor(mc, mc.screen, slot, player); // Schritt 2: Maus
                    mc.gameMode.handleContainerInput(                                          // Schritt 3: F
                        player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
                    hasTotem = true;
                }
                autototem$state = 2;
            }
            case 2 -> {
                if (mc.screen instanceof InventoryScreen) autototem$setScreen(mc, null); // Schritt 4: Escape
                autototem$state = 0;
            }
            default -> autototem$state = 0;
        }
        autototem$hadTotem = hasTotem;
    }
}
