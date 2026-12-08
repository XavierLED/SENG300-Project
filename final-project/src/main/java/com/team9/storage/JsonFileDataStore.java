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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Keeps CampusPlan's data in one JSON file (FR-03, NFR-05)
 * - A missing file is not an error
 * - A corrupt, wrong, or unreadable file throws StorageException
 * - save() writes a temp next to the real then moves it into place, prevent errors/crashes from affecting the file
 * 
 * JsonFileDataStore
 */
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
	
	/**
	 * Gets the file this store uses
	 * @return the data file path
	 */
	public Path getFile() {
		return file;
	}
	
	@Override
	public Optional<AppData> load() throws StorageException {
        // A missing file just means this is a first run
        if (!Files.exists(file)) return Optional.empty();
 
        AppData data;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonNode tree = mapper.readTree(reader);
            // A P2 file has no closures section, a missing one means there are no closures (FR-09)
            if (tree instanceof ObjectNode object && !object.has("closures"))
                object.putArray("closures");
            data = tree == null || tree.isMissingNode() ? null : mapper.treeToValue(tree, AppData.class);
        } catch (IOException | RuntimeException e) {
            // Invalid JSON, wrong types, missing fields, invalid intervals/events and bad UTF-8 all end up here
            throw new StorageException("The data file " + file + " is corrupt or unreadable (" + reason(e)
                    + "). The file has NOT been changed.", e);
        }
        if (data == null)
            throw new StorageException("The data file " + file + " is empty. The file has NOT been changed.");
        // P3 will migrate older versions here (and back up the original first)
        if (data.formatVersion() != AppData.CURRENT_VERSION)
            throw new StorageException("The data file " + file + " has unsupported format version "
                    + data.formatVersion() + " (this program reads version " + AppData.CURRENT_VERSION
                    + "). The file has NOT been changed.");
        return Optional.of(data);
	}
	
	/**
	 * Writes to a temp file first, then moves it over the real file
	 */
	@Override
	public void save(AppData data) throws StorageException {
        if (data == null) throw new StorageException("There is no data to save");
        Path temp = null;
        try {
            // The temp file must be in the same folder, otherwise the final move is not a simple rename
            Path folder = file.toAbsolutePath().getParent();
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, "campusplan-", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                mapper.writeValue(writer, data);
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                // Some file systems cannot do an atomic move, a normal replace is the best available
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            // Remove the half-finished temp file. The real file was never touched.
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // Nothing more we can do, and the real data file is still safe
                }
            }
            throw new StorageException("Could not save to " + file + " (" + reason(e)
                    + "). The previously saved data has NOT been changed.", e);
        }
	}
	
	/**
	 * Gets the first line of an error message
	 * @param e, the error
	 * @return a short reason
	 */
	private static String reason(Exception e) {
		String message = e.getMessage();
		if (message == null) return e.getClass().getSimpleName();
		return message.lines().findFirst().orElse(message);
	}
}
