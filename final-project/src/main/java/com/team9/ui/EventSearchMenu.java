package com.team9.ui;

import java.util.List;

import com.team9.event.Event;

/**
 * Implements a search menu for an event
 * EventSearchMenu
 */
public class EventSearchMenu extends SearchMenu<Event>{
	
	/**
	 * Constructor for the event search menu
	 * @param input, the events to search, normally EventManager.getAll()
	 */
	public EventSearchMenu(List<Event> input) {
		super(input);
	}
	
	/**
	 * Filter the event by part of its title or by its exact ID, case-insensitive
	 * An empty search matches every event
	 */
	@Override
	protected boolean filter(Event object, String input) {
		String query = input.trim().toLowerCase();
		return object.getPlan().title().toLowerCase().contains(query) || Integer.toString(object.getID()).equals(query);
	}
}
