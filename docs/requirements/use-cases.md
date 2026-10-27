# Use Cases

Actors:

- Organizer

Use cases:

- Student management: Create, View, Search, Edit
- View and filter rooms
- Enter student availability
- Event creation: Draft, Edit, Confirm, Cancel
- Record invitee responses
- Save and load data
- Get suggestions

## Use Case Diagram

![Use case diagram](../design/diagrams/usecase.png)

## Use Case Descriptions

| Create Student |                                                                                                                                                                                                                          |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Primary Actor  | Organizer                                                                                                                                                                                                                |
| Goal           | Add a new student to the system                                                                                                                                                                                          |
| Precondition   | The app is open and the data is loaded                                                                                                                                                                                   |
| Trigger        | Organizer requests to create a new student                                                                                                                                                                               |
| Main success   | 1. Organizer requests to add a new student<br>2. Organizer inputs name and email<br>3. System checks the name (1-100 characters) and the email (one @, no spaces)<br>4. System gives the student a new ID and saves them |
| Alternative    | 3a Name or email is invalid. Organizer is told and the student is not created<br>3b Email is already used by another student (not case sensitive). Student is not created                                                |
| Postcondition  | Student is saved and can be invited to events                                                                                                                                                                            |

| View Student  |                                                                                                    |
| ------------- | -------------------------------------------------------------------------------------------------- |
| Primary Actor | Organizer                                                                                          |
| Goal          | View a student's information                                                                       |
| Precondition  | Student exists in the system                                                                       |
| Trigger       | Organizer requests student data                                                                    |
| Main success  | 1. Organizer enters the student's ID<br>2. System shows the student's name, email and availability |
| Alternative   | 1a Student does not exist. Organizer is told                                                       |
| Postcondition | Student data is shown and nothing is changed                                                       |

| Search Students |                                                                                           |
| --------------- | ----------------------------------------------------------------------------------------- |
| Primary Actor   | Organizer                                                                                 |
| Goal            | Find students by part of their name or email                                              |
| Precondition    | Data is loaded                                                                            |
| Trigger         | Organizer requests to search for a student                                                |
| Main success    | 1. Organizer types part of a name or email<br>2. System shows all the students that match |
| Alternative     | 2a No students match. Organizer is told                                                   |
| Postcondition   | Matching students are shown and nothing is changed                                        |

| Edit Student  |                                                                                                                                                                                      |
| ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Primary Actor | Organizer                                                                                                                                                                            |
| Goal          | Change a student's name or email (the ID can't be changed)                                                                                                                           |
| Precondition  | Student exists in the system                                                                                                                                                         |
| Trigger       | Organizer requests to change student information                                                                                                                                     |
| Main success  | 1. Organizer selects the student<br>2. Organizer enters a new name and/or email<br>3. System checks them the same way as Create Student<br>4. Old data is replaced with the new data |
| Alternative   | 1a Student is not found. Organizer is told<br>3a New name or email is invalid, or the email is already used. Nothing is changed                                                      |
| Postcondition | Student's name or email is changed and the ID stays the same                                                                                                                         |

| View and Filter Rooms |                                                                                                                                                                                                       |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor         | Organizer                                                                                                                                                                                             |
| Goal                  | Find rooms that fit an event                                                                                                                                                                          |
| Precondition          | Rooms are loaded from the seed file                                                                                                                                                                   |
| Trigger               | Organizer requests to see the rooms                                                                                                                                                                   |
| Main success          | 1. System shows all rooms with their capacity and features<br>2. Organizer enters a minimum capacity and/or features (whiteboard, projector, accessible)<br>3. System shows only the rooms that match |
| Alternative           | 2a Capacity or feature is invalid. Organizer is told<br>3a No rooms match. Organizer is told                                                                                                          |
| Postcondition         | Matching rooms are shown and nothing is changed                                                                                                                                                       |

| Enter Student Availability |                                                                                                                                                                                                                                                                                    |
| -------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor              | Organizer                                                                                                                                                                                                                                                                          |
| Goal                       | Store the times a student is free                                                                                                                                                                                                                                                  |
| Precondition               | Student entry already exists in the system                                                                                                                                                                                                                                         |
| Trigger                    | Organizer receives times when the student is available                                                                                                                                                                                                                             |
| Main success               | 1. Organizer selects the student<br>2. Organizer inputs a date, start time and end time<br>3. System checks the times are on the hour or half hour, start is before end, and it's between 08:00 and 22:00<br>4. System saves it and merges it with any time it overlaps or touches |
| Alternative                | 1a Student does not exist. Organizer is told<br>3a Time is invalid. Organizer is told and nothing is saved                                                                                                                                                                         |
| Postcondition              | New availability is saved for the student for planning events                                                                                                                                                                                                                      |

| Draft Event   |                                                                                                                                                                                                                                                                   |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor | Organizer                                                                                                                                                                                                                                                         |
| Goal          | Create a draft for an event without picking a room or time yet                                                                                                                                                                                                    |
| Precondition  | Invited students are in the system                                                                                                                                                                                                                                |
| Trigger       | Organizer requests to create a new event                                                                                                                                                                                                                          |
| Main success  | 1. Organizer enters the event title, invited students, date range, length, room features and the minimum number of people that must be able to attend<br>2. System checks the details are valid<br>3. Draft is saved and every invitee is set to PENDING          |
| Alternative   | 2a Something is invalid (e.g. fewer than 2 invitees, a student doesn't exist, the date range is longer than 7 days, the length isn't 30-180 minutes, or the minimum attendance is more than the number of invitees). Organizer is told and the draft is not saved |
| Postcondition | Draft is saved. No room is booked until the event is confirmed                                                                                                                                                                                                    |

| Edit Event    |                                                                                                                                                                                                                            |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor | Organizer                                                                                                                                                                                                                  |
| Goal          | Change the details of a drafted event                                                                                                                                                                                      |
| Precondition  | Event is still a draft                                                                                                                                                                                                     |
| Trigger       | Organizer selects an event to alter                                                                                                                                                                                        |
| Main success  | 1. Organizer chooses the event they want to edit<br>2. Organizer enters new details (e.g. new invitees, new dates, new room features)<br>3. System checks the details the same way as Draft Event<br>4. New draft is saved |
| Alternative   | 1a Event is not found. Organizer is told to select a new one<br>1b Event is already scheduled or cancelled. It can't be edited<br>3a New details are invalid. Nothing is changed                                           |
| Postcondition | Event draft is updated with the new details                                                                                                                                                                                |

| Save and Load Data |                                                                                                                                                                                                                                  |
| ------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor      | Organizer                                                                                                                                                                                                                        |
| Goal               | Keep all the data when the app is closed and opened again                                                                                                                                                                        |
| Precondition       | None                                                                                                                                                                                                                             |
| Trigger            | Organizer opens the app or chooses Save                                                                                                                                                                                          |
| Main success       | 1. When the app opens, System loads the saved JSON file<br>2. Organizer makes changes<br>3. Organizer chooses Save and System writes all the data to the file                                                                    |
| Alternative        | 1a There is no saved file. App starts empty and offers to load the sample data<br>1b The file is corrupt. Organizer gets an error and the file is not overwritten<br>3a Saving fails. Organizer is told and the old file is kept |
| Postcondition      | Data is the same after restarting, with the same IDs                                                                                                                                                                             |

| Get Suggestions |                                                                                                                                                                                                                                                                                                                                 |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor   | Organizer                                                                                                                                                                                                                                                                                                                       |
| Goal            | Get the best room and time options for a draft event                                                                                                                                                                                                                                                                            |
| Precondition    | Event is a draft                                                                                                                                                                                                                                                                                                                |
| Trigger         | Organizer requests suggestions for an event                                                                                                                                                                                                                                                                                     |
| Main success    | 1. Organizer selects the event<br>2. System checks every room and time in the date range<br>3. System skips rooms that are too small, missing a feature or already booked<br>4. System shows the top 5 options and explains who can and can't attend (e.g. "Five of six invitees are available, all room requirements are met") |
| Alternative     | 4a No options work. System says why (room problems or not enough people can attend)                                                                                                                                                                                                                                             |
| Postcondition   | Suggestions are shown. Nothing is booked yet                                                                                                                                                                                                                                                                                    |

| Confirm Event |                                                                                                                                                                    |
| ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Primary Actor | Organizer                                                                                                                                                          |
| Goal          | Book the selected room and time for an event                                                                                                                       |
| Precondition  | An event draft exists and the organizer has picked a suggestion                                                                                                    |
| Trigger       | Organizer confirms a suggestion                                                                                                                                    |
| Main success  | 1. Organizer picks a suggestion<br>2. System checks the room is still free and enough people can still come<br>3. Event is set to SCHEDULED and the room is booked |
| Alternative   | 2a The room is taken now or not enough people can come. Organizer is told and nothing changes<br>2b Event was cancelled. It can't be scheduled                     |
| Postcondition | Event is scheduled and the room is booked                                                                                                                          |

| Cancel Event  |                                                                                                                                                                                  |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor | Organizer                                                                                                                                                                        |
| Goal          | Cancel the booking for a room at a certain time                                                                                                                                  |
| Precondition  | Event exists and is not already cancelled                                                                                                                                        |
| Trigger       | Organizer requests to cancel an event                                                                                                                                            |
| Main success  | 1. Organizer selects the event<br>2. System asks the organizer to confirm<br>3. Organizer confirms<br>4. Event is set to CANCELLED and the room and the students' time are freed |
| Alternative   | 1a Event is not found. Organizer is told<br>3a Organizer says no. Nothing changes                                                                                                |
| Postcondition | Event is cancelled but its info and responses are kept                                                                                                                           |

| Record Invitee Responses |                                                                                                                                                                                                                                                                      |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Primary Actor            | Organizer                                                                                                                                                                                                                                                            |
| Goal                     | Update which students are coming to an event                                                                                                                                                                                                                         |
| Precondition             | Event is scheduled and the student is an invitee                                                                                                                                                                                                                     |
| Trigger                  | Organizer receives a response from an invitee                                                                                                                                                                                                                        |
| Main success             | 1. Organizer selects the event and the invitee<br>2. Organizer enters ACCEPTED, DECLINED or PENDING<br>3. System saves the new response                                                                                                                              |
| Alternative              | 1a Event does not exist. Organizer is told to select a new one<br>1b Student is not an invitee. Organizer is told to select a valid invitee<br>2a ACCEPTED, but the student isn't free or already accepted another event at the same time. The response is not saved |
| Postcondition            | Invitee response is updated                                                                                                                                                                                                                                          |

## Assumptions (need to check with the TA)

- Search is not case sensitive
- Responses can only be recorded once the event is scheduled
- To change availability, the organizer removes a time and adds a new one
- If the saved file is corrupt, the app shows an error and closes
