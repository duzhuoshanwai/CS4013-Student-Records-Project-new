import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

public class TestCSVHandler {
    @Test
    void testRoundTripRestoresRelationshipsAndGrades() throws IOException {
        Path directory = Files.createTempDirectory("student-record-round-trip");
        try {
            Programme programme =
                    new Programme("CSX", "Computing Systems");
            Module moduleOne = new Module("CS101", "Data Structures");
            Module moduleTwo = new Module("CS102", "Object Design");
            Department department = new Department();
            department.addModule(moduleOne);
            department.addModule(moduleTwo);
            programme.addModule(moduleOne, 1);
            programme.addModule(moduleTwo, 2);
            department.addProgramme(programme);

            CSV_handler writer = new CSV_handler(directory);
            Faculty faculty = new Faculty("Faculty One", "F1");
            department.addFaculty(faculty, moduleOne);

            Student student = new Student("Student One", "S1");
            department.addStudent(student);
            department.registerStudent(student, programme);
            student.setCurrentYear(2);
            student.setCurrentSemester(2);
            student.setProgressionStatus("PROGRESS");
            faculty.addStudent(student);
            student.receiveGrade(Grade.A1, moduleOne);
            student.receiveGrade(Grade.NG, moduleTwo);

            writer.write(department);

            CSV_handler reader = new CSV_handler(directory);
            Department restoredDepartment = new Department();
            reader.read(restoredDepartment);
            Student restored = restoredDepartment.getStudents().get(0);
            check(restoredDepartment.getFaculties().size() == 1, "faculty was not restored");
            check(restoredDepartment.getFaculties().get(0).getModule().getCode().equals("CS101"),
                    "taught module was not restored");
            check(Files.readAllLines(directory.resolve("faculty_modules.csv"))
                            .contains("F1,CS101"),
                    "faculty module was not saved without a term");
            check(restoredDepartment.getProgrammes().get(0).getName().equals("Computing Systems"),
                    "programme name was not restored");
            check(restoredDepartment.getProgrammes().get(0).getCode().equals("CSX"),
                    "programme code was not restored");
            check(restoredDepartment.getProgrammes().get(0).getModules().size() == 2,
                    "programme-module links were not restored");
            check(Files.readAllLines(directory.resolve("modules.csv"))
                            .equals(java.util.Arrays.asList(
                                    "moduleCode,moduleName",
                                    "CS101,Data Structures",
                                    "CS102,Object Design")),
                    "modules CSV should not include credit values");
            check(restoredDepartment.getProgrammes().get(0).getModuleSemester("CS102") == 2,
                    "programme-module semester was not restored");
            check(restored.getProgramme() != restoredDepartment.getProgrammes().get(0)
                            && restored.getProgramme().getCode().equals("CSX"),
                    "student should own a copy of the registered programme");
            check(restored.getCurrentYear() == 2, "student year was not restored");
            check(restored.getCurrentSemester() == 2, "student semester was not restored");
            check(restored.getProgressionStatus().equals("PROGRESS"),
                    "student progression status was not restored");
            check(restored.getRegisteredModule("CS101").getGrade() == Grade.A1,
                    "A1 grade was not restored on the student module copy");
            check(restored.getRegisteredModule("CS102").getGrade() == Grade.NG,
                    "recorded NG grade was not restored on the student module copy");
            check(restored.getRegisteredModule("CS101") != restoredDepartment.getModules().get(0),
                    "student module should not reference the shared catalogue module");
            check(restoredDepartment.getFaculties().get(0).getStudents().contains(restored),
                    "result-faculty-student link was not restored");
            check(Files.readAllLines(directory.resolve("results/CS101-result.csv"))
                            .equals(java.util.Arrays.asList("studentId,grade", "S1,A1")),
                    "result CSV did not use the studentId,grade schema");
            check(Files.readAllLines(directory.resolve("programs.csv"))
                            .equals(java.util.Arrays.asList(
                                    "programmeCode,programmeName",
                                    "CSX,Computing Systems")),
                    "programmes CSV did not use the code/name schema");
            check(Files.readAllLines(directory.resolve("results/CS102-result.csv"))
                            .equals(java.util.Arrays.asList("studentId,grade", "S1,NG")),
                    "recorded NG was not persisted");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testUnknownRelationshipIsRejected() throws IOException {
        Path directory = Files.createTempDirectory("student-record-invalid-csv");
        try {
            Files.write(directory.resolve("programs.csv"),
                    ("programmeCode,programmeName\nCS,Computing\n")
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("modules.csv"),
                    ("moduleCode,moduleName\nCS101,Programming\n")
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("program_modules.csv"),
                    ("programmeCode,moduleCode,semester\nCS,UNKNOWN,1\n")
                            .getBytes(StandardCharsets.UTF_8));

            Department department = new Department();
            boolean rejected = false;
            try {
                new CSV_handler(directory).read(department);
            } catch (IOException exception) {
                rejected = exception.getMessage().contains("unknown module code: UNKNOWN");
            }

            check(rejected, "unknown module reference was not reported");
            check(department.getProgrammes().isEmpty()
                            && department.getModules().isEmpty(),
                    "failed CSV loading should not leave partial department state");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testUnknownModuleResultFileIsRejected() throws IOException {
        Path directory = Files.createTempDirectory("student-record-unknown-result-file");
        try {
            Files.write(directory.resolve("modules.csv"),
                    "moduleCode,moduleName\nCS101,Programming\n"
                            .getBytes(StandardCharsets.UTF_8));
            Path resultsDirectory = directory.resolve("results");
            Files.createDirectories(resultsDirectory);
            Files.write(resultsDirectory.resolve("UNKNOWN-result.csv"),
                    "studentId,grade\n".getBytes(StandardCharsets.UTF_8));

            boolean rejected = false;
            try {
                new CSV_handler(directory).read(new Department());
            } catch (IOException exception) {
                rejected = exception.getMessage().contains("unknown module: UNKNOWN-result.csv");
            }
            check(rejected, "result file for an unknown module was not reported");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testDuplicateStudentModuleGradeIsRejected() throws IOException {
        Path directory = Files.createTempDirectory("student-record-duplicate-grade");
        try {
            Files.write(directory.resolve("programs.csv"),
                    "programmeCode,programmeName\nP1,Programme One\n"
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("modules.csv"),
                    "moduleCode,moduleName\nCS101,Programming\n"
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("program_modules.csv"),
                    "programmeCode,moduleCode,semester\nP1,CS101,1\n"
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("students.csv"),
                    ("studentId,name,programmeCode,currentYear,currentSemester,"
                            + "progressionStatus\nS1,Student One,P1,1,1,NOT_ASSESSED\n")
                            .getBytes(StandardCharsets.UTF_8));
            Path resultsDirectory = directory.resolve("results");
            Files.createDirectories(resultsDirectory);
            Files.write(resultsDirectory.resolve("CS101-result.csv"),
                    "studentId,grade\nS1,A1\nS1,NG\n".getBytes(StandardCharsets.UTF_8));

            boolean rejected = false;
            try {
                new CSV_handler(directory).read(new Department());
            } catch (IOException exception) {
                rejected = exception.getMessage().contains("duplicate student-module grade");
            }
            check(rejected, "duplicate student-module grades were not rejected");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testFacultyResultIsPersistedByCaller() throws IOException {
        Path directory = Files.createTempDirectory("student-record-result-update");
        try {
            CSV_handler storage = new CSV_handler(directory);
            Module module = new Module("CS101", "Programming");
            Programme programme = new Programme("P1", "Programme One");
            programme.addModule(module);
            Student student = new Student("Student One", "S1");
            Faculty faculty = new Faculty("Faculty One", "F1");

            Department department = new Department();
            department.addModule(module);
            department.addProgramme(programme);
            department.addStudent(student);
            department.registerStudent(student, programme);
            department.addFaculty(faculty, module);
            storage.write(department);
            faculty.setResult(student, Grade.A1);
            storage.update(student, module);

            check(Files.readAllLines(directory.resolve("results/CS101-result.csv"))
                            .equals(java.util.Arrays.asList("studentId,grade", "S1,A1")),
                    "faculty grade was not written immediately in the simplified schema");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testFacultyResultUpdatePreservesOtherStudents() throws IOException {
        Path directory = Files.createTempDirectory("student-record-result-regrade");
        try {
            CSV_handler storage = new CSV_handler(directory);
            Module module = new Module("CS101", "Programming");
            Programme programme = new Programme("P1", "Programme One");
            programme.addModule(module);
            Department department = new Department();
            department.addModule(module);
            department.addProgramme(programme);
            Student studentOne = new Student("Student One", "S1");
            Student studentTwo = new Student("Student Two", "S2");
            department.addStudent(studentOne);
            department.addStudent(studentTwo);
            department.registerStudent(studentOne, programme);
            department.registerStudent(studentTwo, programme);
            studentOne.receiveGrade(Grade.A1, module);
            studentTwo.receiveGrade(Grade.C1, module);
            storage.write(department);

            studentOne.receiveGrade(Grade.C3, module);
            storage.update(studentOne, module);

            Path resultsFile = directory.resolve("results/CS101-result.csv");
            check(Files.readAllLines(resultsFile)
                            .equals(java.util.Arrays.asList(
                                    "studentId,grade", "S1,C3", "S2,C1")),
                    "result update should replace one grade and preserve others");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testConflictingFacultyAssignmentIsRejected() throws IOException {
        Path directory = Files.createTempDirectory("student-record-conflicting-assignment");
        try {
            Files.write(directory.resolve("modules.csv"),
                    "moduleCode,moduleName\nCS101,Programming\n"
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("faculty.csv"),
                    "facultyId,name\nF1,Faculty One\nF2,Faculty Two\n"
                            .getBytes(StandardCharsets.UTF_8));
            Files.write(directory.resolve("faculty_modules.csv"),
                    ("facultyId,moduleCode\n"
                            + "F1,CS101\n"
                            + "F2,CS101\n")
                            .getBytes(StandardCharsets.UTF_8));

            boolean rejected = false;
            try {
                new CSV_handler(directory).read(new Department());
            } catch (IOException exception) {
                rejected = exception.getMessage()
                        .contains("module already has a faculty member");
            }
            check(rejected, "conflicting faculty assignments were not rejected");
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    void testImportedOldBranchData() throws IOException {
        CSV_handler handler = new CSV_handler();
        Department department = new Department();
        handler.read(department);
        check(department.getProgrammes().size() == 5, "programme sample count is incorrect");
        check(department.getModules().size() == 20, "module sample count is incorrect");
        check(department.getStudents().size() == 60, "student sample count is incorrect");
        check(department.getFaculties().size() == 20, "faculty sample count is incorrect");
        check(department.getFaculties().get(0).getModule() != null,
                "faculty taught module was not restored");
        check(!department.getFaculties().get(0).getStudents().isEmpty(),
                "faculty-student links were not rebuilt from the result files");

        Programme firstProgramme = department.getProgrammes().get(0);
        check(firstProgramme.getCode().equals("LM121"), "programme code was not migrated");
        check(firstProgramme.getModules().size() == 4,
                "programme modules were not migrated");
        check(firstProgramme.getModuleSemester("CS4012") == 1,
                "programme module semester was not migrated");

        Student firstStudent = department.getStudents().get(0);
        check(firstStudent.getPersonId().equals("25321633"),
                "student identifier was not migrated");
        check(firstStudent.getRegisteredModule("CS4012").getGrade() == Grade.A1,
                "student module grade was not migrated");
        check(firstStudent.getCurrentSemester() == 1,
                "student current semester was not restored");

        Student ngStudent = findStudent(department, "25321680");
        check(ngStudent.getRegisteredModule("CS6143").getGrade() == Grade.NG,
                "existing NG grade was not migrated");
        check(ngStudent.calculateOverallQCA() == 0.0,
                "recorded NG should contribute zero QPV to QCA");

        Path directory = Files.createTempDirectory("student-record-import-round-trip");
        try {
            try (Stream<Path> files = Files.walk(Paths.get("data"))) {
                for (Path file : (Iterable<Path>) files::iterator) {
                    if (Files.isRegularFile(file)
                            && file.getFileName().toString().endsWith(".csv")) {
                        Path relative = Paths.get("data").relativize(file);
                        Path target = directory.resolve(relative);
                        Files.createDirectories(target.getParent());
                        Files.copy(file, target);
                    }
                }
            }
            CSV_handler roundTrip = new CSV_handler(directory);
            Department roundTripDepartment = new Department();
            roundTrip.read(roundTripDepartment);
            roundTrip.write(roundTripDepartment);

            CSV_handler restored = new CSV_handler(directory);
            Department restoredDepartment = new Department();
            restored.read(restoredDepartment);
            check(restoredDepartment.getProgrammes().size() == 5,
                    "programme count changed after saving imported data");
            check(restoredDepartment.getModules().size() == 20,
                    "module count changed after saving imported data");
            check(restoredDepartment.getStudents().size() == 60,
                    "student count changed after saving imported data");
            check(countRecordedGrades(restoredDepartment) == 60,
                    "grade count changed after saving imported data");
            check(findStudent(restoredDepartment, "25321680")
                            .getRegisteredModule("CS6143").getGrade() == Grade.NG,
                    "NG grade was lost after saving imported data");
            try (Stream<Path> resultFiles = Files.list(directory.resolve("results"))) {
                check(resultFiles.filter(path ->
                                path.getFileName().toString().endsWith("-result.csv"))
                                .count() == 20,
                        "one result file per module was not restored");
            }
            check(Files.readAllLines(directory.resolve("program_modules.csv"))
                            .contains("LM121,CS4012,1"),
                    "programme module semester changed after saving imported data");
            check(Files.readAllLines(directory.resolve("results/CS4012-result.csv"))
                            .get(0).equals("studentId,grade"),
                    "result CSV header changed after saving imported data");
        } finally {
            deleteDirectory(directory);
        }
    }

    private static Student findStudent(Department department, String id) {
        for (Student student : department.getStudents()) {
            if (student.getPersonId().equals(id)) {
                return student;
            }
        }
        throw new AssertionError("Student not found: " + id);
    }

    private static int countRecordedGrades(Department department) {
        int count = 0;
        for (Student student : department.getStudents()) {
            if (student.getProgramme() == null) {
                continue;
            }
            for (Module module : student.getProgramme().getModules()) {
                if (module.getGrade() != null) {
                    count++;
                }
            }
        }
        return count;
    }

    private static void check(boolean condition, String message) {
        assertTrue(condition, message);
    }

    private static void deleteDirectory(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            Path[] entries = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
            for (Path entry : entries) {
                Files.delete(entry);
            }
        }
    }
}
