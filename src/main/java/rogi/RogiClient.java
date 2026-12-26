package rogi;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public class RogiClient implements ClientModInitializer {
    record Klocek(BlockPos przesuniecie, BlockState stan) {}
    static boolean wlaczone = false;
    static Item rozdzka;
    static BlockPos p1, p2;
    static final List<Klocek> schowek = new ArrayList<>();

    static void napisz(String t) {
        MinecraftClient.getInstance().player.sendMessage(Text.literal(t), false);
    }

    static void rog(int ktory, BlockPos pos) {
        if (ktory == 1) p1 = pos; else p2 = pos;
        napisz("Róg " + ktory + ": " + pos.toShortString());
    }

    @Override
    public void onInitializeClient() {
        KeyBinding klawisz = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Otwórz menu Rogi", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "Rogi"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (klawisz.wasPressed())
                if (client.player != null) client.setScreen(new Menu());
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient || !wlaczone || hand != Hand.MAIN_HAND || rozdzka == null
                    || !player.getMainHandStack().isOf(rozdzka)) return ActionResult.PASS;
            if (p1 != null && p2 == null) {
                rog(2, hit.getBlockPos().toImmutable());
            } else {
                p2 = null;
                rog(1, hit.getBlockPos().toImmutable());
            }
            return ActionResult.FAIL;
        });

        ClientSendMessageEvents.ALLOW_CHAT.register(t -> {
            if (!List.of(".pos1", ".pos2", ".wand", ".kopiuj", ".wklej").contains(t)) return true;
            MinecraftClient client = MinecraftClient.getInstance();
            if (!wlaczone) {
                napisz("Najpierw włącz mod w menu (klawisz O).");
                return false;
            }
            switch (t) {
                case ".pos1", ".pos2" -> {
                    HitResult cel = client.player.raycast(100, 1.0f, false);
                    if (cel instanceof BlockHitResult b && cel.getType() == HitResult.Type.BLOCK)
                        rog(t.equals(".pos1") ? 1 : 2, b.getBlockPos().toImmutable());
                    else napisz("Spójrz na blok.");
                }
                case ".wand" -> {
                    rozdzka = client.player.getMainHandStack().isEmpty() ? null
                            : client.player.getMainHandStack().getItem();
                    napisz(rozdzka == null ? "Różdżka wyłączona." : "Ten przedmiot jest różdżką.");
                }
                case ".kopiuj" -> kopiuj(client);
                default -> wklej(client);
            }
            return false;
        });
    }

    static void kopiuj(MinecraftClient client) {
        if (p1 == null || p2 == null) { napisz("Ustaw oba rogi."); return; }
        long ile = (long) (Math.abs(p1.getX() - p2.getX()) + 1)
                * (Math.abs(p1.getY() - p2.getY()) + 1)
                * (Math.abs(p1.getZ() - p2.getZ()) + 1);
        if (ile > 100000) { napisz("Za duży obszar."); return; }
        schowek.clear();
        for (BlockPos pos : BlockPos.iterate(p1, p2))
            schowek.add(new Klocek(pos.subtract(client.player.getBlockPos()), client.world.getBlockState(pos)));
        napisz("Skopiowano bloków: " + schowek.size());
    }

    static void wklej(MinecraftClient client) {
        var server = client.getServer();
        if (server == null) { napisz("Wklejanie działa tylko na własnym świecie."); return; }
        if (schowek.isEmpty()) { napisz("Najpierw .kopiuj"); return; }
        BlockPos start = client.player.getBlockPos();
        var klucz = client.world.getRegistryKey();
        List<Klocek> kopia = List.copyOf(schowek);
        server.execute(() -> {
            for (Klocek k : kopia)
                server.getWorld(klucz).setBlockState(start.add(k.przesuniecie()), k.stan(), Block.NOTIFY_LISTENERS);
        });
        napisz("Wklejono.");
    }

    static class Menu extends Screen {
        Menu() { super(Text.literal("Rogi")); }

        static Text napis() { return Text.literal("Zaznaczanie: " + (wlaczone ? "włączone" : "wyłączone")); }

        @Override
        protected void init() {
            addDrawableChild(ButtonWidget.builder(napis(), b -> {
                wlaczone = !wlaczone;
                b.setMessage(napis());
            }).dimensions(width / 2 - 100, height / 2 - 24, 200, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Zamknij"), b -> close())
                    .dimensions(width / 2 - 100, height / 2 + 4, 200, 20).build());
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}
