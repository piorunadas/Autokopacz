package rogi;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class RogiClient implements ClientModInitializer {
    static boolean linia = false;

    @Override
    public void onInitializeClient() {
        KeyBinding klawisz = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Otwórz menu Rogi", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "Rogi"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (klawisz.wasPressed())
                if (client.player != null) client.setScreen(new Menu());
        });
    }

    static class Menu extends Screen {
        Menu() { super(Text.literal("Rogi")); }

        static Text napis() { return Text.literal("Kopiowanie: " + (linia ? "Linia" : "Obszar")); }

        @Override
        protected void init() {
            addDrawableChild(ButtonWidget.builder(napis(), b -> {
                linia = !linia;
                b.setMessage(napis());
                client.player.networkHandler.sendChatMessage(linia ? ".linia" : ".obszar");
            }).dimensions(width / 2 - 100, height / 2 - 24, 200, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Zamknij"), b -> close())
                    .dimensions(width / 2 - 100, height / 2 + 4, 200, 20).build());
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}
