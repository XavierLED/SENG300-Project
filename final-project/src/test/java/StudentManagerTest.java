import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.team9.student.Student;
import com.team9.student.StudentManager;

/**
 * Implements the tests required to validate student management
 * StudentManagerTest
 */
public class StudentManagerTest {
    private final String validName="Johnation";
    private final String validEmail="john@ucalgary.ca";
    private final StudentManager manager = StudentManager.getManager();
    /**
     * Reset the manager between each subsequent test,
     */
    @BeforeEach 
    void setup(){
        manager.reset();
    }
    /**
     * Tests the StudentManager class when creating a student with an invalid email
     * Uses multiple emails with different spacings and other characters
     */
    @Test
    void testInvalidEmail(){
        String[] invalidEmails = new String[]{
            "john@ ucalgary.ca",
            "bpb.@bob@ucalgary.ca",
            " kpm@ cal.ca"
        };
        // For each invalid email test that it throws
        for(String email : invalidEmails){
            // Assert that this in fact throws
            assertThrows(IllegalArgumentException.class, ()->manager.createStudent(validName, email));
        }
    }
    /**
     * Tests the name when using names around the boundary size of 1-100
     */
    @Test 
    void testInvalidNames(){
        String[] invalidNames = new String[]{
            "",
            "1".repeat(101)
        };
        for(String name : invalidNames){
            assertThrows(IllegalArgumentException.class, ()->manager.createStudent(name, validEmail));
        }
    }
    /**
     * Tests if the manager successfully detects duplicate student emails
     */
    @Test 
    void testDuplicateEmail(){
        // Create an initial student
        manager.createStudent(validName, validEmail);
        // Assert that this should now throw
        assertThrows(IllegalArgumentException.class, ()->manager.createStudent(validName, validEmail));
    }
    /**
     * Tests that emails are compared without case, so the same email in capitals is still a duplicate
     */
    @Test
    void testDuplicateEmailDifferentCase(){
        manager.createStudent(validName, validEmail);
        assertThrows(IllegalArgumentException.class, ()->manager.createStudent(validName, "John@UCalgary.ca"));
        assertEquals(validEmail, manager.getStudent(" JOHN@ucalgary.ca ").getEmail());
    }
    /**
     * Creates a student, edits the name, and sees if the changes are reflected
     */
    @Test 
    void testStudentEditing(){
        // Create a student and edit the email
        Student student = manager.createStudent(validName, validEmail);
        manager.editEmail(student, "johan@gmail.com");
        // Assert the email has changed
        assertEquals("johan@gmail.com",student.getEmail() );
        // Edit the name of the student
        manager.editName(student, "martin");
        assertEquals("martin", student.getName());
    }
}
