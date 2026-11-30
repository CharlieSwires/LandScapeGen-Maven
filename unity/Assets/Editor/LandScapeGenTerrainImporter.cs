using System;
using System.IO;
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;

public static class LandScapeGenTerrainImporter
{
    [Serializable]
    private sealed class Settings
    {
        public int formatVersion;
        public string heightmap;
        public int resolution;
        public float size;
        public float originX;
        public float originZ;
        public float sizeX;
        public float sizeZ;
        public float baseY;
        public float heightRange;
    }

    [MenuItem("Tools/LandScapeGen/Import Terrain...")]
    private static void Import()
    {
        string path = EditorUtility.OpenFilePanel("Select a LandScapeGen terrain JSON", "", "json");
        if (string.IsNullOrEmpty(path))
            return;

        TerrainData data = null;
        try
        {
            Settings settings = JsonUtility.FromJson<Settings>(File.ReadAllText(path));
            string name = Path.GetFileNameWithoutExtension(path);
            if (settings == null || (settings.formatVersion != 1 && settings.formatVersion != 2)
                || settings.heightmap != (settings.formatVersion == 1 ? "terrain.raw" : name + ".raw")
                || Array.IndexOf(new[] { 33, 65, 129, 257, 513, 1025 }, settings.resolution) < 0
                || !IsFinite(settings.heightRange) || settings.heightRange <= 0 || !IsFinite(settings.baseY))
            {
                throw new InvalidDataException("Invalid LandScapeGen terrain settings.");
            }

            bool tiled = settings.formatVersion == 2;
            float sizeX = tiled ? settings.sizeX : settings.size;
            float sizeZ = tiled ? settings.sizeZ : settings.size;
            float originX = tiled ? settings.originX : -sizeX / 2;
            float originZ = tiled ? settings.originZ : -sizeZ / 2;
            if (!IsFinite(sizeX) || sizeX <= 0 || !IsFinite(sizeZ) || sizeZ <= 0
                || !IsFinite(originX) || !IsFinite(originZ))
            {
                throw new InvalidDataException("Invalid LandScapeGen tile size or origin.");
            }

            int n = settings.resolution;
            string rawPath = Path.Combine(Path.GetDirectoryName(path), settings.heightmap);
            if (new FileInfo(rawPath).Length != 2L * n * n)
                throw new InvalidDataException("The RAW heightmap length does not match the resolution.");

            byte[] raw = File.ReadAllBytes(rawPath);
            float[,] heights = new float[n, n];
            int offset = 0;
            for (int z = 0; z < n; z++)
            {
                for (int x = 0; x < n; x++)
                {
                    heights[z, x] = (raw[offset] | (raw[offset + 1] << 8)) / 65535f;
                    offset += 2;
                }
            }

            data = new TerrainData();
            data.heightmapResolution = n;
            data.size = new Vector3(sizeX, settings.heightRange, sizeZ);
            data.SetHeights(0, 0, heights);
            string assetName = tiled ? "LandScapeGen-" + name : "LandScapeGenTerrain";
            string assetPath = AssetDatabase.GenerateUniqueAssetPath("Assets/" + assetName + ".asset");
            AssetDatabase.CreateAsset(data, assetPath);
            AssetDatabase.SaveAssets();

            GameObject terrain = Terrain.CreateTerrainGameObject(data);
            terrain.name = tiled ? name : "LandScapeGen Terrain";
            terrain.transform.position = new Vector3(originX, settings.baseY, originZ);
            Undo.RegisterCreatedObjectUndo(terrain, "Import LandScapeGen Terrain");
            EditorSceneManager.MarkSceneDirty(terrain.scene);
            Selection.activeGameObject = terrain;
            EditorGUIUtility.PingObject(data);
        }
        catch (Exception error)
        {
            if (data != null && !AssetDatabase.Contains(data))
                UnityEngine.Object.DestroyImmediate(data);
            EditorUtility.DisplayDialog("LandScapeGen import failed", error.Message, "OK");
            Debug.LogException(error);
        }
    }

    private static bool IsFinite(float value)
    {
        return !float.IsNaN(value) && !float.IsInfinity(value);
    }
}
