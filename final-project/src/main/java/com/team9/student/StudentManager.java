package com.team9.student;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
/**
 * Singleton class to manage, create, and edit students for CampusPlan
 * StudentManager
 */
public class StudentManager {
    private int seedID = 0;
    private HashMap<Integer, Student> students = new HashMap<>();
    // Create our singleton at this instance
    private static StudentManager manager = new StudentManager();
    /**
     * Constructs a StudentManager instance, this is intentially private to prevent other classes from instantiating StudentManager
     */
    private StudentManager() {}

    /**
     * Returns the shared StudentManager instance
     * @return the StudentManager instance
     */
    public static StudentManager getManager() {
        return StudentManager.manager;
    }

    /**
     * Creates a student using the specified name and email
     * @param name the name of the student
     * @param email the email address of the student
     * @return the created student
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    public Student createStudent(String name, String email) throws IllegalArgumentException {
        // Generate an id by repeatably incrementing our seedID until we no-longer fetch a valid student
        int id;
        while(this.getStudent(id = seedID++) != null);
        // Call our private student method
        return createStudent(id, name, email);
    }

    /**
     * Creates a student using the specified name and email
     * @param name the name of the student
     * @param email the email address of the student
     * @return the created student
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    private Student createStudent(int id, String name, String email) throws IllegalArgumentException {
        // Validate the name and email provided
        if(!isValidName(name)) throw new IllegalArgumentException("Invalid name provided: " + name);
        if(!isValidEmail(email)) throw new IllegalArgumentException("Invalid email provided: " + email);
        // Validate that this email address is actually unique
        if()
        return new Student(id, name, email);
    }
    /**
     * Validates a provided name string
     * @param name The name to validate
     * @return True if the name falls within the required specifications 1-100 characters
     */
    private boolean isValidName(String name){
        // Check if the name is within the valid parameters
        return name.length() <= 100 && name.length() >= 1;
    }
    /**
     * Validates a provided email string
     * @param email The email to validate
     * @return True if the email follows the format <non-whitespace>@<non-whitespace>.<non-whitespace> and of course no whitespace
     */
    private  boolean isValidEmail(String email){
        // We use a regex to check if the email matches the format. I searched up IETF email rules and they are ridiculous
        // We will just assume emails are in the following formats <non-whitespace>@<non-whitespace>.<non-whitespace>
        return email.matches("[^\\s]+@[^\\s]+\\.[^\\s]+");
    }

    /**
     * Retrieves a student using the specified ID
     * @param id the ID of the student to retrieve
     * @return the matching student
     */
    public Student getStudent(int id) {
        return this.students.get(id);
    }

    /**
     * Filters students according to the supplied predicate
     * @param filter the filter used to filter students, passed directly into a stream
     * @return a list of students matching the filter
     */
    private List<Student> filterStudents(
            Predicate<Student> filter) {
                // Simply stream our students and apply to filter exactly
                return students.values().stream().filter(filter).toList();
    }

    /**
     * Updates the name of the specified student
     * @param student the student whose name will be updated
     * @param name the new name
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    public void editName(Student student, String name)
            throws IllegalArgumentException {
    }

    /**
     * Updates the email address of the specified student
     * @param student the student whose email will be updated
     * @param email the new email address
     * @throws IllegalArgumentException if the supplied arguments are invalid
     */
    public void editEmail(Student student, String email)
            throws IllegalArgumentException {
    }

    /**
     * Searches for students by name
     * @param name the name to search for
     * @return a list of students matching the specified name
     */
    public List<Student> searchName(String name) {
        // Filter our all students thats name starts with the provided string
        return filterStudents((student)->student.getName().startsWith(name));
    }

    /**
     * Searches for students by email address
     * @param email the email address to search for
     * @return a list of students matching the specified email
     */
    public List<Student> searchEmail(String email) {
        // Filter all our students with the case insensitive emails -> trimming + toLowerCase
        return filterStudents((student)->student.getInsensitiveEmail().startsWith(email.trim().toLowerCase()));
    }

    /**
     * Imports students from the supplied list of student records
     * @param students the list of student records to import
     * @throws IllegalArgumentException if the supplied records are invalid
     */
    public void importStudents(List<Map<String, String>> students) throws IllegalArgumentException {
    }
}

