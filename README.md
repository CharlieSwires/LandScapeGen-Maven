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
| 2,048 | 2 × 2 | 1,024 + 1,024 |
| 2,046 | 2 × 2 | 1,024 + 1,022 |
| 4,096 | 4 × 4 | 1,024 + 1,024 + 1,024 + 1,024 |

The generator builds one 800 × 800 m landscape and splits it at tile boundaries. Border vertices are shared in world coordinates and written into each adjoining OBJ. Every tiled RAW has 1,025 × 1,025 samples, including both boundaries. Smaller edge tiles are resampled over their actual width and depth. All tiles use the same elevation range and vertical origin, giving matching height samples at the seams.

To export a full 4,096-edge landscape, allow roughly 2 GB of disk space and run the JAR with an explicit heap size.

```sh
java -Xmx512m -jar dist/landscape-gen-1.0.0.jar --export 42 4096
```

### Blender mesh import

Choose **File → Import → Wavefront (.obj)**. Use **−Z Forward** and **Y Up** to import the surface horizontally. For a tiled export, apply the same import transform to every OBJ and leave the pieces at a common origin.

### Import a whole landscape into Unity 6

Replace `unity/Assets/Editor/LandScapeGenTerrainImporter.cs` in this repository. Copy that script over the existing importer in your Unity project's `Assets/Editor` folder. Keep the existing script `.meta` file if Unity has already created one.

1. Open the scene you want to populate and make it the active scene.
2. Choose **Tools → LandScapeGen → Import Terrain…**. This opens a Unity Editor window.
3. Click **Browse…** and select one LandScapeGen export folder, the folder containing the tile files directly.
4. Choose an import mode, then click **Import into active scene**.

| Mode | Files read from the export folder | Scene result |
| --- | --- | --- |
| **RAW heightmaps (Unity Terrain)** | Each `terrain*.json` and its matching `.raw` | Editable Terrain objects with TerrainColliders. |
| **OBJ meshes** | Each `terrain*.obj` | Imported model instances. **Add MeshColliders** is enabled by default. |

The window imports the entire set under one parent in the active scene. Save the scene to keep the placement. Both modes support single-tile exports. A 4,096-edge export imports all 16 tiles in one operation.

**RAW placement.** Each RAW is a 16-bit height grid. Its matching JSON provides the resolution, horizontal origin and dimensions, base elevation and height range. The importer creates one `TerrainData.asset` per tile, positions the Terrain objects from the JSON and links the neighbouring tiles so their levels of detail meet at their borders. Keep the RAW and JSON files together. The source export folder can stay outside the Unity project.

**OBJ placement.** Every OBJ already contains its offset in its vertex coordinates. The importer copies the OBJs into the project and instantiates them at a shared origin, using Unity's normal model import. The script reads only the OBJ files in this mode, so the RAW and JSON files can be omitted.

**Unity `.meta` files.** Unity automatically creates these for imported OBJs, generated TerrainData assets and their folder. They store asset GUIDs and import settings. The saved scene stores the object transforms, with RAW tile placement computed from the JSON. Keep each asset and its `.meta` file together and commit both if you use Git.

Use RAW mode to avoid importing the large OBJ files into the Unity project. Unity Terrain renders its own height grid with levels of detail. Use OBJ mode when you need the exported mesh topology.

## Original notices

Original LandScapeGen © 2010 CEL Swires. All rights reserved. Non-commercial use permitted under the original source notice.

Diamond-square code adapted from the original Java port. Paul E. Martz © 1997. All rights reserved. Non-commercial use by individuals is permitted.
