package com.team9.student;
/**
 * Represents an individual student within our CampusPlan project
 * Student
 */
public class Student {
    private int id;
    private String name;
    private String email;
    /**
     * Package private constructor intended to be only instantiated by StudentManager
     * *Note* that the Student class does not validate any arguments or updated names or emails but instead relied on StudentManager
     * @param id The immutable id of the student
     * @param name The name of the student
     * @param email The email of the student
     */
    Student(int id, String name, String email){
        this.id = id;
        this.name = name;
        this.email = email;
    }
    /**
     * Gets the ID of the student
     * @return The student id
     */
    public int getID(){
        return this.id;
    }
    /**
     * Gets the name of the student
     * @return The name of the student
     */
    public String getName(){
        return this.name;
    }
    /**
     * Returns the case senstive email provided. 
     * If the input email contained uppercase characters this will return that as well
     * @return The email of the student
     */
    public String getEmail(){
        return this.email;
    }
    /**
     * Updates the name of the student
     * This is only ever meant to be managed by StudentManager
     * @param name The new name of the current student
     */
    void updateName(String name){
        this.name = name;
    }
    /**
     * Updates the current email of the student
     * This is only ever meant to be managed by StudentManager
     * @param email The new email of the current student
     */
    void updateEmail(String email){
        this.email = email;
    }
    /**
     * Gets the case insensitive version of the email
     * This will always return the email in all lowercase
     * *Note* the document does specify we have to trim than lowercase for comparison, 
     * but that makes no sense considering the previous sentence says no whitespace can be in an email
     * @return The email in all lowercase
     */
    public String getInsensitiveEmail(){
        return this.email.toLowerCase();
    }
    /**    (non-Javadoc)
     * Returns the string representation of the class:
     * ID: <id> | Name: <name> | Email: <email>
     * @see java.lang.Object#toString()
     */
    @Override 
    public String toString(){
        return String.format("ID: %d | Name: %s | Email: %s", this.id, this.name, this.email);
    }
    /**    (non-Javadoc)
     * Implements hashcode via ID
     * @see java.lang.Object#hashCode()
     */
    @Override 
    public int hashCode(){
        return id;
    }
    /**    (non-Javadoc)
     * Implements equals via comparison of the IDs
     * @see java.lang.Object#equals(java.lang.Object)
     */
    @Override 
    public boolean equals(Object o){
        // If the object is an instance we compare the id's
        if(o instanceof Student student){
            return student.getID() == this.getID();
        }
        return  false;
    }
}
