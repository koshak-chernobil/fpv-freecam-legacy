package com.mashk273.fpvfreecam.render;

import com.mashk273.fpvfreecam.multiplayer.DroneNetworkSync;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class DroneFlashlightManager {
    private static final Long2IntOpenHashMap ACTIVE_LIGHT = new Long2IntOpenHashMap();
    private static final Long2IntOpenHashMap APPLIED_LIGHT = new Long2IntOpenHashMap();
    private static final LongOpenHashSet DIRTY_SECTIONS = new LongOpenHashSet();
    private static volatile Vec3 beamOrigin = Vec3.ZERO;
    private static volatile Vec3 beamDir = new Vec3(0, 0, 1);
    private static volatile double beamReach = 24.0;
    private static volatile boolean beamActive = false;
    private static Vec3 lastCalcEye = Vec3.ZERO;
    private static Vec3 lastCalcLook = Vec3.ZERO;

    public static float getLastBeamDistance() { return (float) Math.max(1.2, beamReach); }

    public static int getDynamicLight(BlockPos pos) {
        if (!beamActive) return 0;
        int cached = ACTIVE_LIGHT.get(pos.asLong());
        if (cached > 0) return cached;
        double px = pos.getX() + 0.5 - beamOrigin.x, py = pos.getY() + 0.5 - beamOrigin.y, pz = pos.getZ() + 0.5 - beamOrigin.z;
        double along = px * beamDir.x + py * beamDir.y + pz * beamDir.z;
        if (along < -0.5 || along > beamReach + 2.0) return 0;
        double dx = px - beamDir.x * along, dy = py - beamDir.y * along, dz = pz - beamDir.z * along;
        double perpDist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double coneRadius = 1.6 + (along / 28.0) * 4.8;
        if (perpDist > coneRadius) return 0;
        return Math.min(15, (int) Math.round(15.0 * (1.0 - (Math.max(0.0, along) / 30.0) * 0.45) * (0.35 + 0.65 * (1.0 - perpDist / coneRadius))));
    }

    public static void tick(Minecraft mc, boolean active) {
        ClientLevel level = mc.level;
        Entity cam = mc.getCameraEntity();
        if (level == null || cam == null || !active || (!DroneNetworkSync.flashlightEnabled && !DroneNetworkSync.laserEnabled)) {
            clearAllLight(level);
            beamActive = false;
            beamReach = 18.0;
            return;
        }
        Vec3 eye = cam.getEyePosition(1.0f), look = cam.getViewVector(1.0f).normalize();
        double maxDist = 28.0;
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(maxDist)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, cam));
        beamOrigin = eye;
        beamDir = look;
        beamReach = (hit.getType() == HitResult.Type.BLOCK) ? hit.getLocation().distanceTo(eye) : maxDist;
        beamActive = DroneNetworkSync.flashlightEnabled;

        if (!beamActive) {
            clearAllLight(level);
            return;
        }
        if (eye.distanceToSqr(lastCalcEye) < 0.36 && look.distanceToSqr(lastCalcLook) < 0.001 && !APPLIED_LIGHT.isEmpty()) {
            return;
        }
        lastCalcEye = eye;
        lastCalcLook = look;

        ACTIVE_LIGHT.clear();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (double d = 0.5; d <= beamReach + 1.5; d += 1.2) {
            Vec3 center = eye.add(look.scale(d));
            double radius = 1.5 + (d / maxDist) * 4.5;
            int rInt = (int) Math.ceil(radius);
            int cx = (int) Math.floor(center.x), cy = (int) Math.floor(center.y), cz = (int) Math.floor(center.z);
            double rSq = radius * radius, distAtten = 1.0 - (d / (maxDist + 4.0)) * 0.35;
            for (int dx = -rInt; dx <= rInt; dx++) {
                for (int dy = -rInt; dy <= rInt; dy++) {
                    for (int dz = -rInt; dz <= rInt; dz++) {
                        double dist2 = dx * dx + dy * dy + dz * dz;
                        if (dist2 > rSq) continue;
                        int lv = (int) Math.round(15.0 * distAtten * (0.45 + 0.55 * (1.0 - Math.sqrt(dist2) / radius)));
                        if (lv <= 0) continue;
                        mpos.set(cx + dx, cy + dy, cz + dz);
                        long k = mpos.asLong();
                        if (lv > ACTIVE_LIGHT.get(k)) ACTIVE_LIGHT.put(k, Math.min(15, lv));
                    }
                }
            }
        }

        DIRTY_SECTIONS.clear();
        LongIterator it = APPLIED_LIGHT.keySet().iterator();
        while (it.hasNext()) {
            long k = it.nextLong();
            if (!ACTIVE_LIGHT.containsKey(k)) {
                writeBlockLight(level, k, 0);
                it.remove();
            }
        }
        for (Long2IntMap.Entry e : ACTIVE_LIGHT.long2IntEntrySet()) {
            long k = e.getLongKey();
            int nv = e.getIntValue();
            if (APPLIED_LIGHT.get(k) != nv) {
                if (writeBlockLight(level, k, nv)) APPLIED_LIGHT.put(k, nv);
            }
        }
        LongIterator sit = DIRTY_SECTIONS.iterator();
        while (sit.hasNext()) {
            long sp = sit.nextLong();
            level.setSectionRangeDirty(SectionPos.x(sp), SectionPos.y(sp), SectionPos.z(sp), SectionPos.x(sp), SectionPos.y(sp), SectionPos.z(sp));
        }
    }

    private static void clearAllLight(ClientLevel level) {
        if (APPLIED_LIGHT.isEmpty()) { ACTIVE_LIGHT.clear(); return; }
        DIRTY_SECTIONS.clear();
        if (level != null) {
            LongIterator it = APPLIED_LIGHT.keySet().iterator();
            while (it.hasNext()) writeBlockLight(level, it.nextLong(), 0);
            LongIterator sit = DIRTY_SECTIONS.iterator();
            while (sit.hasNext()) {
                long sp = sit.nextLong();
                level.setSectionRangeDirty(SectionPos.x(sp), SectionPos.y(sp), SectionPos.z(sp), SectionPos.x(sp), SectionPos.y(sp), SectionPos.z(sp));
            }
        }
        APPLIED_LIGHT.clear();
        ACTIVE_LIGHT.clear();
        lastCalcEye = Vec3.ZERO;
    }

    private static boolean writeBlockLight(ClientLevel level, long packedPos, int val) {
        int x = BlockPos.getX(packedPos), y = BlockPos.getY(packedPos), z = BlockPos.getZ(packedPos);
        SectionPos sp = SectionPos.of(x >> 4, y >> 4, z >> 4);
        DataLayer dl = level.getLightEngine().getLayerListener(LightLayer.BLOCK).getDataLayerData(sp);
        if (dl == null) return false;
        int lx = x & 15, ly = y & 15, lz = z & 15;
        int cur = dl.get(lx, ly, lz);
        if (val > cur || (val == 0 && cur > 0)) {
            dl.set(lx, ly, lz, val);
            DIRTY_SECTIONS.add(sp.asLong());
            return true;
        }
        return false;
    }
}
