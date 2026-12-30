package dev.stunslam;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.Vec3;

/** Feedback for: spear hotkey + left click = dash forward (Lunge). */
final class SpearTrainer {
    private static boolean active;
    private static int age, clickAge, tries, wins;
    private static long keyNanos, clickNanos, earlyNanos;
    private static Vec3 before, look;

    static void onPress(Minecraft mc, String keyName) {
        if (!Config.spear || active) return;
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            if (!mc.options.keyHotbarSlots[i].saveString().equals(keyName)) continue;
            if (!mc.player.getInventory().getItem(i).is(ItemTags.SPEARS)) return;
            if (mc.player.getMainHandItem().is(ItemTags.SPEARS)) return;
            active = true;
            age = 0;
            clickAge = -1;
            keyNanos = System.nanoTime();
            before = mc.player.getDeltaMovement();
            look = mc.player.getLookAngle();
        }
    }

    static void onAttack(Minecraft mc) {
        if (!Config.spear) return;
        if (!mc.player.getMainHandItem().is(ItemTags.SPEARS)) {
            earlyNanos = System.nanoTime();   // click happened before the swap
        } else if (active && clickAge < 0) {
            clickAge = age;
            clickNanos = System.nanoTime();
            before = mc.player.getDeltaMovement();
            look = mc.player.getLookAngle();
        }
    }

    static void endTick(Minecraft mc) {
        if (!active) return;
        if (mc.player == null) { active = false; return; }
        age++;
        // holding right click means a spear charge, not a swap dash
        if (clickAge < 0 && mc.player.isUsingItem()) { active = false; return; }
        if (clickAge < 0) {
            if (age < 10) return;
            boolean early = keyNanos - earlyNanos < 250_000_000L && earlyNanos != 0;
            finish(false, early ? "SPEAR: CLICK TOO EARLY" : "SPEAR: MISSING CLICK",
                early ? "Hotkey first, then click" : "No left click after spear hotkey");
            return;
        }
        int since = age - clickAge;
        // speed gained along the look direction, with gravity added back
        double gain = mc.player.getDeltaMovement().subtract(before).add(0, 0.08 * since, 0).dot(look);
        String delay = clickAge == 0 ? "same tick" : clickAge + " tick(s)"
            + (Config.ms ? " (" + (clickNanos - keyNanos) / 1_000_000 + " ms)" : "");
        if (gain > 0.35) {
            finish(true, "SPEAR DASH SUCCESS", "Click after hotkey: " + delay);
        } else if (since >= 6) {
            finish(false, clickAge > 1 ? "SPEAR: TOO SLOW" : "SPEAR: NO DASH",
                clickAge > 1 ? "Click " + delay + " after hotkey" : "Timing OK: cooldown, hunger or Lunge?");
        }
    }

    private static void finish(boolean success, String title, String detail) {
        active = false;
        tries++;
        if (success) wins++;
        Trainer.show(title, detail);
    }

    static String stats() {
        return tries == 0 ? "" : "Spear " + wins + "/" + tries + " (" + wins * 100 / tries + "%)";
    }

    static void reset() {
        tries = wins = 0;
        active = false;
    }
}
