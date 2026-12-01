package com.team9;

import java.nio.file.Files;
import java.nio.file.Path;
import com.team9.app.CampusPlanApp;
import com.team9.storage.JsonFileDataStore;
import com.team9.storage.StorageException;

public class Main {
        static final Path DATA_FILE = Path.of("data", "campusplan.json");
        static final Path SEED_FOLDER = Files.isDirectory(Path.of("sample-data"))
                ? Path.of("sample-data")
                : Path.of("final-project", "sample-data");
        
        public static void main(String[] args) {
        	CampusPlanApp app = new CampusPlanApp(new JsonFileDataStore(DATA_FILE));
        	
        	try {
        		if (app.load()) {
        			System.out.println("Loaded saved data from " + DATA_FILE);
        		} else {
        			System.out.println("No saved data found, starting empty.");
        			System.out.println("Use \"Save / Load Data\" to load the sample data.");
        		}
        	} catch (StorageException e) {
        		System.out.println(e.getMessage());
        		System.out.println("Starting with empty data. Saving is disabled, so that unreadable file is not overwritten.");
        	}
        	
        	new CampusPlanUI(app, SEED_FOLDER).run(); //TODO IN UI itself
        }
        
}