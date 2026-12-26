package rogi;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

public class Rogi implements ModInitializer {
    record Klocek(BlockPos przesuniecie, BlockState stan) {}
    static class Dane {
        Item narzedzie;
        BlockPos p1, p2;
        boolean linia;
        final List<Klocek> schowek = new ArrayList<>();
    }
    final Map<UUID, Dane> gracze = new HashMap<>();

    Dane dane(UUID id) { return gracze.computeIfAbsent(id, k -> new Dane()); }
    void napisz(ServerPlayerEntity p, String t) { p.sendMessage(Text.literal(t), false); }

    @Override
    public void onInitialize() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity p)
                    || !p.hasPermissionLevel(2)) return ActionResult.PASS;
            Dane d = dane(p.getUuid());
            if (d.narzedzie == null || !p.getMainHandStack().isOf(d.narzedzie)) return ActionResult.PASS;
            BlockPos pos = hit.getBlockPos().toImmutable();
            if (d.p1 != null && d.p2 == null) {
                d.p2 = pos;
                napisz(p, "Róg 2 ustawiony. Wpisz .kopiuj");
            } else {
                d.p1 = pos;
                d.p2 = null;
                napisz(p, "Róg 1 ustawiony.");
            }
            return ActionResult.SUCCESS;
        });

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, p, params) -> {
            String t = message.getContent().getString();
            if (!List.of(".wand", ".pos1", ".pos2", ".kopiuj", ".wklej", ".linia", ".obszar").contains(t)) return true;
            if (!p.hasPermissionLevel(2)) {
                napisz(p, "Włącz komendy (cheaty) albo poproś o OP.");
                return false;
            }
            Dane d = dane(p.getUuid());
            switch (t) {
                case ".wand" -> {
                    if (p.getMainHandStack().isEmpty()) {
                        d.narzedzie = null;
                        napisz(p, "Różdżka wyłączona.");
                    } else {
                        d.narzedzie = p.getMainHandStack().getItem();
                        napisz(p, "Ten przedmiot jest teraz różdżką.");
                    }
                }
                case ".pos1" -> { d.p1 = p.getBlockPos(); napisz(p, "Róg 1 ustawiony."); }
                case ".pos2" -> { d.p2 = p.getBlockPos(); napisz(p, "Róg 2 ustawiony."); }
                case ".linia" -> { d.linia = true; napisz(p, "Tryb: linia."); }
                case ".obszar" -> { d.linia = false; napisz(p, "Tryb: obszar."); }
                case ".kopiuj" -> kopiuj(p, d);
                default -> wklej(p, d);
            }
            return false;
        });
    }

    void kopiuj(ServerPlayerEntity p, Dane d) {
        if (d.p1 == null || d.p2 == null) { napisz(p, "Ustaw oba rogi."); return; }
        int dx = d.p2.getX() - d.p1.getX(), dy = d.p2.getY() - d.p1.getY(), dz = d.p2.getZ() - d.p1.getZ();
        int n = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        long ile = d.linia ? n + 1L
                : (long) (Math.abs(dx) + 1) * (Math.abs(dy) + 1) * (Math.abs(dz) + 1);
        if (ile > 100000) { napisz(p, "Za duży obszar."); return; }
        d.schowek.clear();
        if (d.linia) {
            for (int i = 0; i <= n; i++) {
                double t = n == 0 ? 0 : (double) i / n;
                dodaj(p, d, d.p1.add((int) Math.round(dx * t), (int) Math.round(dy * t), (int) Math.round(dz * t)));
            }
        } else {
            for (BlockPos pos : BlockPos.iterate(d.p1, d.p2)) dodaj(p, d, pos);
        }
        napisz(p, "Skopiowano bloków: " + d.schowek.size());
    }

    void dodaj(ServerPlayerEntity p, Dane d, BlockPos pos) {
        d.schowek.add(new Klocek(pos.subtract(p.getBlockPos()), p.getServerWorld().getBlockState(pos)));
    }

    void wklej(ServerPlayerEntity p, Dane d) {
        if (d.schowek.isEmpty()) { napisz(p, "Najpierw .kopiuj"); return; }
        for (Klocek k : d.schowek)
            p.getServerWorld().setBlockState(p.getBlockPos().add(k.przesuniecie()), k.stan(), Block.NOTIFY_LISTENERS);
        napisz(p, "Wklejono.");
    }
}
