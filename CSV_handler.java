import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Loads and persists the student records held by a {@link Department}.
 *
 * <p>The handler reads and writes programme, module, faculty, student,
 * programme-module, faculty-module, and per-module result CSV files. The
 * programme-module and faculty-module files store relationships by code or ID;
 * those relationships are resolved to the corresponding objects in the
 * department's catalogues. Result files are stored under {@code results/}, one
 * file per module. Award and progression-decision CSV files are not currently
 * processed.
 *
 * <p>When reading, all records are first loaded into a temporary department and
 * transferred to the supplied department only after validation succeeds. A
 * missing or empty CSV file is treated as containing no records.
 *
 * @see Storable
 */
public class CSV_handler implements Storable {
    private static final String PROGRAMS_HEADER = "programmeCode,programmeName";
    private static final String MODULES_HEADER = "moduleCode,moduleName";
    private static final String FACULTY_HEADER = "facultyId,name";
    private static final String STUDENTS_HEADER =
            "studentId,name,programmeCode,currentYear,currentSemester,progressionStatus";
    private static final String PROGRAM_MODULES_HEADER =
            "programmeCode,moduleCode,semester";
    private static final String FACULTY_MODULES_HEADER = "facultyId,moduleCode";
    private static final String MODULE_RESULTS_HEADER =
            "studentId,grade";

    private final Path dataDirectory;
    private Department department;

    /**
     * Creates a handler that uses the {@code data/} directory relative to the
     * application's working directory.
     */
    public CSV_handler() {
        this(Paths.get("data"));
    }

    /**
     * Creates a handler that uses the specified data directory.
     *
     * @param dataDirectory directory containing the CSV files
     * @throws IllegalArgumentException if {@code dataDirectory} is {@code null}
     */
    public CSV_handler(Path dataDirectory) {
        if (dataDirectory == null) {
            throw new IllegalArgumentException("Data directory cannot be null.");
        }
        this.dataDirectory = dataDirectory;
    }

    /**
     * Loads CSV records into an empty department and rebuilds their relationships.
     *
     * <p>Loading proceeds from programmes and modules to their links, then
     * faculty and students, teaching assignments, and results. IDs and codes in
     * the relationship files must refer to records that have already been
     * loaded. The supplied department is populated only after every file and
     * relationship has been validated.
     *
     * @param department the empty Department to populate
     * @throws IllegalArgumentException if {@code department} is {@code null} or
     *         is not empty
     * @throws IOException if a CSV has an invalid header or row, or refers to
     *         an unknown ID, code, or module
     */
    @Override
    public void read(Department department) throws IOException {
        requireEmptyDepartment(department);
        Department loaded = new Department();
        loadProgrammes(loaded);
        loadModules(loaded);
        loadProgrammeModules(loaded);
        loadFaculty(loaded);
        loadStudents(loaded);
        loadFacultyModules(loaded);
        loadResults(loaded);
        department.transferLoadedStateFrom(loaded);
        this.department = department;
    }

    private void loadProgrammes(Department department) throws IOException {
        for (String[] row : readRows("programs.csv", PROGRAMS_HEADER, 2)) {
            String code = required("programs.csv", row, 0);
            if (department.findProgramme(code) != null) {
                throw invalidRow("programs.csv", row, "duplicate programme code");
            }
            department.addProgramme(new Programme(
                    code,
                    required("programs.csv", row, 1)));
        }
    }

    private void loadModules(Department department) throws IOException {
        for (String[] row : readRows("modules.csv", MODULES_HEADER, 2)) {
            String code = required("modules.csv", row, 0);
            if (department.findModule(code) != null) {
                throw invalidRow("modules.csv", row, "duplicate module code");
            }
            department.addModule(new Module(code, required("modules.csv", row, 1)));
        }
    }

    private void loadFaculty(Department department) throws IOException {
        for (String[] row : readRows("faculty.csv", FACULTY_HEADER, 2)) {
            String id = required("faculty.csv", row, 0);
            if (department.findFaculty(id) != null) {
                throw invalidRow("faculty.csv", row, "duplicate faculty ID");
            }
            department.addFaculty(new Faculty(required("faculty.csv", row, 1), id));
        }
    }

    private void loadStudents(Department department) throws IOException {
        for (String[] row : readRows("students.csv", STUDENTS_HEADER, 6)) {
            String id = required("students.csv", row, 0);
            if (department.findStudent(id) != null) {
                throw invalidRow("students.csv", row, "duplicate student ID");
            }

            Student student = new Student(required("students.csv", row, 1), id);
            String programmeCode = row[2].trim();
            Programme programme = null;
            if (!programmeCode.isEmpty()) {
                programme = department.findProgramme(programmeCode);
                if (programme == null) {
                    throw invalidRow("students.csv", row,
                            "unknown programme code: " + programmeCode);
                }
            }

            student.setCurrentYear(positiveInt("students.csv", row, 3));
            student.setCurrentSemester(positiveInt("students.csv", row, 4));
            try {
                student.setProgressionStatus(required("students.csv", row, 5));
            } catch (IllegalArgumentException exception) {
                throw invalidRow("students.csv", row, "invalid progression status");
            }
            department.addStudent(student);
            if (programme != null) {
                department.registerStudent(student, programme);
            }
        }
    }

    private void loadProgrammeModules(Department department) throws IOException {
        for (String[] row : readRows("program_modules.csv", PROGRAM_MODULES_HEADER, 3)) {
            String programmeCode = required("program_modules.csv", row, 0);
            String moduleCode = required("program_modules.csv", row, 1);
            Programme programme = department.findProgramme(programmeCode);
            Module module = department.findModule(moduleCode);

            if (programme == null) {
                throw invalidRow("program_modules.csv", row,
                        "unknown programme code: " + programmeCode);
            }
            if (module == null) {
                throw invalidRow("program_modules.csv", row,
                        "unknown module code: " + moduleCode);
            }

            try {
                int semester = positiveInt("program_modules.csv", row, 2);
                programme.addModule(module, semester);
            } catch (IllegalArgumentException exception) {
                throw invalidRow("program_modules.csv", row, exception.getMessage());
            }
        }
    }

    private void loadFacultyModules(Department department) throws IOException {
        for (String[] row : readRows("faculty_modules.csv", FACULTY_MODULES_HEADER, 2)) {
            String facultyId = required("faculty_modules.csv", row, 0);
            String moduleCode = required("faculty_modules.csv", row, 1);

            Faculty faculty = department.findFaculty(facultyId);
            Module module = department.findModule(moduleCode);
            if (faculty == null) {
                throw invalidRow("faculty_modules.csv", row,
                        "unknown faculty ID: " + facultyId);
            }
            if (module == null) {
                throw invalidRow("faculty_modules.csv", row,
                        "unknown module code: " + moduleCode);
            }
            if (department.findFacultyForModule(moduleCode) != null) {
                throw invalidRow("faculty_modules.csv", row,
                        "module already has a faculty member");
            }

            try {
                department.assignFacultyToModule(faculty, module);
            } catch (IllegalArgumentException exception) {
                throw invalidRow("faculty_modules.csv", row, exception.getMessage());
            }
        }
    }

    private void loadResults(Department department) throws IOException {
        for (Module module : department.getModules()) {
            String filename = moduleResultsFilename(module.getCode());
            for (String[] row : readRows(filename, MODULE_RESULTS_HEADER, 2)) {
                String studentId = required(filename, row, 0);

                Student student = department.findStudent(studentId);
                if (student == null) {
                    throw invalidRow(filename, row, "unknown student ID: " + studentId);
                }
                Module studentModule = student.getRegisteredModule(module.getCode());
                if (studentModule == null) {
                    throw invalidRow(filename, row,
                            "student is not registered for module: " + module.getCode());
                }
                if (studentModule.getGrade() != null) {
                    throw invalidRow(filename, row, "duplicate student-module grade");
                }

                Grade grade;
                try {
                    grade = Grade.valueOf(required(filename, row, 1).toUpperCase());
                } catch (IllegalArgumentException exception) {
                    throw invalidRow(filename, row, "invalid grade");
                }
                try {
                    student.receiveGrade(grade, module);
                } catch (IllegalArgumentException exception) {
                    throw invalidRow(filename, row, exception.getMessage());
                }
                Faculty faculty = department.findFacultyForModule(module.getCode());
                if (faculty != null) {
                    faculty.addStudent(student);
                }
            }
        }
        validateModuleResultFiles(department);
    }

    /**
     * Validates and writes the department's current state to the CSV files.
     *
     * <p>Existing supported CSV files are overwritten. Entity records are
     * written separately from programme-module and faculty-module links, and
     * each module's recorded student grades are written to its result file.
     *
     * @param department the Department state to persist
     * @throws IllegalArgumentException if {@code department} is {@code null}
     * @throws IllegalStateException if the department contains inconsistent
     *         relationships
     * @throws IOException if a file cannot be written
     */
    @Override
    public void write(Department department) throws IOException {
        if (department == null) {
            throw new IllegalArgumentException("Department cannot be null.");
        }
        checkRelationships(department);
        Files.createDirectories(dataDirectory);

        List<String> rows = new ArrayList<>();
        for (Programme programme : department.getProgrammes()) {
            rows.add(csv(programme.getCode(), programme.getName()));
        }
        writeRows("programs.csv", PROGRAMS_HEADER, rows);

        rows.clear();
        for (Module module : department.getModules()) {
            rows.add(csv(module.getCode(), module.getName()));
        }
        writeRows("modules.csv", MODULES_HEADER, rows);

        rows.clear();
        for (Faculty faculty : department.getFaculties()) {
            rows.add(csv(faculty.getPersonId(), faculty.getName()));
        }
        writeRows("faculty.csv", FACULTY_HEADER, rows);

        rows.clear();
        for (Student student : department.getStudents()) {
            String programmeCode = student.getProgramme() == null
                    ? ""
                    : student.getProgramme().getCode();
            rows.add(csv(student.getPersonId(), student.getName(), programmeCode,
                    Integer.toString(student.getCurrentYear()),
                    Integer.toString(student.getCurrentSemester()),
                    student.getProgressionStatus()));
        }
        writeRows("students.csv", STUDENTS_HEADER, rows);

        rows.clear();
        for (Programme programme : department.getProgrammes()) {
            for (Module module : programme.getModules()) {
                rows.add(csv(programme.getCode(), module.getCode(),
                        Integer.toString(programme.getModuleSemester(module.getCode()))));
            }
        }
        writeRows("program_modules.csv", PROGRAM_MODULES_HEADER, rows);

        rows.clear();
        for (Faculty faculty : department.getFaculties()) {
            if (faculty.getModule() != null) {
                rows.add(csv(faculty.getPersonId(), faculty.getModule().getCode()));
            }
        }
        writeRows("faculty_modules.csv", FACULTY_MODULES_HEADER, rows);

        writeResults(department);
        this.department = department;
    }

    /**
     * Persists one student's current grade for a module without rewriting other
     * CSV files.
     *
     * <p>The handler must already be associated with the student's department
     * through {@link #read(Department)} or {@link #write(Department)}. If the
     * student already has a row in that module's result file, the row is
     * replaced; otherwise, a new row is appended. Other students' rows are
     * preserved.
     *
     * @param student the student whose module grade changed
     * @param module the module whose result file should be updated
     * @throws IllegalArgumentException if either argument is {@code null}, the
     *         student has no recorded grade for the module, or the student does
     *         not have a usable ID or does not belong to the associated
     *         department
     * @throws IllegalStateException if the handler has not been associated with
     *         a department, or the module is not that department's registered
     *         object
     * @throws IOException if the existing result file is malformed, the module
     *         code cannot be used as a filename, or the result file cannot be
     *         written
     */
    @Override
    public void update(Student student, Module module) throws IOException {
        if (student == null) {
            throw new IllegalArgumentException("Student cannot be null.");
        }
        if (module == null) {
            throw new IllegalArgumentException("Module cannot be null.");
        }
        String studentId = student.getPersonId();
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID cannot be empty.");
        }
        if (department == null) {
            throw new IllegalStateException(
                    "Department must be loaded or written before updating grades.");
        }
        if (department.findStudent(studentId) != student) {
            throw new IllegalArgumentException(
                    "Student must belong to the current Department.");
        }
        if (department.findModule(module.getCode()) != module) {
            throw new IllegalStateException(
                    "Module must belong to the current Department.");
        }
        Module studentModule = student.getRegisteredModule(module.getCode());
        if (studentModule == null || studentModule.getGrade() == null) {
            throw new IllegalArgumentException(
                    "Student has no recorded result for this module.");
        }
        String filename = moduleResultsFilename(module.getCode());
        Files.createDirectories(dataDirectory.resolve("results"));
        List<String> rows = new ArrayList<>();
        Set<String> seenStudentIds = new HashSet<>();
        boolean updated = false;
        for (String[] row : readRows(filename, MODULE_RESULTS_HEADER, 2)) {
            String existingStudentId = required(filename, row, 0);
            if (!seenStudentIds.add(existingStudentId)) {
                throw invalidRow(filename, row, "duplicate student-module grade");
            }
            Grade existingGrade;
            try {
                existingGrade = Grade.valueOf(required(filename, row, 1).toUpperCase());
            } catch (IllegalArgumentException exception) {
                throw invalidRow(filename, row, "invalid grade");
            }
            if (existingStudentId.equals(studentId)) {
                rows.add(csv(studentId, studentModule.getGrade().name()));
                updated = true;
            } else {
                rows.add(csv(existingStudentId, existingGrade.name()));
            }
        }
        if (!updated) {
            rows.add(csv(studentId, studentModule.getGrade().name()));
        }
        writeRows(filename, MODULE_RESULTS_HEADER, rows);
    }

    private void writeResults(Department department) throws IOException {
        for (Module module : department.getModules()) {
            writeModuleResults(module, department);
        }
    }

    private void writeModuleResults(Module module, Department department) throws IOException {
        Files.createDirectories(dataDirectory.resolve("results"));
        List<String> rows = new ArrayList<>();
        for (Student student : department.getStudents()) {
            Module studentModule = student.getRegisteredModule(module.getCode());
            if (studentModule != null && studentModule.getGrade() != null) {
                rows.add(csv(student.getPersonId(), studentModule.getGrade().name()));
            }
        }
        writeRows(moduleResultsFilename(module.getCode()), MODULE_RESULTS_HEADER, rows);
    }

    private String moduleResultsFilename(String moduleCode) throws IOException {
        if (moduleCode == null || !moduleCode.matches("[A-Za-z0-9][A-Za-z0-9_-]*")) {
            throw new IOException("Invalid module code for result filename: " + moduleCode);
        }
        return "results/" + moduleCode + "-result.csv";
    }

    private void validateModuleResultFiles(Department department) throws IOException {
        Path resultsDirectory = dataDirectory.resolve("results");
        if (!Files.isDirectory(resultsDirectory)) {
            return;
        }

        try (Stream<Path> files = Files.list(resultsDirectory)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String filename = file.getFileName().toString();
                if (!Files.isRegularFile(file) || !filename.endsWith("-result.csv")) {
                    continue;
                }
                String moduleCode = filename.substring(0,
                        filename.length() - "-result.csv".length());
                if (department.findModule(moduleCode) == null) {
                    throw new IOException("Result file refers to unknown module: " + filename);
                }
            }
        }
    }

    private void requireEmptyDepartment(Department department) {
        if (department == null) {
            throw new IllegalArgumentException("Department cannot be null.");
        }
        if (!department.getProgrammes().isEmpty()
                || !department.getModules().isEmpty()
                || !department.getFaculties().isEmpty()
                || !department.getStudents().isEmpty()) {
            throw new IllegalArgumentException(
                    "Department must be empty before loading persisted data.");
        }
    }

    private List<String[]> readRows(String filename, String header, int columns)
            throws IOException {
        Path file = dataDirectory.resolve(filename);
        List<String[]> rows = new ArrayList<>();
        if (!Files.exists(file) || Files.size(file) == 0) {
            return rows;
        }

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.get(0).equals(header)) {
            throw new IOException(filename + " has an incorrect header.");
        }

        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).trim().isEmpty()) {
                continue;
            }
            String[] row = CsvCodec.parseLine(lines.get(i));
            if (row.length != columns) {
                throw new IOException(filename + " line " + (i + 1)
                        + " has the wrong number of columns.");
            }
            rows.add(row);
        }
        return rows;
    }

    private void writeRows(String filename, String header, List<String> rows)
            throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(header);
        lines.addAll(rows);
        Files.write(dataDirectory.resolve(filename), lines, StandardCharsets.UTF_8);
    }

    private void checkRelationships(Department department) {
        List<Student> students = department.getStudents();
        for (Programme programme : department.getProgrammes()) {
            for (Module module : programme.getModules()) {
                requireKnownModule(department, module);
            }
        }

        for (Faculty faculty : department.getFaculties()) {
            if (faculty.getModule() != null) {
                requireKnownModule(department, faculty.getModule());
            }
            for (Student student : faculty.getStudents()) {
                if (!students.contains(student)) {
                    throw new IllegalStateException("Faculty refers to an unknown student.");
                }
            }
        }

        for (Student student : students) {
            Programme studentProgramme = student.getProgramme();
            if (studentProgramme == null) {
                continue;
            }
            Programme template = department.findProgramme(studentProgramme.getCode());
            if (template == null) {
                throw new IllegalStateException(
                        "Student refers to an unknown programme.");
            }
            for (Module studentModule : studentProgramme.getModules()) {
                requireKnownModule(department, studentModule);
                if (!hasModule(template, studentModule.getCode())) {
                    throw new IllegalStateException(
                            "Student programme copy contains an unknown module.");
                }
                if (studentProgramme.getModuleSemester(studentModule.getCode())
                        != template.getModuleSemester(studentModule.getCode())) {
                    throw new IllegalStateException(
                            "Student programme copy has an inconsistent module semester.");
                }
            }
        }
    }

    private void requireKnownModule(Department department, Module target) {
        if (target == null || department.findModule(target.getCode()) == null) {
            throw new IllegalStateException("A relationship refers to an unknown module.");
        }
    }

    private boolean hasModule(Programme programme, String moduleCode) {
        for (Module module : programme.getModules()) {
            if (module.getCode().equals(moduleCode)) {
                return true;
            }
        }
        return false;
    }

    private String required(String filename, String[] row, int column)
            throws IOException {
        String value = row[column].trim();
        if (value.isEmpty()) {
            throw invalidRow(filename, row, "a required value is empty");
        }
        return value;
    }

    private int positiveInt(String filename, String[] row, int column)
            throws IOException {
        String value = required(filename, row, column);
        try {
            int number = Integer.parseInt(value);
            if (number < 1) {
                throw new NumberFormatException();
            }
            return number;
        } catch (NumberFormatException exception) {
            throw invalidRow(filename, row, "expected a positive whole number");
        }
    }

    private IOException invalidRow(String filename, String[] row, String message) {
        return new IOException(filename + " row " + Arrays.toString(row) + ": " + message);
    }

    private String csv(String... fields) {
        return CsvCodec.encodeRow(Arrays.asList(fields));
    }
}
