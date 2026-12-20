package com.mashk273.fpvfreecam.multiplayer;
import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.physics.DroneFlightPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
public class DroneNetworkSync {
public static boolean flashlightEnabled = false;
    public static boolean laserEnabled = false;
public static class RemoteDrone {
public final UUID ownerId;
public String ownerName = "Drone";
public double x, y, z;
public float yaw, pitch, roll;
public int ledColor;
public String style = "RACING";
public boolean flashlightOn;
public long lastUpdateMs;
public RemoteDrone(UUID ownerId) {
this.ownerId = ownerId;
}
}
public static final Map<UUID, RemoteDrone> REMOTE_DRONES = new ConcurrentHashMap<>();
public static byte[] encodeLocalDronePacket(Entity cam) {
Minecraft mc = Minecraft.getInstance();
if (mc.player == null || cam == null) return null;
FpvConfig cfg = FpvConfig.INSTANCE;
UUID uuid = mc.player.getUUID();
String name = mc.player.getName().getString();
String style = cfg.droneVisualStyle != null ? cfg.droneVisualStyle : "RACING";
byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
byte[] styleBytes = style.getBytes(StandardCharsets.UTF_8);
ByteBuffer buf = ByteBuffer.allocate(16 + 24 + 12 + 4 + 1 + 4 + nameBytes.length + 4 + styleBytes.length);
buf.putLong(uuid.getMostSignificantBits());
buf.putLong(uuid.getLeastSignificantBits());
buf.putDouble(cam.getX());
buf.putDouble(cam.getY());
buf.putDouble(cam.getZ());
buf.putFloat(cam.getYRot());
buf.putFloat(cam.getXRot());
buf.putFloat(DroneFlightPhysics.getRoll());
buf.putInt(cfg.droneLedColor);
buf.put((byte) (flashlightEnabled ? 1 : 0));
buf.putInt(nameBytes.length);
buf.put(nameBytes);
buf.putInt(styleBytes.length);
buf.put(styleBytes);
return buf.array();
}
public static void handleIncomingPacket(byte[] data) {
if (data == null || data.length < 65) return;
ByteBuffer buf = ByteBuffer.wrap(data);
UUID uuid = new UUID(buf.getLong(), buf.getLong());
Minecraft mc = Minecraft.getInstance();
if (mc.player != null && mc.player.getUUID().equals(uuid)) return;
RemoteDrone drone = REMOTE_DRONES.computeIfAbsent(uuid, RemoteDrone::new);
drone.x = buf.getDouble();
drone.y = buf.getDouble();
drone.z = buf.getDouble();
drone.yaw = buf.getFloat();
drone.pitch = buf.getFloat();
drone.roll = buf.getFloat();
drone.ledColor = buf.getInt();
drone.flashlightOn = buf.get() == 1;
int nameLen = buf.getInt();
if (nameLen > 0 && nameLen <= 64 && buf.remaining() >= nameLen) {
byte[] nb = new byte[nameLen];
buf.get(nb);
drone.ownerName = new String(nb, StandardCharsets.UTF_8);
}
int styleLen = buf.getInt();
if (styleLen > 0 && styleLen <= 32 && buf.remaining() >= styleLen) {
byte[] sb = new byte[styleLen];
buf.get(sb);
drone.style = new String(sb, StandardCharsets.UTF_8);
}
drone.lastUpdateMs = System.currentTimeMillis();
}
public static void cleanupStale() {
long now = System.currentTimeMillis();
REMOTE_DRONES.entrySet().removeIf(e -> now - e.getValue().lastUpdateMs > 2000L);
}
}
