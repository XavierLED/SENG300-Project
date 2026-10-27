package com.team9.storage;
import java.util.Optional;

/**
 * A DataStore that keeps the snapshot in memory. Used by tests so they need no files (NFR-04).
 * AppData is immutable, so keeping the reference is safe.
 * InMemoryDataStore
 */
public class InMemoryDataStore implements DataStore{
	private AppData saved;
	
    /** Creates a store with nothing saved, like a first run */
	public InMemoryDataStore() {}
	
    /**
     * Creates a store that already holds data
     * @param initial the data to start with
     */
	public InMemoryDataStore(AppData init) {
		this.saved = init;
	}
	
	@Override
	public Optional<AppData> load() {
		return Optional.ofNullable(saved);
	}
	
	@Override
	public void save(AppData data) throws StorageException {
		if (data == null) throw new StorageException("There is no data to save");
		this.saved = data;
	}
 }
