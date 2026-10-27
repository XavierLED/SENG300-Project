package com.team9.student;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.File;
import java.io.IOException;


public class StudentData {

    /**
     * Class to take data from a JSON file and convert it into a map for Student Manager
     */
    public static void LoadStudents(Path file) throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        ObjectNode jsonNode = objectMapper.createObjectNode();

    }

    /**
     * Class to take values from StudentManager map and save them to a JSON file
     */
    public static void SaveStudents(Path file) throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode jsonNode = objectMapper.readTree(new File(file));

    }

}