import java.io.IOException;
import java.nio.file.Paths;

/**
 * Entry point: restores the department state from CSV, runs the command line
 * interface, then persists the in-memory state back to CSV on exit.
 */
public class Main {
    private Main() {
    }

    public static void main(String[] args) throws IOException {
        CSV_handler csvHandler = new CSV_handler();
        Department department = new Department();

        // 1) Load persisted state into memory.
        csvHandler.read(department);
        System.out.println("Data directory: " + Paths.get("data").toAbsolutePath());
        System.out.println("Loaded " + department.getStudents().size() + " students, "
                + department.getModules().size() + " modules, "
                + department.getProgrammes().size() + " programmes.");

        // 2) Run the interactive CLI.
        UserInterface ui = new CLI_Handler(csvHandler);
        ui.run(department);

        // 3) Persist everything once the user quits.
        csvHandler.write(department);
        System.out.println("Saved to CSV.");
    }
}