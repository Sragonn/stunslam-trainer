package dev.stunslam;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Pearl: speed 1.5, gravity 0.03, drag 0.99. Wind charge: speed 1.5, straight line. */
public final class PearlTrainer {
    private static final int LIFE = 100;
    private static final Vec3[] path = new Vec3[LIFE];
    private static boolean active, thrown;
    private static int age, catchAge, delay, tries, wins;
    private static Vec3 lastPos, catchPos;
    private static String error = "", info = "";

    private record Solution(int n, Vec3 dir) {}

    private static Vec3 inherited(LocalPlayer p) {
        Vec3 v = p.getDeltaMovement();
        return p.onGround() ? new Vec3(v.x, 0, v.z) : v;
    }

    /** First pearl tick the charge can reach if thrown now, d ticks after the pearl. */
    private static Solution solve(LocalPlayer p, int d) {
        Vec3 eye = p.getEyePosition(), own = inherited(p);
        for (int n = d + 1; n < LIFE; n++) {
            int k = n - d;
            Vec3 need = path[n].subtract(eye).subtract(own.scale(k));
            if (need.length() <= 1.5 * k) return new Solution(n, need.normalize());
        }
        return null;
    }

    public static void onUse(LocalPlayer p, ItemStack stack) {
        if (Config.pearl == 0 || p.getCooldowns().isOnCooldown(stack)) return;
        if (stack.is(Items.ENDER_PEARL) && !active) {
            Vec3 pos = p.getEyePosition().add(0, -0.1, 0);
            Vec3 v = p.getLookAngle().scale(1.5).add(inherited(p));
            for (int i = 0; i < LIFE; i++) {
                path[i] = pos;
                v = v.add(0, -0.03, 0).scale(0.99);
                pos = pos.add(v);
            }
            active = true;
            thrown = false;
            age = 0;
            lastPos = p.position();
        } else if (stack.is(Items.WIND_CHARGE) && active && !thrown) {
            thrown = true;
            delay = age;
            Solution s = solve(p, age);
            if (s == null) {
                catchAge = age;
                error = "PEARL: TOO LATE";
                info = "Delay " + age + " ticks, pearl out of reach";
                return;
            }
            catchAge = s.n();
            catchPos = path[s.n()];
            Vec3 look = p.getLookAngle();
            double high = pitch(look) - pitch(s.dir());
            double right = wrap(yaw(look) - yaw(s.dir()));
            // near vertical, a yaw difference matters less
            right *= Math.cos(Math.toRadians(pitch(s.dir())));
            String off = "";
            if (Math.abs(high) >= 1) off += (high > 0 ? "TOO HIGH " : "TOO LOW ") + Math.round(Math.abs(high)) + "° ";
            if (Math.abs(right) >= 1) off += (right > 0 ? "TOO RIGHT " : "TOO LEFT ") + Math.round(Math.abs(right)) + "°";
            error = off.isEmpty() ? "PEARL: MISSED" : "PEARL: " + off.trim();
            info = "Delay " + delay + " ticks, catch at " + Math.round(catchPos.distanceTo(p.getEyePosition())) + " blocks";
        }
    }

    private static double pitch(Vec3 v) { return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, v.y)))); }
    private static double yaw(Vec3 v) { return Math.toDegrees(Math.atan2(-v.x, v.z)); }
    private static double wrap(double a) { return ((a + 540) % 360) - 180; }

    static void endTick(Minecraft mc) {
        if (!active) return;
        LocalPlayer p = mc.player;
        if (p == null) { active = false; return; }
        age++;
        Vec3 pos = p.position();
        boolean teleported = pos.distanceTo(lastPos) > 5;
        lastPos = pos;
        if (!thrown) {
            if (teleported || age >= LIFE - 1) active = false;
            return;
        }
        if (teleported && catchPos != null && pos.distanceTo(catchPos) < 5 && Math.abs(age - catchAge) <= 5) {
            finish(true, "PEARL CATCH SUCCESS");
        } else if (teleported || age > catchAge + 10) {
            finish(false, error);
        }
    }

    private static void finish(boolean success, String title) {
        active = false;
        catchPos = null;
        tries++;
        if (success) wins++;
        if (!success && Config.pearl == 1) title = "PEARL: MISSED";
        Trainer.show(title, info);
    }

    /** Aim point: where to look if the wind charge is thrown right now. */
    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || thrown || mc.player == null || (Config.pearl != 1 && Config.pearl != 3)) return;
        Solution s = solve(mc.player, age);
        if (s == null) return;
        Vec3 look = mc.player.getLookAngle(), up = mc.player.getUpVector(1f), side = look.cross(up);
        double front = s.dir().dot(look);
        double scale = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        if (front > 0.1) {
            x += (int) (s.dir().dot(side) / front * scale);
            y -= (int) (s.dir().dot(up) / front * scale);
        } else {
            y = s.dir().dot(up) > 0 ? 0 : g.guiHeight();
        }
        x = Math.max(3, Math.min(g.guiWidth() - 3, x));
        y = Math.max(3, Math.min(g.guiHeight() - 3, y));
        g.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000 | Config.color);
    }

    static String stats() {
        return tries == 0 ? "" : "Pearl " + wins + "/" + tries + " (" + wins * 100 / tries + "%)";
    }

    static void reset() {
        tries = wins = 0;
        active = false;
    }
}
