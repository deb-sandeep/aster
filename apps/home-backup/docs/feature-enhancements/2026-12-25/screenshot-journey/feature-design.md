# Screenshots: the journey

> Format: see [Feature enhancements README](../../README.md)

**Status:** deployed, version 1.3.0. [Decisions to review](decisions.md)

The screenshots show a study dashboard, one every 5 minutes. Together they are the story of many months of work. The pages now tell that story, for the
student and the family, instead of listing files.

## Pages

| Address | Page |
|---|---|
| `/screenshots` | **The journey**: a film with the last image of each day and the growing total of hours. Below it a square for each day, milestones, topics, then and now, and the months |
| `/screenshots?from=&to=` | The same film for a part of the time, such as a streak |
| `/screenshots/{month}` | The calendar, with the last image, the hours and the subjects of each day |
| `/screenshots/day/{date}` | The day as a film, with a timeline to jump to an hour or a session |
| `/screenshots/topic/{id}` | All sessions of one topic as a film |
| `/screenshots/archive` | The backup itself: totals, months and runs |

The page of a week is gone. Its addresses lead to the month.

## The film player

`film-player` plays any list of images, so a new kind of film only needs a new list. The caption is put inside the element by the page.

- It draws on a canvas, fetches the next images ahead, and waits for a late one instead of leaving it out. A broken one is passed over.
- 0.5 to 24 images a second. Up to 8, one image fades or slides into the next.
- Keys: space bar, left and right for single images, up and down for the speed, `f` for the whole screen. There, the controls disappear and the screen
  stays on, for a spare display.
- It doesn't start by itself if the system asks for reduced motion.

## Study sessions

The job `study-sessions` reads the sessions and their topics each hour from the original database, with the login of the database backup, into the table
`study_session`. It changes nothing there. An empty answer is a failure and leaves the table as it is.

An image belongs to a session if it was taken while it ran. In the film of a day, the next one within 6 minutes belongs to it too, as it often is the
dashboard with the result. The film of a topic leaves that one out, and any within 2 seconds of the start or end, so that it shows sessions only. All times are on the wall clock, as in
the names of the images.

| Endpoint | Gives |
|---|---|
| `GET /Study` | Days with hours by subject and the last image, topics, milestones |
| `GET /Study/Day/{date}` | Image times and sessions of a day, and the days before and after |
| `GET /Study/Topic/{id}` | A topic with its sessions and their images |

All need the role `historian`. Without sessions, the films, calendar and archive still work, and what needs hours isn't shown.

## Ideas for later

- Small images, if the pages turn out to be slow
- A film to download
- Comments on a day
