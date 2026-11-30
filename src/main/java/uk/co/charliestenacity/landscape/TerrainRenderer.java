package uk.co.charliestenacity.landscape;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

final class TerrainRenderer {
    private final int width;
    private final int height;
    private final double[] x;
    private final double[] y;
    private final double[] z;
    private final int[] pixels;
    private final float[] depths;
    private final BufferedImage image;

    TerrainRenderer(Terrain terrain, int width, int height, double pitch, double yaw, double roll) {
        this.width = width;
        this.height = height;
        image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Arrays.fill(pixels, 0x18202b);
        depths = new float[pixels.length];
        Arrays.fill(depths, Float.NEGATIVE_INFINITY);
        int previewEdges = Math.min(terrain.edges, TerrainExport.MAX_TILE_EDGES);
        int stride = previewEdges + 1;
        int vertices = stride * stride;
        x = new double[vertices];
        y = new double[vertices];
        z = new double[vertices];

        double sinPitch = Math.sin(pitch), cosPitch = Math.cos(pitch);
        double sinYaw = Math.sin(yaw), cosYaw = Math.cos(yaw);
        double sinRoll = Math.sin(roll), cosRoll = Math.cos(roll);
        double scale = 0.91 * Math.min(width, height)
                / Math.hypot(Terrain.SIZE * Math.sqrt(2), terrain.max - terrain.min);
        double centerY = (terrain.max + terrain.min) / 2;
        for (int row = 0; row <= previewEdges; row++) {
            for (int col = 0; col <= previewEdges; col++) {
                int index = row * stride + col;
                int sourceX = col * terrain.edges / previewEdges;
                int sourceZ = row * terrain.edges / previewEdges;
                double worldX = terrain.coordinate(sourceX);
                double worldY = terrain.height(sourceX, sourceZ) - centerY;
                double worldZ = terrain.coordinate(sourceZ);
                double turnedX = cosYaw * worldX + sinYaw * worldZ;
                double turnedZ = -sinYaw * worldX + cosYaw * worldZ;
                double tiltedY = cosPitch * worldY - sinPitch * turnedZ;
                double tiltedZ = sinPitch * worldY + cosPitch * turnedZ;
                x[index] = width / 2.0 + scale * (cosRoll * turnedX - sinRoll * tiltedY);
                y[index] = height / 2.0 - scale * (sinRoll * turnedX + cosRoll * tiltedY);
                z[index] = scale * tiltedZ;
            }
        }

        for (int row = 0; row < previewEdges; row++) {
            for (int col = 0; col < previewEdges; col++) {
                int a = row * stride + col;
                int b = a + 1;
                int c = a + stride;
                int d = c + 1;
                triangle(a, c, b);
                triangle(b, c, d);
            }
        }
    }

    BufferedImage image() {
        return image;
    }

    private void triangle(int a, int b, int c) {
        double ux = x[b] - x[a], uy = y[b] - y[a], uz = z[b] - z[a];
        double vx = x[c] - x[a], vy = y[c] - y[a], vz = z[c] - z[a];
        double area = ux * vy - uy * vx;
        if (Math.abs(area) < 1e-9) {
            return;
        }
        // Screen Y is inverted, so convert the normal back to view coordinates for lighting.
        double nx = uz * vy - uy * vz;
        double ny = uz * vx - ux * vz;
        double nz = -area;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        double light = (-0.56 * nx + 0.48 * ny + 0.67 * nz) / length;
        double shade = 0.30 + 0.70 * Math.max(0, light);
        int color = ((int) (217 * shade) << 16) | ((int) (213 * shade) << 8) | (int) (204 * shade);

        int x0 = Math.max(0, (int) Math.floor(Math.min(x[a], Math.min(x[b], x[c]))));
        int y0 = Math.max(0, (int) Math.floor(Math.min(y[a], Math.min(y[b], y[c]))));
        int x1 = Math.min(width - 1, (int) Math.floor(Math.max(x[a], Math.max(x[b], x[c]))));
        int y1 = Math.min(height - 1, (int) Math.floor(Math.max(y[a], Math.max(y[b], y[c]))));
        double inverseArea = 1 / area;
        for (int py = y0; py <= y1; py++) {
            double dy = py + 0.5 - y[a];
            for (int px = x0; px <= x1; px++) {
                double dx = px + 0.5 - x[a];
                double wb = (dx * vy - dy * vx) * inverseArea;
                double wc = (ux * dy - uy * dx) * inverseArea;
                if (wb >= -1e-9 && wc >= -1e-9 && wb + wc <= 1 + 1e-9) {
                    float depth = (float) (z[a] + wb * uz + wc * vz);
                    int offset = py * width + px;
                    if (depth > depths[offset]) {
                        depths[offset] = depth;
                        pixels[offset] = color;
                    }
                }
            }
        }
    }
}
