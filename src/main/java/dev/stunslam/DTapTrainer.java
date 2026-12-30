package dev.stunslam;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;

/** Spear charge (hold right click) hit, then swap to mace and smash. */
final class DTapTrainer {
    private static boolean active, maceKey, clicked, groundedAtClick, hadTarget, smashed;
    private static long tick, lastCharge = -100, spearTick, clickTick, start;
    private static int tries, wins;

    private static void begin() {
        active = true;
        maceKey = clicked = groundedAtClick = hadTarget = smashed = false;
        spearTick = -1;
        start = tick;
    }

    static void onPress(Minecraft mc, String keyName) {
        if (!Config.dtap) return;
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            if (!mc.options.keyHotbarSlots[i].saveString().equals(keyName)) continue;
            if (!mc.player.getInventory().getItem(i).is(Items.MACE)) return;
            if (!active && tick - lastCharge <= 5) begin();
            if (active) maceKey = true;
        }
    }

    static void onAttack(Minecraft mc, LivingEntity aimed) {
        if (!Config.dtap || clicked || !mc.player.getMainHandItem().is(Items.MACE)) return;
        if (!active) {
            if (tick - lastCharge > 10) return;
            begin();
        }
        clicked = true;
        clickTick = tick;
        groundedAtClick = mc.player.onGround();
        hadTarget = aimed != null;
    }

    static void onDamage(String type) {
        if (!Config.dtap) return;
        if (type.equals("spear") && tick - lastCharge <= 10) {
            if (!active) begin();
            if (spearTick < 0) spearTick = tick;
        } else if (type.equals("mace_smash") && active && clicked) {
            smashed = true;
        }
    }

    static void endTick(Minecraft mc) {
        tick++;
        if (mc.player == null) { active = false; return; }
        if (mc.player.isUsingItem() && mc.player.getUseItem().is(ItemTags.SPEARS)) lastCharge = tick;
        if (!active) return;
        boolean done = smashed || (clicked && tick - clickTick >= 10) || tick - start >= 20;
        if (done) evaluate();
    }

    private static String ticks(long t) {
        return t + " tick(s)" + (Config.ms ? " (~" + t * 50 + " ms)" : "");
    }

    private static void evaluate() {
        active = false;
        String title, detail = "";
        long gap = clicked && spearTick >= 0 ? clickTick - spearTick : 0;
        if (smashed) {
            title = "D-TAP SUCCESS";
            if (spearTick >= 0) detail = "Mace " + ticks(gap) + " after spear hit";
        } else if (!clicked) {
            title = maceKey ? "D-TAP: MISSING MACE CLICK" : "D-TAP: MISSING MACE HOTKEY";
        } else if (spearTick < 0) {
            title = "D-TAP: SPEAR MISSED";
            detail = "No spear damage before the mace click";
        } else if (gap <= 0) {
            title = "D-TAP: TOO FAST";
            detail = "Mace click before the spear hit registered";
        } else if (groundedAtClick) {
            title = "D-TAP: TOO SLOW";
            detail = "Already on the ground, " + ticks(gap) + " after spear hit";
        } else if (!hadTarget) {
            title = "D-TAP: MACE MISSED";
            detail = "No target in crosshair/reach, " + ticks(gap) + " after spear hit";
        } else {
            title = "D-TAP: NO SMASH";
            detail = "Clicked " + ticks(gap) + " after spear hit: too early or too little fall";
        }
        tries++;
        if (smashed) wins++;
        Trainer.show(title, detail);
    }

    static String stats() {
        return tries == 0 ? "" : "D-Tap " + wins + "/" + tries + " (" + wins * 100 / tries + "%)";
    }

    static void reset() {
        tries = wins = 0;
        active = false;
    }
}
