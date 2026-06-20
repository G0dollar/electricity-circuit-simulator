import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Stack;

public class CanvasPanel extends JPanel {
    public enum Tool {
        WIRE, BATTERY, BULB, RESISTOR, SWITCH, AMMETER, VOLTMETER, ERASER
    }

    private static final int TILE_SIZE = 64; // Each grid cell is 64x64 pixels
    private static final int GRID_WIDTH = 50; // 50 columns
    private static final int GRID_HEIGHT = 50; // 50 rows
    
    // 2D grid storing placed components
    private Component[][] grid = new Component[GRID_HEIGHT][GRID_WIDTH];

    private Tool activeTool = Tool.WIRE;
    
    // Coordinates of the cell the mouse is currently hovering over
    private int hoverCol = -1;
    private int hoverRow = -1;

    // Direction memory for each placement tool type
    private Map<Tool, Direction> toolDirections = new HashMap<>();

    // Variables for tracking eraser drag selection area
    private int dragStartCol = -1;
    private int dragStartRow = -1;
    private int dragEndCol = -1;
    private int dragEndRow = -1;
    private boolean isDragging = false;

    // Pan & Zoom parameters
    private int panX = 0;
    private int panY = 0;
    private double zoom = 1.0;

    // Undo/Redo stacks
    private Stack<EditCommand> undoStack = new Stack<>();
    private Stack<EditCommand> redoStack = new Stack<>();

    public CanvasPanel() {
        // Viewport size matches original window dimensions
        int preferredWidth = 12 * TILE_SIZE; // 768px
        int preferredHeight = 9 * TILE_SIZE; // 576px
        setPreferredSize(new Dimension(preferredWidth, preferredHeight));
        
        // Dark theme background
        setBackground(new Color(30, 30, 40));

        // Initialize default directions for all placement tools
        for (Tool t : Tool.values()) {
            toolDirections.put(t, Direction.NORTH);
        }

        // Setup interaction listeners
        setupMouseListeners();
        setupKeyListeners();

        // Enable keyboard focus
        setFocusable(true);
    }

    public void setActiveTool(Tool tool) {
        this.activeTool = tool;
    }

    // Execute a command, push to undo stack, and clear redo stack
    private void executeCommand(EditCommand cmd) {
        cmd.execute();
        undoStack.push(cmd);
        redoStack.clear();
        CircuitSolver.autoRouteAllWires(grid);
        repaint();
    }

    private void undo() {
        if (!undoStack.isEmpty()) {
            EditCommand cmd = undoStack.pop();
            cmd.undo();
            redoStack.push(cmd);
            CircuitSolver.autoRouteAllWires(grid);
            repaint();
        }
    }

    private void redo() {
        if (!redoStack.isEmpty()) {
            EditCommand cmd = redoStack.pop();
            cmd.redo();
            undoStack.push(cmd);
            CircuitSolver.autoRouteAllWires(grid);
            repaint();
        }
    }

    // Translate screen X coordinate to grid column index
    private int getGridCol(int screenX) {
        return (int) Math.floor((screenX - panX) / (TILE_SIZE * zoom));
    }

    // Translate screen Y coordinate to grid row index
    private int getGridRow(int screenY) {
        return (int) Math.floor((screenY - panY) / (TILE_SIZE * zoom));
    }

    private void setupMouseListeners() {
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // Request keyboard focus immediately on click
                requestFocusInWindow();

                int col = getGridCol(e.getX());
                int row = getGridRow(e.getY());

                if (col >= 0 && col < GRID_WIDTH && row >= 0 && row < GRID_HEIGHT) {
                    if (SwingUtilities.isLeftMouseButton(e)) {
                        if (e.getClickCount() == 2) {
                            // Double-click opens prompt for component parameter values
                            Component comp = grid[row][col];
                            if (comp != null) {
                                promptComponentValue(comp);
                            }
                        } else if (e.getClickCount() == 1) {
                            if (activeTool == Tool.ERASER || activeTool == Tool.WIRE) {
                                // Start click-and-drag selection for eraser or wire
                                dragStartCol = col;
                                dragStartRow = row;
                                dragEndCol = col;
                                dragEndRow = row;
                                isDragging = true;
                            } else {
                                // Place current selected tool component
                                placeComponent(col, row);
                            }
                        }
                    } else if (SwingUtilities.isRightMouseButton(e)) {
                        // Right click rotates the component and saves its new orientation
                        Component comp = grid[row][col];
                        if (comp != null) {
                            rotateAndSave(comp);
                        }
                    }
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (isDragging && (activeTool == Tool.ERASER || activeTool == Tool.WIRE)) {
                    // Clamp dragging coordinate within grid boundaries
                    int col = getGridCol(e.getX());
                    int row = getGridRow(e.getY());
                    col = Math.max(0, Math.min(GRID_WIDTH - 1, col));
                    row = Math.max(0, Math.min(GRID_HEIGHT - 1, row));
                    dragEndCol = col;
                    dragEndRow = row;
                    hoverCol = col;
                    hoverRow = row;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (isDragging) {
                    int minCol = Math.min(dragStartCol, dragEndCol);
                    int maxCol = Math.max(dragStartCol, dragEndCol);
                    int minRow = Math.min(dragStartRow, dragEndRow);
                    int maxRow = Math.max(dragStartRow, dragEndRow);

                    if (activeTool == Tool.ERASER) {
                        EditCommand.CompositeCommand compCmd = new EditCommand.CompositeCommand();
                        // Erase all components in the rectangular area
                        for (int r = minRow; r <= maxRow; r++) {
                            for (int c = minCol; c <= maxCol; c++) {
                                if (grid[r][c] != null) {
                                    compCmd.add(new EditCommand.PlaceComponentCommand(grid, c, r, null));
                                }
                            }
                        }
                        if (!compCmd.isEmpty()) {
                            executeCommand(compCmd);
                        }
                    } else if (activeTool == Tool.WIRE) {
                        EditCommand.CompositeCommand compCmd = new EditCommand.CompositeCommand();
                        if (dragStartCol == dragEndCol || dragStartRow == dragEndRow) {
                            // Straight line or single click
                            if (dragStartCol == dragEndCol) {
                                for (int r = minRow; r <= maxRow; r++) {
                                    EditCommand sub = createWirePlacementCommand(dragStartCol, r);
                                    if (sub != null) compCmd.add(sub);
                                }
                            } else {
                                for (int c = minCol; c <= maxCol; c++) {
                                    EditCommand sub = createWirePlacementCommand(c, dragStartRow);
                                    if (sub != null) compCmd.add(sub);
                                }
                            }
                        } else {
                            // Quadrilateral (perimeter of rectangle)
                            for (int c = minCol; c <= maxCol; c++) {
                                EditCommand sub1 = createWirePlacementCommand(c, minRow);
                                if (sub1 != null) compCmd.add(sub1);
                                EditCommand sub2 = createWirePlacementCommand(c, maxRow);
                                if (sub2 != null) compCmd.add(sub2);
                            }
                            for (int r = minRow; r <= maxRow; r++) {
                                EditCommand sub1 = createWirePlacementCommand(minCol, r);
                                if (sub1 != null) compCmd.add(sub1);
                                EditCommand sub2 = createWirePlacementCommand(maxCol, r);
                                if (sub2 != null) compCmd.add(sub2);
                            }
                        }
                        if (!compCmd.isEmpty()) {
                            executeCommand(compCmd);
                        }
                    }
                    isDragging = false;
                    dragStartCol = -1;
                    dragStartRow = -1;
                    repaint();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int oldCol = hoverCol;
                int oldRow = hoverRow;
                int col = getGridCol(e.getX());
                int row = getGridRow(e.getY());
                if (col >= 0 && col < GRID_WIDTH && row >= 0 && row < GRID_HEIGHT) {
                    hoverCol = col;
                    hoverRow = row;
                } else {
                    hoverCol = -1;
                    hoverRow = -1;
                }
                if (hoverCol != oldCol || hoverRow != oldRow) {
                    repaint();
                }
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void setupKeyListeners() {
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int keyCode = e.getKeyCode();

                // 1. Undo/Redo Shortcuts (Ctrl+Z and Ctrl+Y)
                if (e.isControlDown()) {
                    if (keyCode == KeyEvent.VK_Z) {
                        undo();
                        return;
                    } else if (keyCode == KeyEvent.VK_Y) {
                        redo();
                        return;
                    }
                }

                // 2. Zooming Shortcuts (+ and - keys)
                if (keyCode == KeyEvent.VK_EQUALS || keyCode == KeyEvent.VK_ADD) {
                    zoom = Math.min(3.0, zoom + 0.1);
                    repaint();
                    return;
                } else if (keyCode == KeyEvent.VK_MINUS || keyCode == KeyEvent.VK_SUBTRACT) {
                    zoom = Math.max(0.5, zoom - 0.1);
                    repaint();
                    return;
                }

                // 3. Viewport Panning (Arrow keys or WASD)
                int panStep = (int) (30 / zoom);
                if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
                    panY += panStep;
                    repaint();
                    return;
                } else if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
                    panY -= panStep;
                    repaint();
                    return;
                } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
                    panX += panStep;
                    repaint();
                    return;
                } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
                    panX -= panStep;
                    repaint();
                    return;
                }

                // 4. Hover-dependent component editing shortcuts
                if (hoverCol >= 0 && hoverCol < GRID_WIDTH && hoverRow >= 0 && hoverRow < GRID_HEIGHT) {
                    Component comp = grid[hoverRow][hoverCol];

                    // 'R' key: rotate hovered component, or pre-rotate active tool if cell is empty
                    if (keyCode == KeyEvent.VK_R) {
                        if (comp != null) {
                            rotateAndSave(comp);
                        } else {
                            Direction nextDir = toolDirections.get(activeTool).rotateCW();
                            toolDirections.put(activeTool, nextDir);
                            repaint();
                        }
                    }
                    // 'C' key: cycle wire types or toggle switches
                    else if (keyCode == KeyEvent.VK_C) {
                        if (comp instanceof Wire) {
                            Wire wire = (Wire) comp;
                            Wire.WireType nextType;
                            switch (wire.getType()) {
                                case STRAIGHT: nextType = Wire.WireType.CORNER; break;
                                case CORNER: nextType = Wire.WireType.T_JUNCTION; break;
                                case T_JUNCTION: nextType = Wire.WireType.CROSS; break;
                                case CROSS: nextType = Wire.WireType.DOTTED; break;
                                case DOTTED: default: nextType = Wire.WireType.STRAIGHT; break;
                            }
                            
                            Wire newWire = new Wire(hoverCol, hoverRow, nextType);
                            newWire.setDirection(wire.getDirection());
                            newWire.setActive(wire.isActive());
                            executeCommand(new EditCommand.PlaceComponentCommand(grid, hoverCol, hoverRow, newWire));
                        } else if (comp instanceof Switch) {
                            Switch oldSw = (Switch) comp;
                            Switch newSw = new Switch(hoverCol, hoverRow);
                            newSw.setDirection(oldSw.getDirection());
                            newSw.setActive(oldSw.isActive());
                            if (oldSw.isOpen()) {
                                newSw.toggle();
                            }
                            executeCommand(new EditCommand.PlaceComponentCommand(grid, hoverCol, hoverRow, newSw));
                        }
                    }
                    // 'DELETE' or 'BACKSPACE' key: delete hovered component (Quick Eraser hotkey)
                    else if (keyCode == KeyEvent.VK_DELETE || keyCode == KeyEvent.VK_BACK_SPACE) {
                        if (grid[hoverRow][hoverCol] != null) {
                            executeCommand(new EditCommand.PlaceComponentCommand(grid, hoverCol, hoverRow, null));
                        }
                    }
                    // 'F' key: manually run auto-route all wires
                    else if (keyCode == KeyEvent.VK_F) {
                        CircuitSolver.autoRouteAllWires(grid);
                        repaint();
                    }
                }
            }
        });
    }

    private void placeComponent(int col, int row) {
        Component newComp = null;
        switch (activeTool) {
            case WIRE:
                newComp = new Wire(col, row, Wire.WireType.STRAIGHT);
                break;
            case BATTERY:
                newComp = new Battery(col, row);
                break;
            case BULB:
                newComp = new Bulb(col, row);
                break;
            case RESISTOR:
                newComp = new Resistor(col, row);
                break;
            case SWITCH:
                newComp = new Switch(col, row);
                break;
            case AMMETER:
                newComp = new Ammeter(col, row);
                break;
            case VOLTMETER:
                newComp = new Voltmeter(col, row);
                break;
            case ERASER:
                if (grid[row][col] != null) {
                    executeCommand(new EditCommand.PlaceComponentCommand(grid, col, row, null));
                }
                return;
        }

        if (newComp != null) {
            // Apply saved last-used direction for the active tool
            newComp.setDirection(toolDirections.get(activeTool));
            executeCommand(new EditCommand.PlaceComponentCommand(grid, col, row, newComp));
        }
    }

    private void placeWireSafely(int col, int row) {
        Component existing = grid[row][col];
        if (existing == null || existing instanceof Wire) {
            grid[row][col] = new Wire(col, row, Wire.WireType.STRAIGHT);
        }
    }

    private EditCommand createWirePlacementCommand(int col, int row) {
        Component existing = grid[row][col];
        if (existing == null || existing instanceof Wire) {
            return new EditCommand.PlaceComponentCommand(grid, col, row, new Wire(col, row, Wire.WireType.STRAIGHT));
        }
        return null;
    }

    public void autoRouteWires() {
        CircuitSolver.autoRouteAllWires(grid);
        repaint();
    }

    private void rotateAndSave(Component comp) {
        if (comp == null) return;
        Direction oldDir = comp.getDirection();
        Direction newDir = oldDir.rotateCW();
        executeCommand(new EditCommand.RotateComponentCommand(comp, oldDir, newDir));

        // Find matching tool type to update orientation memory
        Tool toolType = getToolTypeForComponent(comp);
        if (toolType != null) {
            toolDirections.put(toolType, comp.getDirection());
        }
    }

    private Tool getToolTypeForComponent(Component comp) {
        if (comp instanceof Battery) return Tool.BATTERY;
        if (comp instanceof Bulb) return Tool.BULB;
        if (comp instanceof Resistor) return Tool.RESISTOR;
        if (comp instanceof Switch) return Tool.SWITCH;
        if (comp instanceof Ammeter) return Tool.AMMETER;
        if (comp instanceof Voltmeter) return Tool.VOLTMETER;
        if (comp instanceof Wire) return Tool.WIRE;
        return null;
    }

    private void promptComponentValue(Component comp) {
        if (comp instanceof Battery) {
            Battery battery = (Battery) comp;
            double oldV = battery.getVoltage();
            double oldR = battery.getInternalResistance();

            JPanel panel = new JPanel(new GridLayout(2, 2, 5, 5));
            JTextField voltField = new JTextField(String.valueOf(oldV));
            JTextField resField = new JTextField(String.valueOf(oldR));

            panel.add(new JLabel("Voltage (Volts):"));
            panel.add(voltField);
            panel.add(new JLabel("Internal Resistance (\u2126):"));
            panel.add(resField);

            int result = JOptionPane.showConfirmDialog(this, panel, 
                "Configure Battery Parameters", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

            if (result == JOptionPane.OK_OPTION) {
                try {
                    double v = Double.parseDouble(voltField.getText());
                    double r = Double.parseDouble(resField.getText());
                    if (v >= 0.0 && r >= 0.0) {
                        executeCommand(new EditCommand.ConfigureComponentCommand(comp, oldV, oldR, v, r));
                    } else {
                        JOptionPane.showMessageDialog(this, "Values must be non-negative!", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, "Invalid numeric input!", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } else if (comp instanceof Resistor) {
            Resistor resistor = (Resistor) comp;
            double oldR = resistor.getResistance();
            String input = JOptionPane.showInputDialog(this, 
                "Enter Resistance (Ohms):", 
                oldR);
            if (input != null) {
                try {
                    double val = Double.parseDouble(input);
                    if (val >= 0.1) {
                        executeCommand(new EditCommand.ConfigureComponentCommand(comp, oldR, 0.0, val, 0.0));
                    } else {
                        JOptionPane.showMessageDialog(this, "Resistance must be at least 0.1 Ohms!", "Error", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, "Invalid resistance input!", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        } else if (comp instanceof Bulb) {
            Bulb bulb = (Bulb) comp;
            double oldR = bulb.getResistance();
            String input = JOptionPane.showInputDialog(this, 
                "Enter Bulb Resistance (Ohms):", 
                oldR);
            if (input != null) {
                try {
                    double val = Double.parseDouble(input);
                    if (val >= 0.1) {
                        executeCommand(new EditCommand.ConfigureComponentCommand(comp, oldR, 0.0, val, 0.0));
                    } else {
                        JOptionPane.showMessageDialog(this, "Resistance must be at least 0.1 Ohms!", "Error", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, "Invalid bulb resistance input!", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }

    private String getComponentLabel(Component comp) {
        if (comp instanceof Battery) {
            Battery b = (Battery) comp;
            if (b.isActive()) {
                return String.format("%.1fV (r: %.2f\u2126) (%.2fA)", b.getVoltage(), b.getInternalResistance(), b.getCurrent());
            }
            return String.format("%.1fV (r: %.2f\u2126)", b.getVoltage(), b.getInternalResistance());
        } else if (comp instanceof Resistor) {
            Resistor r = (Resistor) comp;
            if (r.isActive()) {
                return String.format("%.0f\u2126 (%.2fA)", r.getResistance(), r.getCurrent());
            }
            return String.format("%.0f\u2126", r.getResistance());
        } else if (comp instanceof Bulb) {
            Bulb b = (Bulb) comp;
            if (b.isActive()) {
                return String.format("%.0f\u2126 (%.2fA)", b.getResistance(), b.getCurrent());
            }
            return String.format("%.0f\u2126", b.getResistance());
        }
        return null;
    }

    private void drawHoverLabel(Graphics2D g2d, String text, int cellX, int cellY) {
        g2d.setFont(new Font("Dialog", Font.BOLD, 11));
        FontMetrics fm = g2d.getFontMetrics();
        int width = fm.stringWidth(text) + 12;
        int height = fm.getHeight() + 4;
        
        int x = cellX + TILE_SIZE / 2 - width / 2;
        int y = cellY - height - 4; // Positioned slightly above the cell

        // Clamp y so it doesn't get drawn off-screen
        if (y < 2) {
            y = cellY + TILE_SIZE + 4;
        }

        // Draw background pill
        g2d.setColor(new Color(20, 20, 28, 220));
        g2d.fillRoundRect(x, y, width, height, 8, 8);
        
        // Draw accent border
        g2d.setColor(new Color(80, 80, 100));
        g2d.setStroke(new BasicStroke(1f));
        g2d.drawRoundRect(x, y, width, height, 8, 8);
        
        // Draw text
        g2d.setColor(new Color(240, 240, 250));
        g2d.drawString(text, x + 6, y + fm.getAscent() + 1);
    }

    private static int frameCount = 0;

    public static int getFrameCount() {
        return frameCount;
    }

    public void tick() {
        frameCount++;
        CircuitSolver.solve(grid);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;

        // Smooth line rendering and crisp pixel-art scaling
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // Apply pan and zoom transform
        java.awt.geom.AffineTransform oldTx = g2d.getTransform();
        g2d.translate(panX, panY);
        g2d.scale(zoom, zoom);

        // Draw grid lines
        drawGrid(g2d);

        // Draw all components in the grid
        for (int r = 0; r < GRID_HEIGHT; r++) {
            for (int c = 0; c < GRID_WIDTH; c++) {
                Component comp = grid[r][c];
                if (comp != null) {
                    comp.draw(g2d, TILE_SIZE);
                }
            }
        }

        // Draw hovering value badges
        for (int r = 0; r < GRID_HEIGHT; r++) {
            for (int c = 0; c < GRID_WIDTH; c++) {
                Component comp = grid[r][c];
                if (comp != null) {
                    String label = getComponentLabel(comp);
                    if (label != null) {
                        drawHoverLabel(g2d, label, c * TILE_SIZE, r * TILE_SIZE);
                    }
                }
            }
        }

        // Draw selection/hover cell highlight
        if (isDragging && activeTool == Tool.ERASER) {
            int minCol = Math.min(dragStartCol, dragEndCol);
            int maxCol = Math.max(dragStartCol, dragEndCol);
            int minRow = Math.min(dragStartRow, dragEndRow);
            int maxRow = Math.max(dragStartRow, dragEndRow);

            int x = minCol * TILE_SIZE;
            int y = minRow * TILE_SIZE;
            int w = (maxCol - minCol + 1) * TILE_SIZE;
            int h = (maxRow - minRow + 1) * TILE_SIZE;

            g2d.setColor(new Color(255, 50, 50, 30));
            g2d.fillRect(x, y, w, h);

            g2d.setColor(new Color(255, 50, 50, 180));
            g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2d.drawRect(x + 1, y + 1, w - 2, h - 2);
        } else if (isDragging && activeTool == Tool.WIRE) {
            int minCol = Math.min(dragStartCol, dragEndCol);
            int maxCol = Math.max(dragStartCol, dragEndCol);
            int minRow = Math.min(dragStartRow, dragEndRow);
            int maxRow = Math.max(dragStartRow, dragEndRow);

            if (dragStartCol == dragEndCol || dragStartRow == dragEndRow) {
                if (dragStartCol == dragEndCol) {
                    int x = dragStartCol * TILE_SIZE;
                    int y = minRow * TILE_SIZE;
                    int w = TILE_SIZE;
                    int h = (maxRow - minRow + 1) * TILE_SIZE;
                    g2d.setColor(new Color(80, 220, 140, 40));
                    g2d.fillRect(x, y, w, h);
                    g2d.setColor(new Color(80, 220, 140, 180));
                    g2d.setStroke(new BasicStroke(2f));
                    g2d.drawRect(x + 1, y + 1, w - 2, h - 2);
                } else {
                    int x = minCol * TILE_SIZE;
                    int y = dragStartRow * TILE_SIZE;
                    int w = (maxCol - minCol + 1) * TILE_SIZE;
                    int h = TILE_SIZE;
                    g2d.setColor(new Color(80, 220, 140, 40));
                    g2d.fillRect(x, y, w, h);
                    g2d.setColor(new Color(80, 220, 140, 180));
                    g2d.setStroke(new BasicStroke(2f));
                    g2d.drawRect(x + 1, y + 1, w - 2, h - 2);
                }
            } else {
                for (int c = minCol; c <= maxCol; c++) {
                    drawPreviewCell(g2d, c, minRow);
                    drawPreviewCell(g2d, c, maxRow);
                }
                for (int r = minRow; r <= maxRow; r++) {
                    drawPreviewCell(g2d, minCol, r);
                    drawPreviewCell(g2d, maxCol, r);
                }
            }
        } else if (hoverCol >= 0 && hoverCol < GRID_WIDTH && hoverRow >= 0 && hoverRow < GRID_HEIGHT) {
            if (activeTool == Tool.ERASER) {
                g2d.setColor(new Color(255, 80, 80, 25));
                g2d.fillRect(hoverCol * TILE_SIZE, hoverRow * TILE_SIZE, TILE_SIZE, TILE_SIZE);
                g2d.setColor(new Color(255, 100, 100, 150));
            } else {
                g2d.setColor(new Color(80, 220, 140, 20));
                g2d.fillRect(hoverCol * TILE_SIZE, hoverRow * TILE_SIZE, TILE_SIZE, TILE_SIZE);
                g2d.setColor(new Color(80, 220, 140, 150));
            }

            g2d.setStroke(new BasicStroke(2f));
            g2d.drawRect(hoverCol * TILE_SIZE + 1, hoverRow * TILE_SIZE + 1, TILE_SIZE - 2, TILE_SIZE - 2);
        }

        // Restore transform
        g2d.setTransform(oldTx);
    }

    private void drawPreviewCell(Graphics2D g2d, int col, int row) {
        int x = col * TILE_SIZE;
        int y = row * TILE_SIZE;
        g2d.setColor(new Color(80, 220, 140, 40));
        g2d.fillRect(x, y, TILE_SIZE, TILE_SIZE);
        g2d.setColor(new Color(80, 220, 140, 150));
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.drawRect(x + 1, y + 1, TILE_SIZE - 2, TILE_SIZE - 2);
    }

    private void drawGrid(Graphics2D g2d) {
        g2d.setColor(new Color(45, 45, 55));

        // Draw vertical lines
        for (int col = 0; col <= GRID_WIDTH; col++) {
            int x = col * TILE_SIZE;
            g2d.drawLine(x, 0, x, GRID_HEIGHT * TILE_SIZE);
        }

        // Draw horizontal lines
        for (int row = 0; row <= GRID_HEIGHT; row++) {
            int y = row * TILE_SIZE;
            g2d.drawLine(0, y, GRID_WIDTH * TILE_SIZE, y);
        }
    }
}
