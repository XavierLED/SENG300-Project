package com.team9.scheduling;

import java.util.List;

/**
 * The outcome of a search for a room and time (FR-04)
 * SuggestionResult
 * 
 * @param suggestions, up to five best valid candidates, best first
 * @param validCount, how many valid candidates exist in total (more than are listed if over five)
 * @param report, the counts that explain an empty result (also filled in when there are suggestions)
 */
public record SuggestionResult(List<Suggestion> suggestions, int validCount, NoResultReport report) {
    /** @return true if no valid room and time exists */
    public boolean isEmpty() {
        return suggestions.isEmpty();
    }
}
