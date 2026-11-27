package uk.co.charliestenacity.landscape;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

final class TerrainViewer extends JFrame {
    private final JTextField seedField;
    private final JTextField edgesField;
    private final JTextField roughnessField;
    private final JTextField craterHeightField;
    private final JTextField fractalHeightField;
    private final JButton generate = new JButton("Generate");
    private final JButton export = new JButton("Export");
    private final JLabel status = new JLabel(" ");
    private final Preview preview = new Preview();

    TerrainViewer(long seed, int edges, int roughness, int craterHeight, int fractalHeight) {
        super("LandScapeGen");
        seedField = new JTextField(Long.toString(seed), 19);
        edgesField = new JTextField(Integer.toString(edges), 5);
        roughnessField = new JTextField(Integer.toString(roughness), 4);
        craterHeightField = new JTextField(Integer.toString(craterHeight), 4);
        fractalHeightField = new JTextField(Integer.toString(fractalHeight), 4);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Seed"));
        controls.add(seedField);
        controls.add(new JLabel("Edges per side"));
        controls.add(edgesField);
        controls.add(new JLabel("Roughness (%)"));
        controls.add(roughnessField);
        controls.add(new JLabel("Crater height (%)"));
        controls.add(craterHeightField);
        controls.add(new JLabel("Fractal height (%)"));
        controls.add(fractalHeightField);
        controls.add(generate);
        controls.add(export);
        add(controls, BorderLayout.NORTH);
        add(preview, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.add(new JLabel("Drag to pitch and yaw · ← / → to roll"), BorderLayout.WEST);
        footer.add(status, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        generate.addActionListener(event -> generate());
        export.addActionListener(event -> export());
        getRootPane().setDefaultButton(generate);
        pack();
        setMinimumSize(new Dimension(Math.max(680, controls.getPreferredSize().width), 420));
        setLocationByPlatform(true);
        generate();
    }

    private void generate() {
        final long seed;
        final int edges;
        final int roughness;
        final int craterHeight;
        final int fractalHeight;
        try {
            seed = Long.parseLong(seedField.getText().trim());
            edges = Integer.parseInt(edgesField.getText().trim());
            roughness = Terrain.parsePercentage(roughnessField.getText(), "Roughness", Terrain.MAX_ROUGHNESS);
            craterHeight = Terrain.parsePercentage(craterHeightField.getText(), "Crater height", Terrain.MAX_HEIGHT);
            fractalHeight = Terrain.parsePercentage(fractalHeightField.getText(), "Fractal height", Terrain.MAX_HEIGHT);
            if (edges < 1 || edges > Terrain.MAX_EDGES) {
                showError("Edges must be between 1 and " + Terrain.MAX_EDGES + ".");
                return;
            }
        } catch (NumberFormatException failure) {
            showError("Enter a signed 64-bit integer seed and a whole-number edge count.");
            return;
        } catch (IllegalArgumentException failure) {
            showError(failure.getMessage());
            return;
        }

        setBusy(true, "Generating terrain…");
        new SwingWorker<Terrain, Void>() {
            @Override
            protected Terrain doInBackground() {
                return new Terrain(seed, edges, roughness, craterHeight, fractalHeight);
            }

            @Override
            protected void done() {
                try {
                    preview.terrain = get();
                    preview.requestFrame();
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException failure) {
                    showError(failure.getCause().toString());
                } finally {
                    setBusy(false, terrainStatus());
                    preview.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void export() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose an export folder");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path folder = chooser.getSelectedFile().toPath();
        Terrain terrain = preview.terrain;
        setBusy(true, "Exporting terrain…");
        new SwingWorker<Path, Void>() {
            @Override
            protected Path doInBackground() throws Exception {
                return TerrainExport.write(terrain, folder);
            }

            @Override
            protected void done() {
                try {
                    JOptionPane.showMessageDialog(TerrainViewer.this,
                            "Exported OBJ and Unity heightmap to\n" + get().toAbsolutePath());
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException failure) {
                    showError(failure.getCause().toString());
                } finally {
                    setBusy(false, terrainStatus());
                    preview.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private String terrainStatus() {
        Terrain terrain = preview.terrain;
        return terrain == null ? " " : "%,d triangles · %d%% roughness"
                .formatted(terrain.triangles(), terrain.roughness);
    }

    private void setBusy(boolean busy, String message) {
        generate.setEnabled(!busy);
        export.setEnabled(!busy && preview.terrain != null);
        status.setText(message);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "LandScapeGen", JOptionPane.ERROR_MESSAGE);
    }

    private static final class Preview extends JPanel {
        private double pitch = 0.88;
        private double yaw = -0.55;
        private double roll;
        private Terrain terrain;
        private BufferedImage image;
        private boolean rendering;
        private boolean pending;

        Preview() {
            setPreferredSize(new Dimension(960, 680));
            setBackground(new java.awt.Color(0x18202b));
            setFocusable(true);
            bindRoll("LEFT", -0.06);
            bindRoll("RIGHT", 0.06);

            MouseAdapter mouse = new MouseAdapter() {
                private int lastX;
                private int lastY;
                private boolean dragging;

                @Override
                public void mousePressed(MouseEvent event) {
                    if (event.getButton() == MouseEvent.BUTTON1) {
                        requestFocusInWindow();
                        lastX = event.getX();
                        lastY = event.getY();
                        dragging = true;
                    }
                }

                @Override
                public void mouseReleased(MouseEvent event) {
                    if (event.getButton() == MouseEvent.BUTTON1) {
                        dragging = false;
                    }
                }

                @Override
                public void mouseDragged(MouseEvent event) {
                    if (dragging) {
                        yaw += 0.008 * (event.getX() - lastX);
                        pitch += 0.008 * (event.getY() - lastY);
                        lastX = event.getX();
                        lastY = event.getY();
                        requestFrame();
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent event) {
                    requestFrame();
                }
            });
        }

        private void bindRoll(String key, double angle) {
            getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
            getActionMap().put(key, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent event) {
                    roll += angle;
                    requestFrame();
                }
            });
        }

        private void requestFrame() {
            if (rendering) {
                pending = true;
                return;
            }
            if (terrain == null || getWidth() < 1 || getHeight() < 1) {
                return;
            }
            Terrain source = terrain;
            double factor = Math.min(1.0, 1600.0 / Math.max(getWidth(), getHeight()));
            int width = Math.max(1, (int) (getWidth() * factor));
            int height = Math.max(1, (int) (getHeight() * factor));
            double framePitch = pitch, frameYaw = yaw, frameRoll = roll;
            rendering = true;
            pending = false;
            new SwingWorker<BufferedImage, Void>() {
                @Override
                protected BufferedImage doInBackground() {
                    return new TerrainRenderer(source, width, height, framePitch, frameYaw, frameRoll).image();
                }

                @Override
                protected void done() {
                    try {
                        BufferedImage frame = get();
                        if (terrain == source) {
                            image = frame;
                            repaint();
                        }
                    } catch (InterruptedException failure) {
                        Thread.currentThread().interrupt();
                    } catch (ExecutionException failure) {
                        JOptionPane.showMessageDialog(Preview.this, failure.getCause().toString(),
                                "Preview error", JOptionPane.ERROR_MESSAGE);
                    } finally {
                        rendering = false;
                        if (pending) {
                            requestFrame();
                        }
                    }
                }
            }.execute();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (image != null) {
                graphics.drawImage(image, 0, 0, getWidth(), getHeight(), null);
            }
        }
    }
}
