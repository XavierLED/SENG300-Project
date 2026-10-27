package com.team9.ui;

import java.util.List;

import com.team9.student.Student;
/**
 * Implements a search menu for a student
 * StudentSearchMenu
 */
public class StudentSearchMenu extends SearchMenu<Student>{

    /**
     * Constructor for the student search menu. 
     * @param input The input list. This is redundant because of the singleton student manager
     */
    public StudentSearchMenu(List<Student> input) {
        super(input);
    }
    /**    (non-Javadoc)
     * Filter the student by both name and email, updated CASE-INSENSITIVE
     * @see com.team9.ui.SearchMenu#filter(java.lang.Object, java.lang.String)
     */
    @Override
    protected boolean filter(Student object, String input) {
        String query = input.trim().toLowerCase();
        return object.getName().toLowerCase().contains(query) || object.getInsensitiveEmail().contains(query);
    }

}
