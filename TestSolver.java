public class TestSolver {
    public static void main(String[] args) {
        Component[][] grid = new Component[9][12];
        
        // Battery at (0, 0)
        Battery bat = new Battery(0, 0);
        bat.setDirection(Direction.NORTH); // Pos East, Neg West
        grid[0][0] = bat;
        
        // Solve
        CircuitSolver.solve(grid);
        
        System.out.println("Battery Active: " + bat.isActive() + ", Current: " + bat.getCurrent() + " A");
    }
}
