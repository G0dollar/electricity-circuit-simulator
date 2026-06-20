import java.util.ArrayList;
import java.util.List;

public interface EditCommand {
    void execute();
    void undo();
    void redo();

    // Command to place or replace a component in the grid
    class PlaceComponentCommand implements EditCommand {
        private final Component[][] grid;
        private final int col;
        private final int row;
        private final Component oldComp;
        private final Component newComp;

        public PlaceComponentCommand(Component[][] grid, int col, int row, Component newComp) {
            this.grid = grid;
            this.col = col;
            this.row = row;
            this.oldComp = grid[row][col];
            this.newComp = newComp;
        }

        @Override
        public void execute() {
            grid[row][col] = newComp;
        }

        @Override
        public void undo() {
            grid[row][col] = oldComp;
        }

        @Override
        public void redo() {
            grid[row][col] = newComp;
        }
    }

    // Command to rotate a component CW/CCW
    class RotateComponentCommand implements EditCommand {
        private final Component comp;
        private final Direction oldDir;
        private final Direction newDir;

        public RotateComponentCommand(Component comp, Direction oldDir, Direction newDir) {
            this.comp = comp;
            this.oldDir = oldDir;
            this.newDir = newDir;
        }

        @Override
        public void execute() {
            comp.setDirection(newDir);
        }

        @Override
        public void undo() {
            comp.setDirection(oldDir);
        }

        @Override
        public void redo() {
            comp.setDirection(newDir);
        }
    }

    // Command to update component value parameters (e.g. resistance or voltage)
    class ConfigureComponentCommand implements EditCommand {
        private final Component comp;
        private final double oldVal1; // Battery Voltage, or Resistor/Bulb Resistance
        private final double oldVal2; // Battery Internal Resistance
        private final double newVal1;
        private final double newVal2;

        public ConfigureComponentCommand(Component comp, double oldVal1, double oldVal2, double newVal1, double newVal2) {
            this.comp = comp;
            this.oldVal1 = oldVal1;
            this.oldVal2 = oldVal2;
            this.newVal1 = newVal1;
            this.newVal2 = newVal2;
        }

        @Override
        public void execute() {
            applyValues(newVal1, newVal2);
        }

        @Override
        public void undo() {
            applyValues(oldVal1, oldVal2);
        }

        @Override
        public void redo() {
            applyValues(newVal1, newVal2);
        }

        private void applyValues(double v1, double v2) {
            if (comp instanceof Battery) {
                Battery b = (Battery) comp;
                b.setVoltage(v1);
                b.setInternalResistance(v2);
            } else if (comp instanceof Resistor) {
                ((Resistor) comp).setResistance(v1);
            } else if (comp instanceof Bulb) {
                ((Bulb) comp).setResistance(v1);
            }
        }
    }

    // Composite Command to bundle multiple actions together (e.g. area erase or rectangle drag wire placement)
    class CompositeCommand implements EditCommand {
        private final List<EditCommand> commands = new ArrayList<>();

        public void add(EditCommand cmd) {
            commands.add(cmd);
        }

        public boolean isEmpty() {
            return commands.isEmpty();
        }

        @Override
        public void execute() {
            for (EditCommand cmd : commands) {
                cmd.execute();
            }
        }

        @Override
        public void undo() {
            // Undo in reverse order to correctly restore nested dependencies
            for (int i = commands.size() - 1; i >= 0; i--) {
                commands.get(i).undo();
            }
        }

        @Override
        public void redo() {
            for (EditCommand cmd : commands) {
                cmd.redo();
            }
        }
    }
}
