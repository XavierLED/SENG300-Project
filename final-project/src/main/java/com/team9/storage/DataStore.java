package com.team9.storage;

import java.util.Optional;

/**
 * Where CampusPlan's data is kept between runs. The application only ever talks to this interface,
 * so tests use InMemoryDataStore and the real program uses JsonFileDataStore (NFR-04, NFR-05).
 * Contract for every implementation:
 *  - load() never changes what is stored. A missing store gives Optional.empty(), unreadable or corrupt data throws.
 *  - save() is all-or-nothing. If it fails, the previously saved data is still there and still valid.
 * DataStore
 */
public interface DataStore {
	/**
     * Reads the saved data
     * @return the saved data, or empty if nothing has been saved yet
     * @throws StorageException if the data exists but cannot be read, is corrupt, or is an unsupported version.
     * The stored data is left untouched.
     */
	Optional<AppData> load() throws StorageException;
	
	/**
     * Replaces the saved data with a new snapshot
     * @param data the complete data to save
     * @throws StorageException if the data cannot be written. The previously saved data is left untouched.
     */
	void save(AppData data) throws StorageException;
}
