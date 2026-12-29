package storm.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;

public final class CombatManager {

    // Включение модулей (меняй в ClickGui или хоткеями)
    public boolean killAuraEnabled = false;
    public boolean aimbotEnabled = false;
    public boolean triggerbotEnabled = false;

    // KillAura
    public float auraRange = 3.5f;
    public int auraCps = 12;
    public boolean auraRotate = true;

    // Aimbot
    public float aimRange = 6.0f;
    public float aimFov = 90.0f;
    public float aimSmooth = 4.0f;

    // Triggerbot
    public float triggerRange = 4.5f;
    public int triggerDelayMs = 0;

    private long lastAuraAttack = 0L;
    private long lastTriggerAttack = 0L;

    public void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        if (aimbotEnabled) doAimbot(mc);
        if (killAuraEnabled) doKillAura(mc);
        if (triggerbotEnabled) doTriggerbot(mc);
    }

    private void doAimbot(MinecraftClient mc) {
        PlayerEntity target = findBestTarget(mc, aimRange, aimFov);
        if (target == null) return;

        float[] rot = getRotation(mc.player.getEyePos(), target.getEyePos());
        mc.player.setYaw(approach(mc.player.getYaw(), rot[0], aimSmooth));
        mc.player.setPitch(approach(mc.player.getPitch(), rot[1], aimSmooth));
    }

    private void doKillAura(MinecraftClient mc) {
        PlayerEntity target = findNearest(mc, auraRange);
        if (target == null) return;

        if (auraRotate) {
            float[] rot = getRotation(mc.player.getEyePos(), target.getEyePos());
            mc.player.setYaw(approach(mc.player.getYaw(), rot[0], 3.0f));
            mc.player.setPitch(approach(mc.player.getPitch(), rot[1], 3.0f));
        }

        long now = System.currentTimeMillis();
        if (now - lastAuraAttack < 1000L / Math.max(1, auraCps)) return;
        lastAuraAttack = now;

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void doTriggerbot(MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return;
        Entity target = hit.getEntity();
        if (target == null || target == mc.player || !target.isAlive()) return;
        if (!(target instanceof PlayerEntity)) return;
        if (mc.player.distanceTo(target) > triggerRange) return;

        long now = System.currentTimeMillis();
        if (now - lastTriggerAttack < triggerDelayMs) return;
        lastTriggerAttack = now;

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private PlayerEntity findNearest(MinecraftClient mc, float range) {
        PlayerEntity best = null;
        double bestDist = range;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive()) continue;
            double d = mc.player.distanceTo(p);
            if (d < bestDist) { bestDist = d; best = p; }
        }
        return best;
    }

    private PlayerEntity findBestTarget(MinecraftClient mc, float range, float fov) {
        PlayerEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0f);

        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive()) continue;
            double dist = mc.player.distanceTo(p);
            if (dist > range) continue;

            Vec3d dir = p.getEyePos().subtract(eye).normalize();
            double dot = look.dotProduct(dir);
            double angle = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dot))));
            if (angle > fov / 2.0) continue;

            double score = angle * 0.5 + dist;
            if (score < bestScore) { bestScore = score; best = p; }
        }
        return best;
    }

    private float[] getRotation(Vec3d from, Vec3d to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horiz));
        return new float[]{ yaw, pitch };
    }

    private float approach(float current, float target, float smooth) {
        float delta = target - current;
        while (delta > 180f) delta -= 360f;
        while (delta < -180f) delta += 360f;
        return current + delta / Math.max(1.0f, smooth);
    }
}