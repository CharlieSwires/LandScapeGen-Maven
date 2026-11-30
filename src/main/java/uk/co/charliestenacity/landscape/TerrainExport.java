package uk.co.charliestenacity.landscape;

import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class TerrainExport {
    static final int MAX_TILE_EDGES = 1024;

    private TerrainExport() {}

    static Path write(Terrain terrain, Path folder) throws IOException {
        Files.createDirectories(folder);
        Path output = Files.createTempDirectory(folder, "terrain-" + terrain.seed + "-" + terrain.edges + "-");
        int tiles = (terrain.edges + MAX_TILE_EDGES - 1) / MAX_TILE_EDGES;
        try {
            for (int z = 0; z < tiles; z++) {
                for (int x = 0; x < tiles; x++) {
                    String name = tiles == 1 ? "terrain" : "terrain" + x + "-" + z;
                    int startX = x * MAX_TILE_EDGES;
                    int startZ = z * MAX_TILE_EDGES;
                    int endX = Math.min(startX + MAX_TILE_EDGES, terrain.edges);
                    int endZ = Math.min(startZ + MAX_TILE_EDGES, terrain.edges);
                    writeObj(terrain, output.resolve(name + ".obj"), startX, startZ, endX, endZ);
                    writeHeightmap(terrain, output, name, startX, startZ, endX, endZ, tiles > 1);
                }
            }
            return output;
        } catch (IOException failure) {
            try {
                try (var files = Files.newDirectoryStream(output)) {
                    for (Path path : files) {
                        Files.delete(path);
                    }
                }
                Files.delete(output);
            } catch (IOException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private static void writeObj(Terrain terrain, Path path, int startX, int startZ, int endX, int endZ)
            throws IOException {
        int stride = endX - startX + 1;
        String[] xCoordinates = new String[stride];
        for (int x = 0; x < stride; x++) {
            xCoordinates[x] = Double.toString(terrain.coordinate(startX + x));
        }
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            writer.write("# LandScapeGen, Y up, one unit per metre\no LunarTerrain\ns off\n");
            for (int z = startZ; z <= endZ; z++) {
                String zCoordinate = Double.toString(terrain.coordinate(z));
                for (int x = startX; x <= endX; x++) {
                    writer.write("v " + xCoordinates[x - startX] + " " + terrain.height(x, z)
                            + " " + zCoordinate + "\n");
                }
            }
            for (int z = 0; z < endZ - startZ; z++) {
                for (int x = 0; x < stride - 1; x++) {
                    int a = z * stride + x + 1;
                    int b = a + 1;
                    int c = a + stride;
                    int d = c + 1;
                    writer.write("f " + a + " " + c + " " + b + "\n");
                    writer.write("f " + b + " " + c + " " + d + "\n");
                }
            }
        }
    }

    private static void writeHeightmap(Terrain terrain, Path output, String name,
            int startX, int startZ, int endX, int endZ, boolean tiled) throws IOException {
        int intervals = 32;
        int edgesX = endX - startX;
        int edgesZ = endZ - startZ;
        while (intervals < Math.max(edgesX, edgesZ)) {
            intervals *= 2;
        }
        // All tiles use the same vertical origin and range, so shared RAW samples quantize identically.
        if (tiled) {
            intervals = MAX_TILE_EDGES;
        }
        double range = terrain.max - terrain.min;
        if (range == 0) {
            range = 1;
        }
        String rawName = name + ".raw";
        try (OutputStream writer = new BufferedOutputStream(Files.newOutputStream(output.resolve(rawName)))) {
            for (int z = 0; z <= intervals; z++) {
                double sourceZ = startZ + z * (double) edgesZ / intervals;
                for (int x = 0; x <= intervals; x++) {
                    double sourceX = startX + x * (double) edgesX / intervals;
                    double height = terrain.sample(sourceX, sourceZ);
                    int sample = (int) Math.round(65535 * (height - terrain.min) / range);
                    writer.write(sample & 255);
                    writer.write(sample >>> 8);
                }
            }
        }
        String settings;
        if (tiled) {
            double originX = terrain.coordinate(startX);
            double originZ = terrain.coordinate(startZ);
            settings = """
                    {
                        "formatVersion": 2,
                        "heightmap": "%s",
                        "resolution": %d,
                        "originX": %s,
                        "originZ": %s,
                        "sizeX": %s,
                        "sizeZ": %s,
                        "baseY": %s,
                        "heightRange": %s
                    }
                    """.formatted(rawName, intervals + 1, originX, originZ,
                            terrain.coordinate(endX) - originX, terrain.coordinate(endZ) - originZ, terrain.min, range);
        } else {
            settings = """
                    {
                        "formatVersion": 1,
                        "heightmap": "terrain.raw",
                        "resolution": %d,
                        "size": %s,
                        "baseY": %s,
                        "heightRange": %s
                    }
                    """.formatted(intervals + 1, Terrain.SIZE, terrain.min, range);
        }
        Files.writeString(output.resolve(name + ".json"), settings);
    }
}
