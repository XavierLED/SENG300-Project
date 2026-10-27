package com.team9.storage;
 
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
 
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

public class JsonFileDataStore implements DataStore{
	private final Path file;
	private final ObjectMapper mapper;
	
	/**
	 * Creates a store for the given file, nothing is read/writen until load() or save()
	 * @param file where the JSON data lives
	 */
	public JsonFileDataStore(Path file) {
		if (file == null) throw new IllegalArgumentException("A data file path is required");
		this.file = file;
		this.mapper = JsonMapper.builder()
				.addModule(new JavaTimeModule())
				.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
				.enable(SerializationFeature.INDENT_OUTPUT)
				.enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
				.enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
				.build();
	}
	
	public Path getFile() {
		return file;
	}
	
	@Override
	public Optional<AppData> load() throws StorageException {
		if (!Files.exists(file)) return Optional.empty();
		
		AppData data;
		//TODO WIP
	}
	
	@Override
	public void save(AppData data) throws StorageException {
		//TODO WIP
	}
}
