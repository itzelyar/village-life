package com.villagelife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.LogicalSide;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Every village gets exactly one Miner's Home and one Military Base.
 * When a player is inside a village, the mod checks whether the village already has a Mining Table and a
 * Weapon Rack. If not, it places the missing building on flat ground just outside the village, with its
 * entrance facing the village, and fills the ground under it so it doesn't float.
 * The Miner's Home gets two villagers (they become Miners); the Military Base comes with 3 Fighters.
 */
public final class ExtraBuildings {
    private ExtraBuildings() {}

    private record Building(String template, Direction entrance, boolean isMiner) {}
    private static final Building MINERS_HOME = new Building("village/miners_home", Direction.NORTH, true);
    private static final Building MILITARY_BASE = new Building("village/military_base", Direction.WEST, false);

    /** Villages already handled this session (by the corner of the village's area). */
    private static final Set<Long> DONE = new HashSet<>();

    public static void register() {
        TickEvent.PlayerTickEvent.Post.BUS.addListener(ExtraBuildings::onPlayerTick);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        Player player = event.player();
        if (event.side() != LogicalSide.SERVER || player.tickCount % 100 != 0 || !(player.level() instanceof ServerLevel level)) return;
        StructureStart village = villageAt(level, player.blockPosition());
        if (village == null) return;
        BoundingBox box = village.getBoundingBox();
        long key = (((long) box.minX()) << 32 ^ (box.minZ() & 0xFFFFFFFFL)) ^ ((long) level.dimension().hashCode() << 16);
        if (DONE.contains(key)) return;

        BlockPos center = box.getCenter();
        int radius = Math.max(box.getXSpan(), box.getZSpan()) / 2 + 24;
        if (!level.hasChunksAt(box.minX() - 24, box.minZ() - 24, box.maxX() + 24, box.maxZ() + 24)) return; // wait until it's all loaded

        boolean hasMiner = has(level, center, radius, VillageLife.MINER_POI.getKey());
        boolean hasBase = has(level, center, radius, VillageLife.FIGHTER_POI.getKey());
        BoundingBox placed = null;
        if (!hasMiner) placed = place(level, box, MINERS_HOME, null);
        if (!hasBase) place(level, box, MILITARY_BASE, placed);
        DONE.add(key);
    }

    private static StructureStart villageAt(ServerLevel level, BlockPos pos) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, it.unimi.dsi.fastutil.longs.LongSet> e : level.structureManager().getAllStructuresAt(pos).entrySet()) {
            if (!registry.wrapAsHolder(e.getKey()).is(StructureTags.VILLAGE)) continue;
            StructureStart start = level.structureManager().getStructureAt(pos, e.getKey());
            if (start != null && start.isValid()) return start;
        }
        return null;
    }

    private static boolean has(ServerLevel level, BlockPos center, int radius,
                               net.minecraft.resources.ResourceKey<net.minecraft.world.entity.ai.village.poi.PoiType> poi) {
        return level.getPoiManager().findClosest(h -> h.is(poi), center, radius, PoiManager.Occupancy.ANY).isPresent();
    }

    // ------------------------------------------------------------------ placing

    private static BoundingBox place(ServerLevel level, BoundingBox village, Building b, BoundingBox avoid) {
        Optional<StructureTemplate> found = level.getStructureManager().get(VillageLife.id(b.template()));
        if (found.isEmpty()) return null;
        StructureTemplate template = found.get();
        BlockPos center = village.getCenter();

        BoundingBox best = null;
        StructurePlaceSettings bestSettings = null;
        BlockPos bestPos = null;
        int bestScore = Integer.MAX_VALUE;
        // try spots along all 4 sides of the village, just outside it
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction facing = side.getOpposite(); // the entrance faces the village
            Rotation rot = rotationFor(b.entrance(), facing);
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot)
                    .addProcessor(JigsawReplacementProcessor.INSTANCE);
            BoundingBox local = template.getBoundingBox(settings, BlockPos.ZERO);
            int w = local.getXSpan(), d = local.getZSpan();
            for (int along = -24; along <= 24; along += 6) {
                int x, z;
                switch (side) {
                    case NORTH -> { x = center.getX() + along - w / 2; z = village.minZ() - 3 - d; }
                    case SOUTH -> { x = center.getX() + along - w / 2; z = village.maxZ() + 4; }
                    case WEST -> { x = village.minX() - 3 - w; z = center.getZ() + along - d / 2; }
                    default -> { x = village.maxX() + 4; z = center.getZ() + along - d / 2; }
                }
                int[] h = ground(level, x, z, w, d);
                if (h == null) continue;
                int score = (h[1] - h[0]) * 10 + Math.abs(along);
                if (h[1] - h[0] > 3 || score >= bestScore) continue;
                // where the template's corner must go so its box starts at (x, y, z)
                BlockPos origin = new BlockPos(x - local.minX(), h[2], z - local.minZ());
                BoundingBox world = template.getBoundingBox(settings, origin);
                if (avoid != null && world.inflatedBy(2).intersects(avoid)) continue;
                best = world; bestSettings = settings; bestPos = origin; bestScore = score;
            }
        }
        if (best == null) return null;

        // fill the ground under the building, then place it
        BlockState fill = Blocks.DIRT.defaultBlockState();
        for (int x = best.minX(); x <= best.maxX(); x++) {
            for (int z = best.minZ(); z <= best.maxZ(); z++) {
                for (int y = best.minY() - 1; y >= best.minY() - 8; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (!s.canBeReplaced() && s.getFluidState().isEmpty()) break;
                    level.setBlock(p, y == best.minY() - 1 ? Blocks.COBBLESTONE.defaultBlockState() : fill, 2);
                }
            }
        }
        template.placeInWorld(level, bestPos, bestPos, bestSettings, level.getRandom(), 2);

        if (b.isMiner()) { // two villagers move in; they take the Mining Tables and become Miners
            for (int i = 0; i < 2; i++) {
                Villager v = EntityTypes.VILLAGER.create(level, EntitySpawnReason.STRUCTURE);
                if (v == null) continue;
                BlockPos c = best.getCenter();
                v.setPos(c.getX() + 0.5, best.minY() + 1, c.getZ() + 0.5);
                v.setPersistenceRequired();
                level.addFreshEntity(v);
            }
        }
        VillageLife.LOGGER.info("Village Life: placed {} at {}", b.template(), bestPos);
        return best;
    }

    /** The rotation that turns the template's entrance side to face `want`. */
    private static Rotation rotationFor(Direction entrance, Direction want) {
        for (Rotation r : Rotation.values()) if (r.rotate(entrance) == want) return r;
        return Rotation.NONE;
    }

    /** {min, max, floorY} of the ground over the footprint, or null if there's water there. */
    private static int[] ground(ServerLevel level, int x, int z, int w, int d) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        int[][] samples = {{0, 0}, {w - 1, 0}, {0, d - 1}, {w - 1, d - 1}, {w / 2, d / 2}, {w / 2, 0}, {0, d / 2}, {w - 1, d / 2}, {w / 2, d - 1}};
        for (int[] s : samples) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + s[0], z + s[1]);
            BlockPos below = new BlockPos(x + s[0], y - 1, z + s[1]);
            if (!level.getFluidState(below).isEmpty() && level.getFluidState(below).is(Fluids.WATER)) return null;
            min = Math.min(min, y); max = Math.max(max, y); sum += y; n++;
        }
        // the floor (y = 0 of the template) sits on the ground level: one below the first air block
        return new int[] {min, max, Math.round((float) sum / n) - 1};
    }
}
