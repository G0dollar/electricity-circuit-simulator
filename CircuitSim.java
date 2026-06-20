import javax.swing.*;
import java.awt.*;

public class CircuitSim extends JFrame {
    private CanvasPanel canvasPanel;
    private Timer updateTimer;

    public CircuitSim() {
        super("Circuit Simulator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false); // Keep grid layout pixel perfect

        // Create and add our grid canvas
        canvasPanel = new CanvasPanel();
        add(canvasPanel, BorderLayout.CENTER);

        // Create and add the bottom component selection menu
        JPanel toolbar = createToolbar();
        add(toolbar, BorderLayout.SOUTH);

        // Pack window to fit the canvas and toolbar preferred sizes
        pack();
        setLocationRelativeTo(null); // Center on screen
        setVisible(true);

        // Setup update and rendering loop (~60 updates/repaint calls per second)
        setupSimulationLoop();
    }

    private JPanel createToolbar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        panel.setBackground(new Color(20, 20, 28)); // Dark modern background

        ButtonGroup group = new ButtonGroup();

        // Define our tools and their labels
        Object[][] tools = {
            {"Wire", CanvasPanel.Tool.WIRE},
            {"Battery", CanvasPanel.Tool.BATTERY},
            {"Bulb", CanvasPanel.Tool.BULB},
            {"Resistor", CanvasPanel.Tool.RESISTOR},
            {"Switch", CanvasPanel.Tool.SWITCH},
            {"Ammeter", CanvasPanel.Tool.AMMETER},
            {"Voltmeter", CanvasPanel.Tool.VOLTMETER},
            {"Eraser", CanvasPanel.Tool.ERASER}
        };

        for (int i = 0; i < tools.length; i++) {
            String label = (String) tools[i][0];
            CanvasPanel.Tool toolType = (CanvasPanel.Tool) tools[i][1];

            JToggleButton button = new JToggleButton(label);
            button.setFocusable(false); // Keeps keyboard focus on the CanvasPanel
            button.setFont(new Font("Dialog", Font.BOLD, 14));
            
            // Set initial colors explicitly before state transitions
            button.setBackground(new Color(45, 45, 55));    // Dark slate gray
            button.setForeground(new Color(200, 200, 210)); // Light grey text
            
            // Disable default OS background painting to allow custom colors
            button.setContentAreaFilled(false);
            button.setOpaque(true);
            
            // Set dynamic colors based on selection state
            button.addChangeListener(e -> {
                if (button.isSelected()) {
                    button.setBackground(new Color(80, 200, 120)); // Sleek glowing green
                    button.setForeground(new Color(15, 15, 22));    // Dark readable text
                } else {
                    button.setBackground(new Color(45, 45, 55));    // Dark slate gray
                    button.setForeground(new Color(200, 200, 210)); // Light grey text
                }
            });

            button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(60, 60, 75), 1),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)
            ));
            
            // Set first button (Wire) as default selected
            if (i == 0) {
                button.setSelected(true);
            }

            button.addActionListener(e -> {
                canvasPanel.setActiveTool(toolType);
                canvasPanel.requestFocusInWindow(); // Return focus to canvas for keyboard shortcuts
            });

            group.add(button);
            panel.add(button);
        }

        return panel;
    }

    private void setupSimulationLoop() {
        // Every 16 milliseconds (~62.5 FPS), trigger tick and render updates
        updateTimer = new Timer(16, e -> {
            tick();
            render();
        });
        updateTimer.start();
    }

    private void tick() {
        if (canvasPanel != null) {
            canvasPanel.tick();
        }
    }

    private void render() {
        if (canvasPanel != null) {
            canvasPanel.repaint();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new CircuitSim();
        });
    }
}