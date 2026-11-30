import java.util.Scanner;
import java.io.IOException;

/**
 * Handles the command line interface for the student transcript system.
 */
public class CLI_Handler implements UserInterface{
    private Scanner scan;
    private final Storable storable;

    /**
     * Constructor 
     * Initialises the scanner and the persistence layer
     * @param storable the persistence used when a grade changes
     */
    public CLI_Handler(Storable storable) {
        if (storable == null) {
            throw new IllegalArgumentException("Storable cannot be null.");
        }
        this.storable = storable;
        scan = new Scanner(System.in);
    }

    /**
     * Runs student transcript system
     * @param department the department obj
     */
    @Override
    public void run(Department department)
    {
        boolean more = true;
        while(more) 
            {
                System.out.println("S)tudent F)aculty D)epartment Q)uit");
                String command = scan.nextLine().toUpperCase();

                if(command.equals("S")) 
                {
                    Student student = chooseStudent(department);
                    if (student != null) {
                        System.out.println(student.generateTranscript());
                    }
                }
                else if(command.equals("F")) 
                {
                    System.out.println("Enter facultyID:");
                    String facultyId = scan.nextLine();
                    Faculty faculty = department.findFaculty(facultyId); //need to add this in same way as student
                    if (faculty == null) {
                        System.out.println("FacultyID not found.");
                        continue;
                    }
                
                    Module module = faculty.getModule();
                    if (module == null) {
                        System.out.println("Module not found.");
                        continue;
                    }
                    System.out.println("Module:" + module.getCode());
                    
                    Student chosenStudent = chooseStudent(department);

                    if (chosenStudent != null) {
                        System.out.println("Enter grade:");
                        String gradeString = scan.nextLine().toUpperCase();
                        Grade grade = null;
                        for (Grade i : Grade.values()){                       
                            if (i.toString().equals(gradeString)) {
                                grade = i;
                                break;
                            }
                        }

                        if (grade == null) {
                            System.out.println("Input grade error");
                            continue;
                        }
                        try{
                          faculty.setResult(chosenStudent, grade);
                          storable.update(chosenStudent, module);
                        } catch (IllegalArgumentException e){
                            System.out.println("Error recording result: " + e.getMessage());
                        } catch (IOException e) {
                            System.out.println("Error saving result to CSV: " + e.getMessage());
                        }
                    }
                }
                else if(command.equals("D")) 
                {
                    boolean more2 = true;

                    while (more2) {
                        System.out.println("S) Add Student, P)Add Programme, M)Add Module, ");
                        System.out.println(" RS) Register Student to Programme, PS) Progression Status, Q) Quit");
                        String Command2 = scan.nextLine().toUpperCase();

                        if (Command2.equals("S")) {
                            System.out.println("Enter student name:");
                            String name = scan.nextLine();
                            System.out.println("Enter student ID:");
                            String studentId = scan.nextLine();
                            Student studentAdd = new Student(name, studentId);
                            try{
                                department.addStudent(studentAdd);
                            } catch (IllegalArgumentException e){
                                System.out.println("Error adding student:" + e.getMessage());
                            }
                        } else if (Command2.equals("P")) {
                            System.out.println("Enter programme code:");
                            String progCode = scan.nextLine();
                            System.out.println("Enter programme name:");
                            String progName = scan.nextLine();
                            Programme programmeAdd = new Programme(progCode, progName);
                            try{
                                department.addProgramme(programmeAdd);
                            } catch(IllegalArgumentException e){
                                System.out.println("Error adding programme: " + e.getMessage());
                            }
                        } else if (Command2.equals("M")) {
                            System.out.println("Enter module code:");
                            String moduleCode = scan.nextLine();
                            System.out.println("Enter module name:");
                            String moduleName = scan.nextLine();
                            Module moduleAdd = new Module(moduleCode, moduleName);
                            try{
                                department.addModule(moduleAdd);
                            } catch(IllegalArgumentException e){
                                System.out.println("Error adding module: " + e.getMessage());
                            }
                        } else if (Command2.equals("RS")) {
                            Student student = chooseStudent(department);
                            if (student == null) {
                                continue;
                            }
                            System.out.println("Enter programme code:");
                            String progCode = scan.nextLine();
                            Programme programme = department.findProgramme(progCode); // another one to make in department
                            if (programme == null) {
                                System.out.println("Programme not found.");
                                continue;
                            }
                            try{
                                department.registerStudent(student, programme);
                            } catch(IllegalArgumentException e){
                                System.out.println("Error registering student: "+ e.getMessage());
                            }
                        } else if (Command2.equals("PS")) {
                            Student student = chooseStudent(department);
                            if (student != null){
                                System.out.println("Progression Status: "+ department.identifyProgressionStatus(student));
                            }
                            
                        }else if (Command2.equals("Q")) {
                            more2 = false;
                        } else {
                            System.out.println("Invalid input. Try again");
                        }
                    }
                }
                else if(command.equals("Q")) 
                {
                    more = false;
                }
                else 
                {
                    System.out.println("Invalid input. Try again.");
                }
            }
    }

    /**
     * Asks user to input studentid
     * then calls department method to search through each student's id in the arraylist and return the one it equals
     * @param department the department obj
    */
    private Student chooseStudent(Department department) {
        System.out.println("Enter student ID:");
        String studentId = scan.nextLine();
        Student student = department.findStudent(studentId);
        if (student == null) {
            System.out.println("Student not found.");
        }
        return student;
    }
}
