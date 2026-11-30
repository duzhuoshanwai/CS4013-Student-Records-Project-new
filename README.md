# CS4013-Student-Records-Project

## Loading and saving application data

The application restores its state from CSV files in `data/` at startup:

```sh
javac -cp "lib/junit-platform-console-standalone-1.11.4.jar" *.java
java Main
```

`CSV_handler.read()` reads entity files first, then rebuilds relationships by ID.
Call `CSV_handler.write()` after application changes to persist the current state.
The loader rejects malformed rows and references to unknown IDs instead of
silently dropping them.
The simple CSV parser splits on commas, so field values must not contain commas.

`Department` owns the in-memory student, faculty, programme, and module
collections. `CSV_handler.read(department)` loads them into an empty Department;
`CSV_handler.write(department)` persists them when explicitly called. Faculty
grade updates remain immediately persisted.

## Running tests

The test suite uses JUnit 5. Compile and run it from the project root:

```sh
javac -cp "lib/junit-platform-console-standalone-1.11.4.jar" *.java
java -jar lib/junit-platform-console-standalone-1.11.4.jar execute --class-path . --scan-class-path
```

The CSV files use these headers:

| File | Columns |
|---|---|
| `programs.csv` | `programmeCode,programmeName` |
| `modules.csv` | `moduleCode,moduleName` |
| `faculty.csv` | `facultyId,name` |
| `students.csv` | `studentId,name,programmeCode,currentYear,currentSemester,progressionStatus` |
| `program_modules.csv` | `programmeCode,moduleCode,semester` |
| `faculty_modules.csv` | `facultyId,moduleCode` |
| `results/<moduleCode>-result.csv` | `studentId,grade` |

Semester numbers are global course-semester indexes (1, 2, 3, ...). `currentYear`
is maintained independently; progressing advances `currentSemester` only.
`program_modules.csv` stores each module's curriculum semester and this mapping
is copied with each student's programme.

A faculty member teaches one module at a time; the taught module is stored without
an academic year or semester. A module can have at most one assigned faculty
member, so `faculty_modules.csv` holds at most one `facultyId,moduleCode` row per
faculty member. `Faculty.setResult(student, grade)` needs no module argument: the
module is the one the faculty member teaches. It rejects students whose
registered programme does not include that module and records the result in
their current semester.

Each module has its own file under `data/results/`; a missing result file means
that module has no recorded results yet. A result row records one student's
current grade for that module; it has no attempt history. The grade is stored on
the student's copied Module, and an ungraded module has a null grade. An
explicit `NG` is a recorded fail grade: it has 0.00 QPV and contributes to the
arithmetic average, while `P` and `N` remain non-quality grades. Semester QCA uses
the modules mapped to `currentSemester`; overall QCA uses all recorded module
grades. Transcripts list recorded grades and their curriculum semesters.
Students own copies of their registered programme and its modules.

The sample programme, module, student, and result records were migrated from
the [`old` branch dataset at commit `c8278e9`](https://github.com/Cs4013Group22026StudentRecordSystem/CS4013-Student-Records-Project/tree/c8278e94e1868eb57e0dbaaa4ee0fd02738329cd/data).
The source module file did not include module names, so `moduleName` is set to
the module code. Historical result semesters were backfilled from each
programme-module curriculum mapping. Source students did not have a progression
decision, so their imported status is `NOT_ASSESSED`. Their current semester is
the latest semester represented by their results. This imports
5 programmes, 20 modules, 60 students, and 60 grades. The source
progression and award CSVs contained headers only and are retained as empty
templates; the current loader does not yet model those records. The source
branch had no faculty or teaching-assignment records, so those files start empty.
