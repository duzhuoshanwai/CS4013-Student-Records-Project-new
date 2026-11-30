CS4013 Student Project Test Plan
Testing the CLI:
T1:
Test Student 
- choose S)
- enter valid student id 
Expected result: Student transcript of that student 
Actual result:

T2:
Test Student  - invalid id
- choose S
- enter invalid student id 
Expected result: error and returned
Actual result:

T3:
Test Faculty 
-	Choose F
-	Enter valid facultyId, studentId and grade
Expected result: student’s result is set
Actual result: 



T4:
Test Faculty - invalid grade 
-	Choose F
-	Enter valid facultyId, studentId 
-	Enter invalid grade
Expected result: returns error and adds nothing into student result
Actual result: 

T5:
Test Faculty - invalid studentId
-	Choose F
-	Enter valid facultyId 
-	Enter invalid studentId
Expected result: returns error 
Actual result: 

T6:
Test Faculty - invalid facultyId
-	Choose F
-	Enter invalid facultyId
Expected result: returns error 
Actual result: 

T7:
Test Department - add Student
-	Chosse D, then S
-	Enter valid student name and id
Expected result: student name + id added into student arraylist/CSV
Actual result: 

T8:
Test Department - add Programme
-	Chosse D, then P
-	Enter valid programme code and name
Expected result: programme code and name added into programme arraylist/CSV
Actual result: 

T9:
Test Department - add Module
-	Chosse D, then M
-	Enter valid module code and name
Expected result: module code and name added into module arraylist/CSV
Actual result: 

T10:
Test Department - Register student
-	Chosse D, then RS
-	Enter valid programme code and student id
Expected result: 
Actual result: 

T11:
Test Department - Register student
-	Chosse D, then RS
-	Enter invalid programme code 
Expected result: 
Actual result: 

T12:
Test Department - Register student
-	Chosse D, then RS
-	Enter valid programme code 
-	Enter invalid student id
Expected result: 
Actual result: 

T13:
(can add test q for all if want to)









Junit tests:


