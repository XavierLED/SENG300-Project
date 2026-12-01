package com.team9.scheduling;

import java.util.Map;

/**
 * Why a search found nothing (FR-04). Every candidate (room, date and start time) is counted once,
 * under the first reason that rejected it: a room rule, or else the minimum attendance.
 * NoResultReport
 * @param candidatesChecked how many room/date/time candidates were examined
 * @param roomRejections candidates rejected because of the room (any room rule)
 * @param attendanceRejections candidates whose room was fine but too few invitees could attend
 * @param roomRejectionsByRule the room rejections split by rule, in the order the rules run
 */
public record NoResultReport(int candidatesChecked, int roomRejections, int attendanceRejections,
                             Map<String, Integer> roomRejectionsByRule) {

    /** @return multi-line text for the organizer */
    public String describe() {
        StringBuilder text = new StringBuilder();
        text.append("No valid room and time was found. ").append(candidatesChecked).append(" candidates were checked.\n");
        text.append("  Rejected because of the room: ").append(roomRejections).append('\n');
        for (Map.Entry<String, Integer> entry : roomRejectionsByRule.entrySet())
            text.append("    ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        text.append("  Rejected because too few invitees could attend: ").append(attendanceRejections).append('\n');
        return text.toString();
    }
}
