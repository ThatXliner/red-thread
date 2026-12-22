package io.github.thatxliner.redthread.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Walkable routes through real generated terrain, found by breadth-first search over floor cells. */
final class CaveFinder {
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[] DY = {0, 1, -1, -2, -3};

    private final ServerLevel level;
    private final int minX;
    private final int minZ;
    private final int size;
    private final int[] surface;

    CaveFinder(ServerLevel level, BlockPos center, int radius) {
        this.level = level;
        this.minX = center.getX() - radius;
        this.minZ = center.getZ() - radius;
        this.size = radius * 2;
        this.surface = new int[size * size];
        for (int cx = minX >> 4; cx <= (minX + size) >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= (minZ + size) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                surface[x * size + z] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, minX + x, minZ + z);
            }
        }
    }

    int surfaceY(int x, int z) {
        return surface[(x - minX) * size + (z - minZ)];
    }

    int depth(BlockPos p) {
        return surfaceY(p.getX(), p.getZ()) - p.getY();
    }

    /** From a surface cell down to the deepest cave floor reachable within {@code maxLength} steps. */
    List<BlockPos> caveFromSurface(int minDepth, int minLength, int maxLength) {
        List<BlockPos> sources = new ArrayList<>();
        for (int x = minX + 8; x < minX + size - 8; x++) {
            for (int z = minZ + 8; z < minZ + size - 8; z++) {
                BlockPos p = new BlockPos(x, surfaceY(x, z), z);
                if (walkable(p)) {
                    sources.add(p);
                }
            }
        }
        return search(sources, maxLength, (p, d) -> d >= minLength && depth(p) >= minDepth ? depth(p) * 2.0 + d * 0.3 : Double.NEGATIVE_INFINITY, false);
    }

    /** From {@code start}, the reachable cell scoring highest, never leaving the surface if {@code surfaceOnly}. */
    List<BlockPos> from(BlockPos start, int maxLength, ToDoubleFunction<BlockPos> score, boolean surfaceOnly) {
        return search(List.of(start), maxLength, (p, d) -> score.applyAsDouble(p) + d * 0.05, surfaceOnly);
    }

    interface Score {
        double of(BlockPos cell, int steps);
    }

    private List<BlockPos> search(List<BlockPos> sources, int maxLength, Score score, boolean surfaceOnly) {
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        Map<BlockPos, Integer> dist = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos s : sources) {
            parent.put(s, s);
            dist.put(s, 0);
            queue.add(s);
        }
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            int d = dist.get(cur);
            double sc = score.of(cur, d);
            if (d > 0 && sc > Double.NEGATIVE_INFINITY && sc > bestScore) {
                bestScore = sc;
                best = cur;
            }
            if (d >= maxLength) {
                continue;
            }
            for (int[] dir : DIRS) {
                for (int dy : DY) {
                    BlockPos n = cur.offset(dir[0], dy, dir[1]);
                    if (!inside(n) || parent.containsKey(n) || !walkable(n) || !clear(cur, n)) {
                        continue;
                    }
                    if (surfaceOnly && Math.abs(depth(n)) > 0) {
                        continue;
                    }
                    parent.put(n, cur);
                    dist.put(n, d + 1);
                    queue.add(n);
                    break;
                }
            }
        }
        if (best == null) {
            return List.of();
        }
        List<BlockPos> path = new ArrayList<>();
        for (BlockPos p = best; ; p = parent.get(p)) {
            path.add(p);
            if (parent.get(p).equals(p)) {
                break;
            }
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * An open-air camera spot {@code minDist..maxDist} from {@code anchor} that scores highest, so
     * screenshots are never taken from inside rock.
     */
    BlockPos cameraSpot(BlockPos anchor, int minDist, int maxDist, boolean needSky, ToDoubleFunction<BlockPos> score) {
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int dx = -maxDist; dx <= maxDist; dx += 2) {
            for (int dz = -maxDist; dz <= maxDist; dz += 2) {
                for (int dy = -maxDist; dy <= maxDist; dy += 2) {
                    BlockPos p = anchor.offset(dx, dy, dz);
                    double d2 = p.distSqr(anchor);
                    if (d2 < minDist * minDist || d2 > maxDist * maxDist || !inside(p)
                            || !roomy(p) || (needSky && !level.canSeeSky(p))) {
                        continue;
                    }
                    double sc = score.applyAsDouble(p);
                    if (sc > bestScore) {
                        bestScore = sc;
                        best = p;
                    }
                }
            }
        }
        return best;
    }

    private boolean roomy(BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
            if (!passable(q)) {
                return false;
            }
        }
        return true;
    }

    private boolean inside(BlockPos p) {
        return p.getX() >= minX && p.getX() < minX + size && p.getZ() >= minZ && p.getZ() < minZ + size
                && p.getY() > level.getMinY() + 1;
    }

    /** Head room for stepping from {@code a} to the neighbouring column {@code b}. */
    private boolean clear(BlockPos a, BlockPos b) {
        if (b.getY() > a.getY()) {
            return passable(a.above(2));
        }
        for (int y = b.getY() + 2; y <= a.getY() + 1; y++) {
            if (!passable(new BlockPos(b.getX(), y, b.getZ()))) {
                return false;
            }
        }
        return true;
    }

    boolean walkable(BlockPos p) {
        return passable(p) && passable(p.above()) && solid(p.below());
    }

    boolean passable(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }

    private boolean solid(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }
}
