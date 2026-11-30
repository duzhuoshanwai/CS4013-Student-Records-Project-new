import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class TestStudent {
    @Test
    void testOverallQCANeedsNoPriorCall() {
        Module module = new Module("CS101", "Programming");
        Student student = registeredStudent("Student One", "S1", module);
        student.receiveGrade(Grade.A1, module);
        assertEquals(4.00, student.calculateOverallQCA(), 1e-9,
                "overall QCA should be 4.00 for a single A1 grade");
    }

    @Test
    void testQCAIsArithmeticMeanAndIncludesNG() {
        Module moduleOne = new Module("CS101", "Programming");
        Module moduleTwo = new Module("CS102", "Design");
        Module moduleThree = new Module("CS103", "Systems");
        Student student =
                registeredStudent("Student Two", "S2", moduleOne, moduleTwo, moduleThree);
        student.receiveGrade(Grade.A1, moduleOne);
        student.receiveGrade(Grade.C1, moduleTwo);
        student.receiveGrade(Grade.NG, moduleThree);

        double expected = (4.00 + 2.60) / 3;
        assertEquals(expected, student.calculateOverallQCA(), 1e-9,
                "overall QCA should average quality grades and count NG as zero QPV");
    }

    @Test
    void testSemesterQCAUsesProgrammeSemesterMapping() {
        Module semesterOneModule = new Module("CS101", "Programming");
        Module semesterTwoModule = new Module("CS102", "Design");
        Programme programme = new Programme("P1", "Programme One");
        programme.addModule(semesterOneModule, 1);
        programme.addModule(semesterTwoModule, 2);
        Student student = new Student("Student Three", "S3");
        student.registerOnProgram(programme);
        student.receiveGrade(Grade.A1, semesterOneModule);
        student.receiveGrade(Grade.C3, semesterTwoModule);
        student.setCurrentSemester(2);

        assertEquals(2.00, student.calculateSemesterQCA(), 1e-9,
                "semester QCA should use only modules mapped to the current semester");
        assertEquals(3.00, student.calculateOverallQCA(), 1e-9,
                "overall QCA should include grades across all programme semesters");
        assertTrue(student.generateTranscript().contains("(semester 1)")
                        && student.generateTranscript().contains("(semester 2)"),
                "transcript should label grades with their programme semester");
    }

    @Test
    void testStudentsReceiveIndependentProgrammeCopies() {
        Module templateModule = new Module("CS101", "Programming");
        Programme template = programmeWithModules(templateModule);
        Student first = new Student("Student Four", "S4");
        Student second = new Student("Student Five", "S5");
        first.registerOnProgram(template);
        second.registerOnProgram(template);

        Module firstCopy = first.getRegisteredModule("CS101");
        Module secondCopy = second.getRegisteredModule("CS101");
        assertNotSame(template, first.getProgramme(),
                "student should own a programme copy");
        assertNotSame(templateModule, firstCopy,
                "student should own a module copy");
        assertNotSame(firstCopy, secondCopy,
                "students should have independent module copies");
        assertNull(firstCopy.getGrade(),
                "a copied module should start without a recorded grade");
        first.receiveGrade(Grade.A1, templateModule);

        assertEquals(Grade.A1, firstCopy.getGrade(),
                "grading should update the student's module copy");
        assertNull(secondCopy.getGrade(),
                "grading one student should not change another student's module");
        assertNull(templateModule.getGrade(),
                "grading should not change the programme template module");
        assertEquals(1, first.getProgramme().getModuleSemester("CS101"),
                "programme copies should preserve the module semester mapping");
    }

    @Test
    void testGradeRequiresRegisteredModule() {
        Module registered = new Module("CS101", "Programming");
        Module unregistered = new Module("CS102", "Design");
        Student student = registeredStudent("Student Six", "S6", registered);

        assertThrows(IllegalArgumentException.class,
                () -> student.receiveGrade(Grade.A1, unregistered),
                "a grade for an unregistered module should be rejected");
        assertEquals(0.0, student.calculateOverallQCA(), 1e-9,
                "rejecting an unregistered grade should leave QCA unchanged");
    }

    @Test
    void testProgrammeCannotChangeAfterGrades() {
        Module originalModule = new Module("CS101", "Programming");
        Student student = registeredStudent("Student Seven", "S7", originalModule);
        student.receiveGrade(Grade.A1, originalModule);

        Programme otherProgramme = new Programme("P2", "Programme Two");
        otherProgramme.addModule(new Module("CS102", "Design"));
        assertThrows(IllegalStateException.class,
                () -> student.registerOnProgram(otherProgramme),
                "programme changes should not orphan recorded module grades");
    }

    @Test
    void testProgressAdvancesSemesterOnly() {
        Student student = new Student("Student Eight", "S8");
        student.setCurrentYear(2);
        student.setCurrentSemester(3);
        student.setProgressionStatus("PROGRESS");

        student.progress();

        assertEquals(4, student.getCurrentSemester(),
                "progression should advance the global semester number");
        assertEquals(2, student.getCurrentYear(),
                "semester progression should not change the independent study year");
    }

    @Test
    void testProgressionThreshold() {
        Module passingModule = new Module("CS101", "Programming");
        Student passing = registeredStudent("Student Nine", "S9", passingModule);
        passing.receiveGrade(Grade.C3, passingModule);
        assertEquals("PROGRESS", passing.identifyProgressionStatus(),
                "a cumulative QCA of 2.00 should allow progression");

        Module failingModule = new Module("CS101", "Programming");
        Student failing = registeredStudent("Student Ten", "S10", failingModule);
        failing.receiveGrade(Grade.D1, failingModule);
        assertEquals("REPEAT", failing.identifyProgressionStatus(),
                "a cumulative QCA below 2.00 should require a repeat");

        Student ungraded = new Student("Student Eleven", "S11");
        assertEquals(0.0, ungraded.calculateOverallQCA(), 1e-9,
                "a student without recorded grades should have a QCA of 0.0");
        assertEquals("REPEAT", ungraded.identifyProgressionStatus(),
                "a student without grades cannot progress");
    }

    private static Student registeredStudent(String name, String id, Module... modules) {
        Student student = new Student(name, id);
        student.registerOnProgram(programmeWithModules(modules));
        return student;
    }

    private static Programme programmeWithModules(Module... modules) {
        Programme programme = new Programme("P1", "Programme One");
        for (Module module : modules) {
            programme.addModule(module);
        }
        return programme;
    }
}
