/*
 * Original LandScapeGen by CEL Swires, copyright 2010, all rights reserved.
 * Non-commercial use permitted under the original source notice.
 */
package uk.co.charliestenacity.landscape;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Path;
import javax.swing.SwingUtilities;

public final class LandscapeGen {
    private LandscapeGen() {}

    public static void main(String[] args) {
        try {
            if (args.length == 1 && args[0].equals("--help")) {
                usage();
                return;
            }
            boolean export = args.length > 0 && args[0].equals("--export");
            int first = export ? 1 : 0;
            int count = args.length - first;
            if ((count < 2 || count > 5) && (export || count != 0)) {
                throw new IllegalArgumentException("Expected seed and edges, optionally followed by roughness, crater height and fractal height.");
            }
            long seed = count == 0 ? 42 : Long.parseLong(args[first]);
            int edges = count == 0 ? 256 : Integer.parseInt(args[first + 1]);
            int roughness = count >= 3
                    ? Terrain.parsePercentage(args[first + 2], "Roughness", Terrain.MAX_ROUGHNESS) : Terrain.DEFAULT_ROUGHNESS;
            int craterHeight = count >= 4
                    ? Terrain.parsePercentage(args[first + 3], "Crater height", Terrain.MAX_HEIGHT) : Terrain.DEFAULT_HEIGHT;
            int fractalHeight = count == 5
                    ? Terrain.parsePercentage(args[first + 4], "Fractal height", Terrain.MAX_HEIGHT) : Terrain.DEFAULT_HEIGHT;
            if (edges < 1 || edges > Terrain.MAX_EDGES) {
                throw new IllegalArgumentException("Edges must be between 1 and " + Terrain.MAX_EDGES + ".");
            }
            if (export) {
                Terrain terrain = new Terrain(seed, edges, roughness, craterHeight, fractalHeight);
                Path output = TerrainExport.write(terrain, Path.of("exports"));
                System.out.printf("%,d triangles exported to %s%n", terrain.triangles(), output.toAbsolutePath());
                return;
            }
            if (GraphicsEnvironment.isHeadless()) {
                throw new IllegalArgumentException("A desktop is required for the viewer. Use --export in headless mode.");
            }
            SwingUtilities.invokeLater(() -> new TerrainViewer(seed, edges, roughness, craterHeight, fractalHeight).setVisible(true));
        } catch (IOException | IllegalArgumentException failure) {
            System.err.println(failure.getMessage());
            usage();
            System.exit(2);
        }
    }

    private static void usage() {
        System.out.println("Usage: java -jar landscape-gen-1.0.0.jar [seed edges [roughness [craterHeight [fractalHeight]]]]");
        System.out.println("       java -jar landscape-gen-1.0.0.jar --export seed edges [roughness [craterHeight [fractalHeight]]]");
        System.out.println("Whole-number ranges: roughness 0–100%, crater and fractal heights 0–2000%. Defaults: roughness 50, crater height 100, fractal height 100.");
    }
}
