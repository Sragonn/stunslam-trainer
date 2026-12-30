package dev.stunslam;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import java.util.*;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class Trainer implements ClientModInitializer {
    private record Mark(long tick, long nanos) {}

    private static final Deque<Long> clicks = new ArrayDeque<>();
    private static final Map<String, Integer> mistakes = new HashMap<>();
    private static long tick, start;
    private static boolean active, blocked, broke, maceDamage;
    private static Mark axeKey, maceKey, axeHit, maceHit;
    private static int axeAttacks;
    private static LivingEntity target, maceTarget;
    private static String line1 = "", line2 = "";
    private static long showUntil;
    private static int tries, wins;

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.START_CLIENT_TICK.register(mc -> tick++);
        ClientTickEvents.END_CLIENT_TICK.register(Trainer::endTick);
        ClientTickEvents.END_CLIENT_TICK.register(Trainer::menuKey);
        ClientTickEvents.END_CLIENT_TICK.register(SpearTrainer::endTick);
        ClientTickEvents.END_CLIENT_TICK.register(DTapTrainer::endTick);
        ClientTickEvents.END_CLIENT_TICK.register(PearlTrainer::endTick);
        HudRenderCallback.EVENT.register((g, delta) -> PearlTrainer.render(g));
        HudRenderCallback.EVENT.register((g, delta) -> render(g));
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("stunslam")
            .then(literal("pos")
                .then(argument("x", IntegerArgumentType.integer(0, 100))
                .then(argument("y", IntegerArgumentType.integer(0, 100)).executes(c -> {
                    Config.x = IntegerArgumentType.getInteger(c, "x");
                    Config.y = IntegerArgumentType.getInteger(c, "y");
                    return changed("Position saved");
                }))))
            .then(literal("color").then(argument("hex", StringArgumentType.word()).executes(c -> {
                String hex = StringArgumentType.getString(c, "hex");
                if (!hex.matches("[0-9a-fA-F]{6}")) return changed("Use 6 hex digits, e.g. 55CCFF");
                Config.color = Integer.parseInt(hex, 16);
                return changed("Color saved");
            })))
            .then(literal("ms").executes(c -> { Config.ms = !Config.ms; return changed("Show ms: " + Config.ms); }))
            .then(literal("toggle").executes(c -> { Config.enabled = !Config.enabled; return changed("Enabled: " + Config.enabled); }))
            .then(literal("reset").executes(c -> { resetStats(); return changed("Stats reset"); }))));
    }

    private static boolean menuDown;

    private static void menuKey(Minecraft mc) {
        boolean down = InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT);
        if (down && !menuDown && mc.screen == null && mc.player != null) mc.setScreen(new MenuScreen());
        menuDown = down;
    }

    static void resetStats() {
        tries = wins = 0;
        mistakes.clear();
        SpearTrainer.reset();
        PearlTrainer.reset();
        DTapTrainer.reset();
    }

    private static int changed(String message) {
        Config.save();
        show(message, "");
        return 1;
    }

    private static boolean isAxe(ItemStack s) { return s.is(ItemTags.AXES); }
    private static boolean isMace(ItemStack s) { return s.is(Items.MACE); }

    public static void onPress(String keyName) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.enabled || mc.player == null) return;
        SpearTrainer.onPress(mc, keyName);
        DTapTrainer.onPress(mc, keyName);
        if (mc.options.keyAttack.saveString().equals(keyName)) {
            clicks.add(System.nanoTime());
            return;
        }
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            if (!mc.options.keyHotbarSlots[i].saveString().equals(keyName)) continue;
            ItemStack s = mc.player.getInventory().getItem(i);
            if (!Config.stun) return;
            Mark now = new Mark(tick + 1, System.nanoTime());   // processed in the next tick
            if (isAxe(s)) {
                if (!active) begin(now.nanos());
                if (axeKey == null) axeKey = now;
            } else if (isMace(s) && active && maceKey == null) {
                maceKey = now;
            }
        }
    }

    public static void onAttack(Minecraft mc) {
        Long pressed = clicks.poll();
        if (!Config.enabled || mc.player == null) return;
        SpearTrainer.onAttack(mc);
        DTapTrainer.onAttack(mc, mc.hitResult instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity e ? e : null);
        if (!Config.stun) return;
        ItemStack held = mc.player.getMainHandItem();
        LivingEntity aimed = mc.hitResult instanceof EntityHitResult hit
            && hit.getEntity() instanceof LivingEntity living ? living : null;
        Mark now = new Mark(tick, pressed != null ? pressed : System.nanoTime());

        // Only start on an axe hit against a blocking target, or after the axe hotkey.
        if (!active) {
            if (!(isAxe(held) && aimed != null && aimed.isBlocking())) return;
            begin(now.nanos());
        }
        if (isAxe(held)) {
            axeAttacks++;
            if (axeHit == null) {
                axeHit = now;
                target = aimed;
                blocked = aimed != null && aimed.isBlocking();
            }
        } else if (isMace(held) && maceHit == null) {
            maceHit = now;
            maceTarget = aimed;
        }
    }

    public static void onDamage(LivingEntity victim, Entity attacker, String type) {
        Minecraft mc = Minecraft.getInstance();
        if (attacker != null && attacker == mc.player) DTapTrainer.onDamage(type);
        if (active && maceHit != null && victim == maceTarget && attacker != null && attacker == mc.player) {
            maceDamage = true;
        }
    }

    private static void begin(long nanos) {
        active = true;
        start = nanos;
        blocked = broke = maceDamage = false;
        axeKey = maceKey = axeHit = maceHit = null;
        target = maceTarget = null;
        axeAttacks = 0;
    }

    private static void endTick(Minecraft mc) {
        clicks.clear();                     // unused clicks are discarded by the game
        if (mc.player == null) { active = false; return; }
        if (!active) return;
        if (blocked && axeHit != null && target != null && !target.isBlocking()) broke = true;
        long age = (System.nanoTime() - start) / 1_000_000;
        if (age >= 800 || (broke && maceDamage)) {
            active = false;
            evaluate();
        }
    }

    private static String ms(Mark from, Mark to) {
        return Config.ms ? " (" + Math.abs(to.nanos() - from.nanos()) / 1_000_000 + " ms)" : "";
    }

    private static void evaluate() {
        // Pressing a hotkey without ever clicking is just item switching.
        if (axeHit == null && maceHit == null) return;
        String error = null, detail = "";
        if (axeHit == null) {
            if (axeKey == null) {
                error = "MISSING AXE HOTKEY";
            } else if (maceKey != null && maceKey.tick() <= maceHit.tick()) {
                error = "TOO FAST";
                detail = "Mace hotkey in the same tick as axe click" + ms(maceHit, maceKey);
            } else {
                error = "MISSING AXE CLICK";
            }
        } else if (maceHit == null) {
            if (maceKey == null) {
                error = "MISSING MACE HOTKEY";
            } else if (axeAttacks > 1) {
                error = "CLICK BEFORE MACE HOTKEY";
                detail = "Press hotkey first, then click";
            } else {
                error = "MISSING MACE CLICK";
            }
        } else if (maceHit.tick() < axeHit.tick()) {
            error = "WRONG ORDER";
            detail = "Axe first, then mace";
        } else if (target == null) {
            error = "AXE MISSED";
            detail = "No target in crosshair/reach";
        } else if (!blocked) {
            error = "NO SHIELD";
            detail = "Target was not blocking";
        } else {
            long late = maceHit.tick() - axeHit.tick() - 1;
            if (late < 0) {
                error = "TOO FAST";
                detail = "Both clicks in one tick";
            } else if (broke && maceDamage) {
                detail = "Mace " + (late == 0 ? "perfect tick" : late + " tick(s) late") + ms(axeHit, maceHit);
            } else if (late > 0) {
                error = "TOO SLOW";
                detail = late + " tick(s) late" + ms(axeHit, maceHit);
            } else if (maceTarget != target) {
                error = "MACE OUT OF RANGE";
                detail = "Timing OK, check aim and distance";
            } else {
                error = broke ? "NO MACE DAMAGE" : "SHIELD NOT BROKEN";
                detail = "Inputs OK, server did not confirm";
            }
        }
        tries++;
        if (error == null) {
            wins++;
            show("STUN SLAM SUCCESS", detail);
        } else {
            mistakes.merge(error, 1, Integer::sum);
            show(error, detail);
        }
    }

    static void show(String a, String b) {
        line1 = a;
        line2 = b;
        showUntil = System.currentTimeMillis() + 3000;
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (System.currentTimeMillis() >= showUntil) return;
        List<String> lines = new ArrayList<>();
        if (System.currentTimeMillis() < showUntil) {
            lines.add(line1);
            if (!line2.isEmpty()) lines.add(line2);
        }
        if (line1.startsWith("SPEAR")) {
            lines.add(SpearTrainer.stats());
        } else if (line1.startsWith("D-TAP")) {
            lines.add(DTapTrainer.stats());
        } else if (line1.startsWith("PEARL")) {
            lines.add(PearlTrainer.stats());
        } else if (tries > 0) {
            lines.add("Success " + wins + "/" + tries + " (" + wins * 100 / tries + "%)");
            mistakes.entrySet().stream().max(Map.Entry.comparingByValue())
                .ifPresent(e -> lines.add("Most common: " + e.getKey()));
        }
        int width = 0;
        for (String s : lines) width = Math.max(width, mc.font.width(s));
        int x = Math.min(g.guiWidth() * Config.x / 100, g.guiWidth() - width - 2);
        int y = Math.min(g.guiHeight() * Config.y / 100, g.guiHeight() - lines.size() * 11);
        for (String s : lines) {
            g.drawString(mc.font, s, x, y, 0xFF000000 | Config.color, true);
            y += 11;
        }
    }
}
