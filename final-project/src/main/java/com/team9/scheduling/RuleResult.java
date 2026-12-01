package com.team9.scheduling;

/**
 * The outcome of one RoomRule check: either a pass, or a failure with a reason.
 * Immutable. Use the factory methods instead of the constructor.
 * RuleResult
 *
 * @param passed true if the room and time satisfy the rule
 * @param reason why the rule failed, or null if it passes
 */
public record RuleResult(boolean passed, String reason) {

    /**
     * Validates that a failure always carries a reason
     * @throws IllegalArgumentException if a failed result has no reason, or a passed result has one
     */
    public RuleResult {
        if (passed && reason != null)
            throw new IllegalArgumentException("A passing result cannot have a reason");
        if (!passed && (reason == null || reason.isBlank()))
            throw new IllegalArgumentException("A failing result needs a reason");
    }

    /** @return a passing result */
    public static RuleResult pass() {
        return new RuleResult(true, null);
    }

    /**
     * @param reason why the rule failed, shown to the organizer and used for the "no result" counts
     * @return a failing result with the given reason
     */
    public static RuleResult fail(String reason) {
        return new RuleResult(false, reason);
    }
}
