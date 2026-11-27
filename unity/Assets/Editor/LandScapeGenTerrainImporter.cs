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
        public float baseY;
        public float heightRange;
    }

    [MenuItem("Tools/LandScapeGen/Import Terrain...")]
    private static void Import()
    {
        string path = EditorUtility.OpenFilePanel("Select LandScapeGen terrain.json", "", "json");
        if (string.IsNullOrEmpty(path))
            return;

        TerrainData data = null;
        try
        {
            Settings settings = JsonUtility.FromJson<Settings>(File.ReadAllText(path));
            if (settings == null || settings.formatVersion != 1 || settings.heightmap != "terrain.raw"
                || Array.IndexOf(new[] { 33, 65, 129, 257, 513, 1025 }, settings.resolution) < 0
                || !IsFinite(settings.size) || settings.size <= 0
                || !IsFinite(settings.heightRange) || settings.heightRange <= 0 || !IsFinite(settings.baseY))
            {
                throw new InvalidDataException("Invalid LandScapeGen terrain settings.");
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
            data.size = new Vector3(settings.size, settings.heightRange, settings.size);
            data.SetHeights(0, 0, heights);
            string assetPath = AssetDatabase.GenerateUniqueAssetPath("Assets/LandScapeGenTerrain.asset");
            AssetDatabase.CreateAsset(data, assetPath);
            AssetDatabase.SaveAssets();

            GameObject terrain = Terrain.CreateTerrainGameObject(data);
            terrain.name = "LandScapeGen Terrain";
            terrain.transform.position = new Vector3(-settings.size / 2, settings.baseY, -settings.size / 2);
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
