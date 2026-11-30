# LandScapeGen

Generate a seeded lunar landscape, rotate the shaded triangle mesh in Swing and export it for Blender or Unity. This Maven project is based on Charlie Swires's LandScapeGen, commit `557acc9`.

## Run or build

The ZIP includes a ready-to-run JAR under `dist/`. Java 17 or newer is required.

```sh
java -jar dist/landscape-gen-1.0.0.jar
java -jar dist/landscape-gen-1.0.0.jar 42 300 75 60 80
java -jar dist/landscape-gen-1.0.0.jar --export 42 300 75 60 80
```

In Eclipse IDE for Java Developers, choose **File → Import → Maven → Existing Maven Projects** and select the folder containing `pom.xml`. Run `LandscapeGen.java` as a Java Application, or use **Run As → Maven build…** with the goal `clean package`. From a terminal, `mvn clean package` creates `target/landscape-gen-1.0.0.jar`. The app has no third-party runtime libraries.

## Generate and view a tile

Enter a signed 64-bit seed and a whole-number edge count from 1 to 4,096. The edge count is the number of segments along a square side. The full landscape has `(edges + 1)²` grid vertices and exactly `2 × edges²` triangular faces. For example, 300 edges produces 180,000 faces. Power-of-two counts are optional.

Enter **Roughness (%)** after the edge count. At 0%, the tile has craters and lunar curvature with no fractal relief. Higher values add stronger fractal relief and retain more fine-scale detail. The default of 50% reproduces the previous terrain for the same seed and edge count. The CLI still accepts seed and edges alone.

**Crater height (%)** scales rim height and bowl depth together. At 0% the craters have no vertical relief. **Fractal height (%)** scales the height of the diamond-square terrain independently of roughness, which also controls the relative strength of fine detail. Both height settings accept whole percentages from 0 to 2,000 and default to 100%. Enter `1000` for ten times the default height. Lunar curvature is applied independently. The CLI argument order is seed, edges, roughness, crater height, fractal height. Trailing settings can be omitted.

Click **Generate** to build the mesh. Above 1,024 edges, the interactive preview samples at most 1,024 edges per side. Export uses the full resolution. Drag horizontally for yaw and vertically for pitch. Click the preview to focus it, then use **Left** and **Right** for roll.

The tile measures 800 × 800 m. Crater positions, radii and depths are defined in metres from the seed. As the mesh gets finer, the same crater spans more triangles and its rim and floor gain detail. At low edge counts, the smallest craters can fall between vertices and disappear. The generator retains diamond-square terrain and the original crater size distribution, with a maximum radius of 16% of tile width and a new smooth bowl-and-rim profile.

## Export

The ZIP includes an example export for seed 42, 128 edges and 50% roughness in `example/`.

Click **Export** and select a destination directory. Headless export writes under `exports/` in the working directory. Each export creates a new subfolder containing these files.

| File | Use |
| --- | --- |
| `terrain.obj` | Wavefront OBJ with the exact generated triangle count. Coordinates are Y-up and one unit equals one metre. |
| `terrain.raw` | Headerless unsigned 16-bit little-endian Unity heightmap. Samples run along X within each row, with rows increasing along Z. |
| `terrain.json` | Import settings with heightmap resolution, tile size, minimum elevation and vertical range. Keep it next to `terrain.raw`. |

### Tiled export

For up to 1,024 edges, the export uses the three filenames above. Larger exports use `terrain<X>-<Z>.obj`, `.raw` and `.json`, with zero-based indices. The first index runs along X and the second along Z.

| Edges per side | Tile grid | Edges along each axis |
| --- | --- | --- |
| 2,046 | 2 × 2 | 1,024 + 1,022 |
| 4,096 | 4 × 4 | 1,024 + 1,024 + 1,024 + 1,024 |

The generator builds one 800 × 800 m landscape and splits it at tile boundaries. Border vertices are shared in world coordinates and written into each adjoining OBJ. Every tiled RAW has 1,025 × 1,025 samples, including both boundaries. Smaller edge tiles are resampled over their actual width and depth. All tiles use the same elevation range and vertical origin, giving matching height samples at the seams.

To export a full 4,096-edge landscape, allow roughly 2 GB of disk space and run the JAR with an explicit heap size.

```sh
java -Xmx512m -jar dist/landscape-gen-1.0.0.jar --export 42 4096
```

### Blender or Unity mesh

In Blender, choose **File → Import → Wavefront (.obj)**. For a tiled OBJ import, keep the same transform and origin for every piece. Use **−Z Forward** and **Y Up** to import the surface horizontally. For a Unity mesh, copy `terrain.obj` into your project's `Assets` folder and use the imported model. To compare it against Unity Terrain, check the model import scale and axis conversion.

### Unity 6 editable Terrain

1. Copy `unity/Assets/Editor/LandScapeGenTerrainImporter.cs` to the `Assets/Editor` folder of your Unity project.
2. Open the target scene and choose **Tools → LandScapeGen → Import Terrain…**. Select the exported `terrain.json` or one numbered tile JSON. For tiled exports, repeat for each JSON. The importer reads the tile size and position from the JSON.
3. Unity creates a native TerrainData asset in `Assets` and places the Terrain object with its TerrainCollider in the scene. Save the scene.

For single-tile exports the generator selects the smallest size that provides at least as many intervals per side as the source mesh, with a minimum of 32 intervals. For example, 300 edges exports a 513 × 513 heightmap. Where resolutions differ, the exporter samples the generated triangles. Unity Terrain uses its own grid and level of detail. Use the OBJ when you need the original faces and diagonal layout.

You can also use **Terrain Settings → Import Raw** in Unity, with 16-bit depth, Windows byte order, and the dimensions from `terrain.json`. For numbered tiles use dimensions `(sizeX, heightRange, sizeZ)` and position `(originX, baseY, originZ)`. For a single tile use dimensions `(size, heightRange, size)` and position `(-size/2, baseY, -size/2)`. Check that the first RAW row maps to the terrain's minimum Z edge. The included importer applies those settings automatically.

## Original notices

Original LandScapeGen © 2010 CEL Swires. All rights reserved. Non-commercial use permitted under the original source notice.

Diamond-square code adapted from the original Java port. Paul E. Martz © 1997. All rights reserved. Non-commercial use by individuals is permitted.
