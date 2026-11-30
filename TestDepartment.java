import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class TestDepartment {
    @Test
    void registersStudentsAndDelegatesQcaCalculations() {
        Department department = new Department();
        Module semesterOneModule = new Module("CS101", "Programming");
        Module semesterTwoModule = new Module("CS102", "Design");
        department.addModule(semesterOneModule);
        department.addModule(semesterTwoModule);

        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(semesterOneModule, 1);
        programme.addModule(semesterTwoModule, 2);
        department.addProgramme(programme);

        Student student = new Student("Student One", "S1");
        department.addStudent(student);
        department.registerStudent(student, programme);
        student.receiveGrade(Grade.A1, semesterOneModule);
        student.receiveGrade(Grade.C3, semesterTwoModule);
        student.setCurrentSemester(2);

        assertEquals(2.00, department.calculateSemesterQCA(student), 1e-9);
        assertEquals(3.00, department.calculateOverallQCA(student), 1e-9);
    }

    @Test
    void delegatesProgressionDecisionAndAdvancement() {
        Department department = new Department();
        Module module = new Module("CS101", "Programming");
        department.addModule(module);

        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(module);
        department.addProgramme(programme);

        Student student = new Student("Student One", "S1");
        department.addStudent(student);
        department.registerStudent(student, programme);
        student.receiveGrade(Grade.C3, module);

        assertEquals("PROGRESS", department.identifyProgressionStatus(student));
        department.progress(student);
        assertEquals(2, student.getCurrentSemester());
    }

    @Test
    void rejectsOperationsOnUnregisteredStudents() {
        Department department = new Department();
        Student student = new Student("Student One", "S1");

        assertThrows(IllegalArgumentException.class,
                () -> department.calculateOverallQCA(student));
        assertThrows(IllegalArgumentException.class,
                () -> department.identifyProgressionStatus(student));
        assertThrows(IllegalArgumentException.class,
                () -> department.progress(student));
    }

    @Test
    void programmeRejectsModulesNotOwnedByItsDepartmentAfterRegistration() {
        Department department = new Department();
        Module registeredModule = new Module("CS101", "Programming");
        Module otherRegisteredModule = new Module("CS102", "Design");
        department.addModule(registeredModule);
        department.addModule(otherRegisteredModule);

        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(registeredModule, 1);
        department.addProgramme(programme);

        assertThrows(IllegalArgumentException.class,
                () -> programme.addModule(new Module("CS103", "Systems"), 2));
        programme.addModule(otherRegisteredModule, 2);

        assertEquals(2, programme.getModules().size());
    }

    @Test
    void persistsDepartmentChangesOnlyWhenExplicitlyWritten(@TempDir Path directory)
            throws IOException {
        CSV_handler storage = new CSV_handler(directory);
        Department department = new Department();
        Module module = new Module("CS101", "Programming");
        department.addModule(module);
        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(module);
        department.addProgramme(programme);

        assertFalse(Files.exists(directory.resolve("programs.csv")));
        storage.write(department);
        assertTrue(Files.exists(directory.resolve("programs.csv")));

        Department restored = new Department();
        storage.read(restored);
        assertEquals(1, restored.getProgrammes().size());
        assertEquals("P1", restored.getProgrammes().get(0).getCode());

        Module addedModule = new Module("CS102", "Design");
        restored.addModule(addedModule);
        restored.getProgrammes().get(0).addModule(addedModule, 2);
        assertEquals(2, restored.getProgrammes().get(0).getModules().size());
    }
}
