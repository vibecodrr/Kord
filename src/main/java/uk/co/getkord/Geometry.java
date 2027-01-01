package uk.co.getkord;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Uses the server's eye position, target hitbox and block collision shapes. */
final class Geometry {
    private Geometry() {}

    static double attribute(Player player, Attribute key, double fallback) {
        var attribute = player.getAttribute(key);
        return attribute == null ? fallback : attribute.getValue();
    }

    static double distance(Vector eye, BoundingBox box) {
        double x = Math.max(0, Math.max(box.getMinX() - eye.getX(), eye.getX() - box.getMaxX()));
        double y = Math.max(0, Math.max(box.getMinY() - eye.getY(), eye.getY() - box.getMaxY()));
        double z = Math.max(0, Math.max(box.getMinZ() - eye.getZ(), eye.getZ() - box.getMaxZ()));
        return Math.sqrt(x * x + y * y + z * z);
    }

    static double range(Player player, boolean entity, double margin) {
        double base = entity ? attribute(player, Attribute.ENTITY_INTERACTION_RANGE, 3)
                : attribute(player, Attribute.BLOCK_INTERACTION_RANGE, 4.5);
        return base + margin + Math.clamp(player.getPing(), 0, 240) * (entity ? .0015 : .00065);
    }

    static boolean behind(Location eye, BoundingBox box) {
        Vector delta = box.getCenter().subtract(eye.toVector());
        double radius = box.getMax().subtract(box.getMin()).length() / 2;
        return delta.dot(eye.getDirection()) < -radius - .25;
    }

    static boolean visible(Location eye, BoundingBox box, Block target, boolean opaqueOnly) {
        World world = eye.getWorld();
        Vector origin = eye.toVector();
        if (box.contains(origin)) return true;
        if (opaqueOnly && !pathLoaded(world, origin, box.getCenter())) return true;
        // A narrow opening can expose a face while hiding the centre and corners.
        if (target != null) {
            var direct = world.rayTraceBlocks(eye, eye.getDirection(),
                    Math.min(12, origin.distance(box.getCenter()) + 1), FluidCollisionMode.NEVER, true);
            if (direct != null && target.equals(direct.getHitBlock())) return true;
        }
        return anyVisible(box, sample -> {
            Vector ray = sample.subtract(origin);
            double length = ray.length();
            if (length < .04) return true;
            ray.multiply(1.0 / length);
            RayTraceResult result = opaqueOnly
                    ? world.rayTraceBlocks(eye, ray, length - .02, FluidCollisionMode.NEVER, true,
                            b -> b.getType().isOccluding())
                    : world.rayTraceBlocks(eye, ray, length - .02, FluidCollisionMode.NEVER, true);
            if (result == null || result.getHitBlock() == null || result.getHitBlock().equals(target)) return true;
            // Transparent panes still stop interactions, but never conceal players behind glass.
            return opaqueOnly && !result.getHitBlock().getType().isOccluding();
        });
    }

    static boolean anyVisible(BoundingBox box, java.util.function.Predicate<Vector> test) {
        if (test.test(box.getCenter())) return true;
        for (int side = 0; side < 2; ++side) {
            Vector edge = side == 0 ? box.getMin() : box.getMax();
            Vector c = box.getCenter();
            if (test.test(c.clone().setX(edge.getX())) || test.test(c.clone().setY(edge.getY()))
                    || test.test(c.clone().setZ(edge.getZ()))) return true;
        }
        // A narrow opening can expose only one corner.
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? box.getMinX() : box.getMaxX();
            double y = (i & 2) == 0 ? box.getMinY() : box.getMaxY();
            double z = (i & 4) == 0 ? box.getMinZ() : box.getMaxZ();
            if (test.test(new Vector(x, y, z).multiply(.98).add(box.getCenter().multiply(.02)))) return true;
        }
        return false;
    }

    private static boolean pathLoaded(World world, Vector a, Vector b) {
        int x1 = Math.min(a.getBlockX(), b.getBlockX()) - 1;
        int x2 = Math.max(a.getBlockX(), b.getBlockX()) + 1;
        int z1 = Math.min(a.getBlockZ(), b.getBlockZ()) - 1;
        int z2 = Math.max(a.getBlockZ(), b.getBlockZ()) + 1;
        for (int x = x1 >> 4; x <= x2 >> 4; x++)
            for (int z = z1 >> 4; z <= z2 >> 4; z++)
                if (!world.isChunkLoaded(x, z)) return false;
        return true;
    }

    static BoundingBox box(Block block) {
        return new BoundingBox(block.getX(), block.getY(), block.getZ(),
                block.getX() + 1, block.getY() + 1, block.getZ() + 1);
    }

    static boolean invalid(Entity target, Player player) {
        return target == player || target.getWorld() != player.getWorld();
    }
}
