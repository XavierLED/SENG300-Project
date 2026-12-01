package com.team9.app;

import java.util.List;
import java.util.OptionalInt;
import java.util.function.IntFunction;

import com.team9.event.EventStatus;
import com.team9.event.Response;

/**
 * A snapshot of one event's attendance, responses (what each invitee said) and eligibilty
 * (whether they could attend, from availability & clashes) are 2 separate facts and are 
 * reported separately. (FR-06)
 * 
 * AttendanceSummary
 * @param eventId, the event described
 * @param status, event's status
 * @param rows, one row per invitee, in invitee order
 * @param accepted, number of ACCEPTED responses
 * @param declined, number of DECLINED responses
 * @param pending, number of PENDING responses
 * @param eligibleCount, how many invitees could attend, empty when event has no time yet
 */
public record AttendanceSummary(int eventId, EventStatus status, List<Row> rows, int accepted, int declined, int pending, OptionalInt eligibleCount) {
	
	//Whether an invitee could attend the scheduled time
	public enum Eligibility {
		ELIGIBLE,		//Available entire time
		INELIGIBLE,		//Cannot attend, see row's reason
		NOT_EVALUATED	//Event has no time yet, so eligibility cannot be judged
	}
	
	/**
	 * One invitee
	 * @param studentId, the student
	 * @param response, what they answered
	 * @param eligibility, whether or not they can attend
	 * @param reason, why not, null unless INELIGIBLE
	 */
	public record Row(int studentId, Response response, Eligibility eligibility, String reason) {}
	
	/**
	 * Needlessly complicated way to display the summary of all responses and eligiblity
	 * @param nameOf, turns a student ID into name to show
	 * @return multi-line text block
	 */
	public String describe(IntFunction<String> nameOf) {
		StringBuilder text = new StringBuilder();
		text.append("Responses: ").append(accepted).append(" accepted, ")
									.append(declined).append(" declined, ")
									.append(pending).append(" pending\n");
		
		if (eligibleCount.isPresent()) {
			text.append("Eligible to attend (available, no clashes): ")
									.append(eligibleCount.getAsInt())
									.append(" of ").append(rows.size()).append('\n');
		} else {
			text.append("Eligible to attend: not known until event is scheduled\n");
		}
		
		for (Row row : rows) {
			text.append("  ").append(nameOf.apply(row.studentId())).append(" - ").append(row.response());
			if (row.eligibility() == Eligibility.ELIGIBLE) text.append(" | eligible");
			else if (row.eligibility() == Eligibility.INELIGIBLE) text.append(" | not eligible: ").append(row.reason());
			text.append('\n');
		}
		return text.toString();
	}
	
}
