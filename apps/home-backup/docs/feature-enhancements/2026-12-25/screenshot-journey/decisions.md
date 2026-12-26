# Screenshots, the journey: decisions to review

> Format: see [Feature enhancements README](../../README.md)

**Status:** waiting for review

| # | Decision | Why |
|---|---|---|
| 1 | The journey is the first page. The former one is under **Archive** | The story comes first, and the backup is still one click away |
| 2 | The tone encourages: hours, streaks and what comes next. Missed targets aren't pointed out | It should motivate |
| 3 | A streak is a row of days with at least one session. The current one still counts if today has none yet | A day isn't lost before it is over |
| 4 | The film of a day leaves out the breaks at first. A button brings them back | Little changes between sessions |
| 5 | Images fade into each other. Sliding from left to right can be chosen in the player | On a fade, the bars seem to grow |
| 6 | Only original images, nothing made smaller | Confirmed: the home network is fast. To be discussed if there are lags |
| 7 | The sessions are copied hourly from the original database, not from a restore point | Today's sessions show up today |
| 8 | Sessions that disappear at the source also disappear here | It is a copy, not a backup. That one is in the restore points |
| 9 | Everybody with a login saw the pages. Since 1.3.0, the role `historian` is needed, which shows them and their archive only | Asked for |
| 10 | On the journey, the player is only as large as the heatmap below it allows, so that both are on the screen together. `f` still fills the screen | Asked for. The mark on the heatmap moves with the film |
| 11 | The film of a topic has no dashboards. They are recognised by their time, not by looking at the picture | Asked for. In the whole archive, this leaves about 5 among 39,800 images |
| 12 | The topics are in three columns: Physics, Chemistry and Maths. Other subjects follow in a second row. Eight topics of each are shown at first | Asked for. All 52 at once would push the rest of the page far down |
| 13 | Each part of the caption has a fixed place, and text that is too long is cut off. A small player always has two lines | Asked for. Text that wrapped moved everything below it while a film was playing |
| 14 | A paused film stays paused: after a reload, in every other film and on the user's other devices, until play is pressed. Stepping through single images pauses too | Asked for. Kept in the client data store, as the contract recommends |
