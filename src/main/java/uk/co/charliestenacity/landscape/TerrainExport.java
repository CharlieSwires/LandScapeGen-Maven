package uk.co.charliestenacity.landscape;

import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class TerrainExport {
    private TerrainExport() {}

    static Path write(Terrain terrain, Path folder) throws IOException {
        Files.createDirectories(folder);
        Path output = Files.createTempDirectory(folder, "terrain-" + terrain.seed + "-" + terrain.edges + "-");
        Path mesh = output.resolve("terrain.obj");
        Path raw = output.resolve("terrain.raw");
        Path settings = output.resolve("terrain.json");
        try {
            writeObj(terrain, mesh);
            writeHeightmap(terrain, raw, settings);
            return output;
        } catch (IOException failure) {
            for (Path path : new Path[]{settings, raw, mesh, output}) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    private static void writeObj(Terrain terrain, Path path) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            writer.write("# LandScapeGen, Y up, one unit per metre\no LunarTerrain\ns off\n");
            for (int z = 0; z <= terrain.edges; z++) {
                for (int x = 0; x <= terrain.edges; x++) {
                    writer.write("v " + terrain.coordinate(x) + " " + terrain.height(x, z)
                            + " " + terrain.coordinate(z) + "\n");
                }
            }
            for (int z = 0; z < terrain.edges; z++) {
                for (int x = 0; x < terrain.edges; x++) {
                    int a = z * terrain.stride + x + 1;
                    int b = a + 1;
                    int c = a + terrain.stride;
                    int d = c + 1;
                    writer.write("f " + a + " " + c + " " + b + "\n");
                    writer.write("f " + b + " " + c + " " + d + "\n");
                }
            }
        }
    }

    private static void writeHeightmap(Terrain terrain, Path raw, Path settings) throws IOException {
        int intervals = 32;
        while (intervals < terrain.edges) {
            intervals *= 2;
        }
        double range = terrain.max - terrain.min;
        if (range == 0) {
            range = 1;
        }
        try (OutputStream writer = new BufferedOutputStream(Files.newOutputStream(raw))) {
            for (int z = 0; z <= intervals; z++) {
                for (int x = 0; x <= intervals; x++) {
                    double height = terrain.sample(x * (double) terrain.edges / intervals,
                            z * (double) terrain.edges / intervals);
                    int sample = (int) Math.round(65535 * (height - terrain.min) / range);
                    writer.write(sample & 255);
                    writer.write(sample >>> 8);
                }
            }
        }
        Files.writeString(settings, """
                {
                    "formatVersion": 1,
                    "heightmap": "terrain.raw",
                    "resolution": %d,
                    "size": %s,
                    "baseY": %s,
                    "heightRange": %s
                }
                """.formatted(intervals + 1, Terrain.SIZE, terrain.min, range));
    }
}
