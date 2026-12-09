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
    private int loadedVersion = 0;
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

    public int migratedFromVersion() {
        return loadedVersion != 0 && loadedVersion < AppData.CURRENT_VERSION ? loadedVersion : 0;
    }
	
	@Override
	public Optional<AppData> load() throws StorageException {
        loadedVersion = 0;
        // A missing file just means this is a first run
        if (!Files.exists(file)) return Optional.empty();
        AppData data;
        int version = 0;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonNode tree = mapper.readTree(reader);
            // It's wrong to upgrade the version without checking if it's valid so we do a double mapper call -> this will throw an exception in the likely case that info is malformed
            if (tree instanceof ObjectNode object) {
                version = versionOf(object);
                checkSupported(version);
                backUpOlderFile();
                upgrade(object, version);
            }
            data = tree == null || tree.isMissingNode() ? null : mapper.treeToValue(tree, AppData.class);
        } catch (IOException | RuntimeException e) {
            // Invalid JSON, wrong types, missing fields, invalid intervals/events and bad UTF-8 all end up here
            throw new StorageException("The data file " + file + " is corrupt or unreadable (" + reason(e)
                    + "). The file has NOT been changed.", e);
        }
        if (data == null)
            throw new StorageException("The data file " + file + " is empty. The file has NOT been changed.");
        loadedVersion = version;
        return Optional.of(data);
    }

    private static int versionOf(ObjectNode object) {
        JsonNode node = object.get("formatVersion");
        if (node == null || node.isNull()) return AppData.P2_VERSION;
        if (!node.isIntegralNumber() || !node.canConvertToInt())
            throw new IllegalArgumentException("formatVersion must be a whole number");
        return node.intValue();
    }

    private void checkSupported(int version) {
        if (version < AppData.P2_VERSION || version > AppData.CURRENT_VERSION)
            throw new IllegalArgumentException("unsupported format version " + version + " (this program reads versions "
                    + AppData.P2_VERSION + " to " + AppData.CURRENT_VERSION + ")");
    }

    private static void upgrade(ObjectNode object, int version) {
        if (version < AppData.CURRENT_VERSION) {
            if (!object.has("closures")) object.putArray("closures");
            JsonNode events = object.get("events");
            if (events != null && events.isArray()) {
                for (JsonNode event : events) {
                    if (event instanceof ObjectNode eventObject && !eventObject.has("history"))
                        eventObject.putArray("history");
                }
            }
        }
        object.put("formatVersion", AppData.CURRENT_VERSION);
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
    private void backUpOlderFile() throws IOException {
        if (!Files.isRegularFile(file)) return;
        int version;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonNode tree = mapper.readTree(reader);
            if (!(tree instanceof ObjectNode object)) return;
            version = versionOf(object);
            upgrade(object, version);
            mapper.treeToValue(tree, AppData.class);
        } catch (IOException | RuntimeException e) {
            return;
        }
        if (version >= AppData.CURRENT_VERSION) return;

        Path backup = file.resolveSibling(file.getFileName() + ".v" + version + ".bak");
        for (int n = 1; Files.exists(backup); n++) {
            if (Files.mismatch(backup, file) == -1L) return;   // same copy already exists
            backup = file.resolveSibling(file.getFileName() + ".v" + version + "." + n + ".bak");
        }
        Files.copy(file, backup);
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
