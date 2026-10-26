# Use Cases

**Actor:** Organizer (the only user; they enter everything for the students)

Notes:
- "2a" means an alternative or error at step 2
- If something gets rejected, nothing is saved or changed (NFR-02)
- Anything the brief doesn't say is marked as an assumption (A-1, A-2...) and listed at the bottom with questions for the TA

| ID | Use case | FR | Release |
|---|---|---|---|
| UC-01 | Create Student | FR-01 | P1 |
| UC-02 | View Student | FR-01 | P1 |
| UC-03 | Search Students | FR-01 | P1 |
| UC-04 | Edit Student | FR-01 | P1 |
| UC-05 | View and Filter Rooms | FR-01 | P1 |
| UC-06 | Enter Student Availability | FR-02 | P1 |
| UC-07 | Draft Event | FR-02 | P1 |
| UC-08 | Edit Event | FR-02 | P1 |
| UC-09 | Save and Load Data | FR-03 | P1 |
| UC-10 | Get Suggestions | FR-04 | P2 |
| UC-11 | Confirm Event | FR-05 | P2 |
| UC-12 | Cancel Event | FR-05 | P2 |
| UC-13 | Record Invitee Responses | FR-06 | P2 |

### Use case diagram

![Use case diagram](../design/diagrams/usecase.png)

### UC-01 Create Student
| Create Student | |
|---|---|
| Requirement | FR-01 |
| Primary Actor | Organizer |
| Goal | Add a new student to the system so they can be invited to events |
| Precondition | The app is open and the data is loaded |
| Trigger | Organizer chooses to create a new student |
| Main success | 1. Organizer enters the student's name and email<br>2. System removes extra spaces at the start and end<br>3. System checks the name is 1-100 characters<br>4. System checks the email has exactly one @, text on both sides, and no spaces<br>5. System checks no other student has that email (not case sensitive)<br>6. System gives the student a new ID and saves them |
| Alternative | 3a. Name is empty or over 100 characters. Organizer is told and nothing is saved<br>4a. Email is invalid (e.g. "sam.uni.ca" or "sam @uni.ca"). Organizer is told and nothing is saved<br>5a. Another student already has the email (e.g. "Sam@Uni.ca" vs "sam@uni.ca"). Organizer is told which student has it and nothing is saved |
| Postcondition | Student is saved with an ID that never changes and can be invited to events |

### UC-02 View Student
| View Student | |
|---|---|
| Requirement | FR-01 |
| Primary Actor | Organizer |
| Goal | See a student's info |
| Precondition | Data is loaded |
| Trigger | Organizer asks to view a student |
| Main success | 1. Organizer enters the student's ID (or picks one from a search)<br>2. System finds the student<br>3. System shows their ID, name, email and availability |
| Alternative | 1a. ID isn't a valid number. Organizer is told<br>2a. No student has that ID. Organizer is told |
| Postcondition | Nothing is changed |

### UC-03 Search Students
| Search Students | |
|---|---|
| Requirement | FR-01 |
| Primary Actor | Organizer |
| Goal | Find students using part of their name or email |
| Precondition | Data is loaded |
| Trigger | Organizer chooses to search for a student |
| Main success | 1. Organizer picks search by name or by email and types some text<br>2. System finds every student whose name/email contains that text, ignoring upper/lower case (A-1)<br>3. System shows the matches (ID, name, email) |
| Alternative | 1a. Search text is empty. Organizer is asked to type something (A-2)<br>2a. Nothing matches. System says no students were found |
| Postcondition | Nothing is changed |

### UC-04 Edit Student
| Edit Student | |
|---|---|
| Requirement | FR-01 |
| Primary Actor | Organizer |
| Goal | Change a student's name or email (the ID can't be changed) |
| Precondition | The student exists |
| Trigger | Organizer asks to edit a student |
| Main success | 1. Organizer enters the student's ID<br>2. System shows the current name and email<br>3. Organizer enters a new name and/or email<br>4. System checks them with the same rules as Create Student (the student's own email doesn't count as a duplicate)<br>5. System saves the new values, ID stays the same |
| Alternative | 2a. Student not found. Organizer is told<br>4a. New name or email is invalid. Organizer is told and nothing changes<br>4b. New email belongs to a different student. Organizer is told and nothing changes |
| Postcondition | Name/email are updated, ID is the same, and events the student is invited to still point to them |

### UC-05 View and Filter Rooms
| View and Filter Rooms | |
|---|---|
| Requirement | FR-01 |
| Primary Actor | Organizer |
| Goal | See the rooms and find ones that fit (e.g. 6 seats + whiteboard) |
| Precondition | Rooms are loaded from the seed file (the organizer can't add or edit rooms) |
| Trigger | Organizer opens the room list |
| Main success | 1. System lists every room with its ID, name, capacity and features<br>2. Organizer can enter a minimum capacity and/or features they need (WHITEBOARD, PROJECTOR, ACCESSIBLE)<br>3. System only shows rooms with at least that capacity that have all the features |
| Alternative | 1a. No rooms are loaded. System tells the organizer to load the seed data<br>2a. Capacity isn't a whole number from 1-100. Organizer is told<br>2b. Feature doesn't exist (e.g. "TV"). Organizer is told the valid features<br>3a. No room matches. System says so |
| Postcondition | Nothing is changed |

### UC-06 Enter Student Availability
| Enter Student Availability | |
|---|---|
| Requirement | FR-02 |
| Primary Actor | Organizer |
| Goal | Save when a student is free so the system knows who can come to events |
| Precondition | The student exists |
| Trigger | Organizer chooses to enter availability for a student |
| Main success | 1. Organizer enters the student's ID<br>2. System shows the student's current free times<br>3. Organizer enters a date, start time and end time<br>4. System checks the times are on the hour or half hour, start is before end, and it's between 08:00 and 22:00<br>5. System saves it, merging it with any time on the same day that it overlaps or touches (e.g. 9-10 and 10-11 become 9-11)<br>6. System shows the updated free times |
| Alternative | 1a. Student not found. Organizer is told<br>3a. Date or time is in the wrong format. Organizer is told<br>4a. Time isn't on a half hour (e.g. 9:15). Rejected and nothing is saved<br>4b. End is the same as or before start. Rejected and nothing is saved<br>4c. Time is outside 08:00-22:00. Rejected and nothing is saved<br>5a. Time is already covered by an existing free time. Nothing changes and the organizer is told<br>6a. Organizer removes a free time instead (A-3). If the student has ACCEPTED an event during that time, it's rejected and that event is shown. The organizer has to change the response or cancel the event first |
| Postcondition | Free times are saved with no overlaps and stay after a restart. If a student has no free time saved, they count as not available |

### UC-07 Draft Event
| Draft Event | |
|---|---|
| Requirement | FR-02 |
| Primary Actor | Organizer |
| Goal | Create a new event with its requirements, without picking a room or time yet |
| Precondition | At least 2 students exist |
| Trigger | Organizer asks to create a new event |
| Main success | 1. Organizer enters the title, the invited students, the first and last day it could happen, how long it is, the room features needed, and the minimum number of people who must be able to come<br>2. System checks:<br>- title is 1-100 characters<br>- 2-20 invitees, all real students, no one listed twice<br>- date range is 1-7 days in a row<br>- length is 30-180 minutes in 30 minute steps<br>- features are WHITEBOARD, PROJECTOR or ACCESSIBLE<br>- minimum attendance is between 2 and the number of invitees<br>3. System saves the event with a new ID, status DRAFT, and every invitee set to PENDING |
| Alternative | For all of these, the organizer is told what's wrong and the event is not created:<br>2a. Title is empty or too long<br>2b. Fewer than 2 or more than 20 invitees<br>2c. An invitee ID doesn't exist<br>2d. Same student entered twice (A-4)<br>2e. Last day is before the first day, or the range is more than 7 days<br>2f. Length isn't 30-180 or isn't a multiple of 30 (e.g. 45)<br>2g. Feature doesn't exist<br>2h. Minimum attendance is less than 2 or more than the number of invitees |
| Postcondition | A DRAFT event is saved. No room is booked yet; a room only gets reserved when the event is confirmed (UC-11) |

### UC-08 Edit Event
| Edit Event | |
|---|---|
| Requirement | FR-02 |
| Primary Actor | Organizer |
| Goal | Change the details of an event that is still a draft |
| Precondition | The event exists and is a DRAFT |
| Trigger | Organizer chooses an event to edit |
| Main success | 1. Organizer enters the event ID<br>2. System shows the current details<br>3. Organizer changes any details (title, invitees, dates, length, features, minimum attendance)<br>4. System checks everything again with the Draft Event rules<br>5. System saves the changes and the ID stays the same. New invitees start as PENDING, and removed invitees' responses are deleted (A-5) |
| Alternative | 1a. Event not found. Organizer is told<br>1b. Event is SCHEDULED or CANCELLED. Organizer is told it can't be edited<br>4a. Something breaks a rule (e.g. removing invitees so there are fewer than the minimum attendance). Organizer is told and none of the changes are saved |
| Postcondition | Draft is updated with the same ID and is still a DRAFT |

### UC-09 Save and Load Data
| Save and Load Data | |
|---|---|
| Requirement | FR-03, NFR-05 |
| Primary Actor | Organizer |
| Goal | Keep all the data (students, rooms, availability, events) when the app closes and opens again |
| Precondition | None |
| Trigger | Organizer opens the app (load) or chooses Save (save) |
| Main success | Load:<br>1. System reads the JSON data file<br>2. System checks the file is valid<br>3. System loads everything with the same IDs as before<br>Save:<br>4. System writes all the data to the file<br>5. Organizer is told it saved |
| Alternative | 1a. There is no data file. App starts empty and offers to load the sample data (12 students, 6 rooms, 7 days of availability, 3 events)<br>1b. Organizer tries to load the sample data when the app isn't empty. Rejected<br>2a. File is corrupt (broken JSON, missing info, bad values). Organizer gets a clear error, the file is NOT overwritten, and the app closes (A-6)<br>4a. Saving fails. Organizer is told, and the old saved file is kept |
| Postcondition | After saving and restarting, all the data is the same with the same IDs |

### UC-10 Get Suggestions (P2)
| Get Suggestions | |
|---|---|
| Requirement | FR-04 |
| Primary Actor | Organizer |
| Goal | Get the top 5 room and time options for a draft event, with an explanation of who can come |
| Precondition | The event is a DRAFT |
| Trigger | Organizer asks for suggestions for an event |
| Main success | 1. Organizer enters the event ID<br>2. System tries every room with every half-hour start time in the date range that fits between 08:00 and 22:00<br>3. System throws out options where the room is too small for all invitees, is missing a feature, or already has a SCHEDULED event at that time<br>4. For each option left, System counts who is eligible: their free time covers the whole event and they haven't ACCEPTED another event at the same time<br>5. System throws out options where the eligible count is less than the minimum attendance<br>6. System sorts them: most eligible first, then earliest, then fewest empty seats, then lowest room ID<br>7. System shows the top 5 with the room, time, eligible count, who can and can't come, and why (e.g. "5 of 6 invitees are available, all room requirements are met") |
| Alternative | 1a. Event not found or not a draft. Organizer is told<br>5a. No options are left. System says so and shows how many options failed because of the room and how many because not enough people could come (room failures are counted first) |
| Postcondition | Nothing is changed and no room is reserved. Asking again gives the same list |

### UC-11 Confirm Event (P2)
| Confirm Event | |
|---|---|
| Requirement | FR-05 |
| Primary Actor | Organizer |
| Goal | Pick a suggestion and schedule the event |
| Precondition | Event is a DRAFT and the organizer has a list of suggestions |
| Trigger | Organizer picks a suggestion and confirms |
| Main success | 1. Organizer chooses a suggestion<br>2. System checks again that the room is still free, still fits, and enough people can still come<br>3. System sets the event to SCHEDULED with that room and time, which reserves the room<br>4. Responses stay PENDING (nobody is accepted automatically) |
| Alternative | 1a. Invalid choice (e.g. option 7 when only 5 were shown). Nothing changes<br>2a. The suggestion is out of date (the room was taken, or not enough people can come anymore). Organizer is told why and the event stays a DRAFT<br>2b. Event was cancelled. Cancelled events can't be scheduled |
| Postcondition | Event is SCHEDULED with one room and time. That room can't be booked by another event at the same time |

### UC-12 Cancel Event (P2)
| Cancel Event | |
|---|---|
| Requirement | FR-05 |
| Primary Actor | Organizer |
| Goal | Cancel an event and free up its room and people's time |
| Precondition | Event exists and is SCHEDULED or DRAFT (A-7) |
| Trigger | Organizer chooses to cancel an event |
| Main success | 1. Organizer enters the event ID<br>2. System shows the event and asks "Are you sure?"<br>3. Organizer says yes<br>4. System sets it to CANCELLED and frees the room and the invitees' time, but keeps the event and responses on record |
| Alternative | 1a. Event not found. Organizer is told<br>1b. Event is already cancelled. Organizer is told<br>3a. Organizer says no. Nothing changes |
| Postcondition | Event is CANCELLED and can never be scheduled again. The room and people are free at that time |

### UC-13 Record Invitee Responses (P2)
| Record Invitee Responses | |
|---|---|
| Requirement | FR-06 |
| Primary Actor | Organizer |
| Goal | Record if an invitee is coming (ACCEPTED), not coming (DECLINED) or hasn't answered (PENDING) |
| Precondition | Event is SCHEDULED (A-8) and the student is invited to it |
| Trigger | Organizer chooses to record a response |
| Main success | 1. Organizer enters the event and the student<br>2. System shows the current response<br>3. Organizer enters ACCEPTED, DECLINED or PENDING<br>4. If ACCEPTED, System checks the student is free for the whole event and hasn't accepted another event at the same time<br>5. System saves it (changing to DECLINED or PENDING frees up the student's time)<br>6. System shows all the responses and, separately, how many invitees are eligible |
| Alternative | 1a. Event not found, or it's a DRAFT or CANCELLED. Organizer is told<br>1b. Student isn't invited to this event. Organizer is told<br>3a. Response isn't one of the three options. Organizer is told the valid ones<br>4a. Student isn't free for the whole event. ACCEPTED is rejected<br>4b. Student already accepted another event at the same time. ACCEPTED is rejected and the other event is shown |
| Postcondition | Response is saved. An ACCEPTED student can't accept another event at the same time |

## Assumptions (still need to check with the TA)
| ID | Assumption |
|---|---|
| A-1 | Search isn't case sensitive and matches part of a name/email |
| A-2 | An empty search is rejected |
| A-3 | To change a free time you remove it and add a new one |
| A-4 | A student entered twice as an invitee is rejected, not just removed |
| A-5 | Removing an invitee from a draft deletes their response |
| A-6 | If the data file is corrupt, the app shows an error and closes without touching the file |
| A-7 | A draft can be cancelled too, not just scheduled events |
| A-8 | Responses can only be recorded once an event is scheduled |

## Questions for the TA (not asked yet)
1. Should search ignore case and match part of a word? What should an empty search do?
2. How should changing availability work: remove and re-add, or edit it directly?
3. If the same student is invited twice, should we reject it or keep one?
4. If the saved file is corrupt, should the app close or start empty?
5. Can a draft event be cancelled?
6. Can responses be recorded before an event is scheduled?
7. Can dates be in the past?
8. Should the app save after every change, or only when the organizer clicks Save?

**Already answered in the brief:** overlapping free times get merged; student IDs can't change; emails must be unique (not case sensitive); drafts don't hold a room; responses are PENDING/ACCEPTED/DECLINED; events are 30-180 minutes in 30-minute steps.
