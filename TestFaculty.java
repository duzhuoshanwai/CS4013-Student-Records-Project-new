import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class TestFaculty {
    @Test
    void testSetResultRecordsOnTheStudentModuleCopy() {
        Module module = new Module("CS101", "Programming");
        Faculty faculty = new Faculty("Faculty One", "F1");
        faculty.chooseAModuleToTeach(module);
        Student student = studentRegisteredFor("Student One", "S1", module);
        Module studentModule = student.getRegisteredModule("CS101");

        faculty.setResult(student, Grade.NG);

        assertEquals(Grade.NG, studentModule.getGrade(),
                "setResult should record NG on the student's module copy");
        assertNull(module.getGrade(),
                "setResult should not change the shared catalogue module");
        assertFalse(faculty.getStudents().isEmpty(),
                "setResult should associate the student with the faculty member");
    }

    @Test
    void testSetResultRejectsStudentNotRegisteredForModule() {
        Module module = new Module("CS101", "Programming");
        Module otherModule = new Module("CS102", "Design");
        Faculty faculty = new Faculty("Faculty One", "F1");
        faculty.chooseAModuleToTeach(module);
        Student student = studentRegisteredFor("Student Two", "S2", otherModule);

        assertThrows(IllegalArgumentException.class,
                () -> faculty.setResult(student, Grade.A1),
                "setResult should reject a student not registered for the module");
        assertNull(student.getRegisteredModule("CS102").getGrade(),
                "rejected results should not be added to the student");
        assertTrue(faculty.getStudents().isEmpty(),
                "rejected students should not be associated with the faculty member");
    }

    @Test
    void testSetResultRequiresAModule() {
        Faculty faculty = new Faculty("Faculty Two", "F2");
        assertThrows(IllegalStateException.class,
                () -> faculty.setResult(new Student("Student Three", "S3"), Grade.B1),
                "setResult without an assigned module should be rejected");
    }

    @Test
    void testModuleChangeIsBlockedAfterGrading() {
        Faculty faculty = new Faculty("Faculty Three", "F3");
        Module module = new Module("CS101", "Programming");
        faculty.chooseAModuleToTeach(module);
        faculty.setResult(studentRegisteredFor("Student Four", "S4", module), Grade.B2);

        assertThrows(IllegalArgumentException.class,
                () -> faculty.chooseAModuleToTeach(new Module("CS102", "Design")),
                "module change after grading should be rejected");
    }

    private static Student studentRegisteredFor(String name, String id, Module module) {
        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(module);
        Student student = new Student(name, id);
        student.registerOnProgram(programme);
        return student;
    }
}
