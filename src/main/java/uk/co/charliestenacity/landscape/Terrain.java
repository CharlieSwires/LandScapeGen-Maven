package uk.co.charliestenacity.landscape;

import java.util.Random;

final class Terrain {
    static final int MAX_EDGES = 4096;
    static final int DEFAULT_ROUGHNESS = 50;
    static final int DEFAULT_HEIGHT = 100;
    static final int MAX_ROUGHNESS = 100;
    static final int MAX_HEIGHT = 2_000;
    static final double SIZE = 800.0;
    private static final double MOON_RADIUS = 1_738_100.0;

    final long seed;
    final int edges;
    final int roughness;
    final int stride;
    private final double[] heights;
    final double min;
    final double max;

    Terrain(long seed, int edges, int roughness, int craterHeight, int fractalHeight) {
        if (edges < 1 || edges > MAX_EDGES) {
            throw new IllegalArgumentException("Edges must be between 1 and " + MAX_EDGES + ".");
        }
        this.seed = seed;
        this.edges = edges;
        this.roughness = roughness;
        stride = edges + 1;
        heights = new double[stride * stride];

        int sourceEdges = 1;
        while (sourceEdges < edges) {
            sourceEdges *= 2;
        }
        double[][] base = fractal(seed, sourceEdges, roughness);
        for (int z = 0; z <= edges; z++) {
            for (int x = 0; x <= edges; x++) {
                double px = coordinate(x);
                double pz = coordinate(z);
                double radialSquared = px * px + pz * pz;
                double curvature = -radialSquared
                        / (MOON_RADIUS + Math.sqrt(MOON_RADIUS * MOON_RADIUS - radialSquared));
                heights[z * stride + x] = (fractalHeight / 100.0) * Math.max(0, 135 * sampleBase(base,
                        x * (double) sourceEdges / edges, z * (double) sourceEdges / edges)) + curvature;
            }
        }
        if (craterHeight > 0) {
            addCraters(craterHeight / 100.0);
        }
        double lowest = Double.POSITIVE_INFINITY;
        double highest = Double.NEGATIVE_INFINITY;
        for (double height : heights) {
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
        }
        min = lowest;
        max = highest;
    }

    static int parsePercentage(String input, String label, int maximum) {
        final int value;
        try {
            value = Integer.parseInt(input.trim());
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(label + " must be a whole number from 0 to " + maximum + ".", failure);
        }
        if (value < 0 || value > maximum) {
            throw new IllegalArgumentException(label + " must be a whole number from 0 to " + maximum + ".");
        }
        return value;
    }

    double coordinate(int index) {
        return SIZE * (index / (double) edges - 0.5);
    }

    int triangles() {
        return 2 * edges * edges;
    }

    double height(int x, int z) {
        return heights[z * stride + x];
    }

    // Sample the same diagonal and planar triangles used by both the OBJ and the preview.
    double sample(double x, double z) {
        int col = Math.min((int) x, edges - 1);
        int row = Math.min((int) z, edges - 1);
        double dx = x - col;
        double dz = z - row;
        double topRight = height(col + 1, row);
        double bottomLeft = height(col, row + 1);
        if (dx + dz <= 1) {
            double topLeft = height(col, row);
            return topLeft * (1 - dx - dz) + topRight * dx + bottomLeft * dz;
        }
        return height(col + 1, row + 1) * (dx + dz - 1)
                + topRight * (1 - dz) + bottomLeft * (1 - dx);
    }

    private void addCraters(double heightScale) {
        Random random = new Random(seed ^ 0x4e6f6f6e4c616e64L);
        double step = SIZE / edges;
        for (int crater = 0; crater < 200; crater++) {
            double x = random.nextDouble() * SIZE;
            double z = random.nextDouble() * SIZE;
            // Preserve the original power-law distribution, calibrated against a 512-cell tile.
            double referenceCells = Math.pow(10, (1.46 - Math.log10(Math.max(random.nextDouble(), 1e-12))) / 1.82);
            double radius = SIZE * Math.min(referenceCells / 512, 0.16);
            int fromX = Math.max(0, (int) Math.ceil((x - radius) / step));
            int toX = Math.min(edges, (int) Math.floor((x + radius) / step));
            int fromZ = Math.max(0, (int) Math.ceil((z - radius) / step));
            int toZ = Math.min(edges, (int) Math.floor((z + radius) / step));
            for (int row = fromZ; row <= toZ; row++) {
                for (int col = fromX; col <= toX; col++) {
                    double dx = (col * step - x) / radius;
                    double dz = (row * step - z) / radius;
                    double distanceSquared = dx * dx + dz * dz;
                    if (distanceSquared < 1) {
                        double distance = Math.sqrt(distanceSquared);
                        double bowl = 1 - smoothstep(0.22, 0.78, distance);
                        double rim = smoothstep(0.62, 0.81, distance)
                                * (1 - smoothstep(0.81, 1.0, distance));
                        heights[row * stride + col] += heightScale * radius * (0.075 * rim - 0.26 * bowl);
                    }
                }
            }
        }
    }

    private static double smoothstep(double start, double end, double x) {
        double t = Math.max(0, Math.min(1, (x - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }

    /*
     * Diamond-square adapted from the original LandscapeGen.java.
     * Written by Paul E. Martz, copyright 1997, all rights reserved.
     * Modified for Java by CEL Swires, copyright 2010, all rights reserved.
     * Non-commercial use by individuals is permitted.
     */
    private static double[][] fractal(long seed, int edges, int roughness) {
        double[][] grid = new double[edges + 1][edges + 1];
        Random random = new Random(seed);
        double amplitude = roughness / 100.0;
        // Higher persistence carries more of the random displacement into finer passes.
        double persistence = 0.25 + 0.5 * amplitude;
        for (int half = edges / 2; half > 0; half /= 2) {
            int step = 2 * half;
            for (int z = half; z < edges; z += step) {
                for (int x = half; x < edges; x += step) {
                    double corners = grid[z - half][x - half] + grid[z - half][x + half]
                            + grid[z + half][x - half] + grid[z + half][x + half];
                    grid[z][x] = corners / 4 + amplitude * (random.nextFloat() - 0.5);
                }
            }
            for (int z = 0; z < edges; z += half) {
                for (int x = (z + half) % step; x < edges; x += step) {
                    double neighbours = grid[z][(x - half + edges) % edges] + grid[z][(x + half) % edges]
                            + grid[(z - half + edges) % edges][x] + grid[(z + half) % edges][x];
                    double value = neighbours / 4 + amplitude * (random.nextFloat() - 0.5);
                    grid[z][x] = value;
                    if (z == 0) grid[edges][x] = value;
                    if (x == 0) grid[z][edges] = value;
                }
            }
            amplitude *= persistence;
        }
        return grid;
    }

    private static double sampleBase(double[][] grid, double x, double z) {
        int col = Math.min((int) x, grid.length - 2);
        int row = Math.min((int) z, grid.length - 2);
        double dx = x - col;
        double dz = z - row;
        double top = grid[row][col] * (1 - dx) + grid[row][col + 1] * dx;
        double bottom = grid[row + 1][col] * (1 - dx) + grid[row + 1][col + 1] * dx;
        return top * (1 - dz) + bottom * dz;
    }
}
