# Lo-Fi Companion

[English](README.md) | [中文](README.zh-CN.md)

Lo-Fi Companion is a single-user Java Swing study room built by the CSC207 team: Baoer Yuan, Yizhen He, Junwei Xu, and Zhe Qian. The shared window combines a focus HUD and session history, Luna, a local WAV dock, and city-based weather scenery. Tasks are available from the shared-window Tasks button, with local persistence; a separate task demo still works with its own file. See the [weather PR's engineering review and CA mapping](docs/csc207-review.md) for the historical project review.

## User stories and ownership

| Story | User story | Owner | MVP use cases |
| --- | --- | --- | --- |
| T | As a student, I want to manage my to-do list, so that I can plan work and see what remains. | Baoer Yuan | T1 |
| F | As a student, I want to time a study session and review completed sessions, so that I can track my focus time. | Baoer Yuan | F1, F2 |
| L | As a student, I want to interact with Luna and see progress from completed focus sessions, so that I feel encouraged while studying. | Yizhen He | L1, L2, L3 |
| M | As a student, I want to choose built-in or local WAV music, so that I can listen while studying. | Junwei Xu | M1, M2 |
| W | As a student, I want to see current weather for a chosen city and have the room reflect it, so that the study space feels connected to that place. | Zhe Qian | W1, W2 |

The owners above identify team responsibilities, not PR approval or completed course credit. Shared-window and cross-module changes are reviewed together.

## MVP use cases

### T1 — Maintain tasks (Baoer Yuan)

- **Primary actor:** Student.
- **Preconditions:** Open Tasks in `app.LoFiCompanionApp` or the standalone `app.TaskDemo`.
- **Trigger:** The student adds a title or uses an existing row's Edit, Delete or completion checkbox.
- **Main success scenario:**
  1. The student chooses an action and enters a title when needed.
  2. The service creates, renames, removes, marks or unmarks the task and saves the new list.
  3. The task list shows the new state.
- **Extensions:** 1a. Cancel Edit: keep the previous title. 2a. A blank title or a failed write is reported; the previous task list is kept. If the saved file cannot be read at startup, the shared app shows a warning and allows a temporary list without replacing the file.
- **Success outcome:** The updated task list (IDs, titles and completion states) is restored after reopening in normal storage mode. A timer completion does not complete a task.

### F1 — Complete a focus session (Baoer Yuan)

- **Primary actor:** Student.
- **Preconditions:** The focus HUD is available and the timer is ready or reset.
- **Trigger:** The student selects Start.
- **Main success scenario:**
  1. The student uses the default duration or sets one.
  2. The interface displays remaining time using elapsed monotonic time, not the number of callbacks.
  3. At zero, the service records the session and saves the history.
  4. The timer displays completion and signals Luna about the saved session (L3).
- **Extensions:** 1a. A duration outside 1–1440 minutes is rejected; duration changes require a timer that is neither running nor paused. 2a. Pause and resume keep the remaining time; Reset stops the countdown without recording it. 3a. If saving fails, the completed session stays pending and is not in history or sent to Luna. Select Retry save to persist that same session.
- **Success outcome:** One completed-session record exists in the saved history. An unfinished countdown is not restored on restart.

### F2 — Review completed sessions (Baoer Yuan)

- **Primary actor:** Student.
- **Preconditions:** The focus HUD is available and history has been loaded.
- **Trigger:** The student selects Sessions.
- **Main success scenario:**
  1. Open the history panel.
  2. Read completed timestamps and durations, newest first.
- **Extensions:** 2a. If history is empty, show that no sessions are completed; opening history does not grant a reward.
- **Success outcome:** The student sees the current completed-session history, including records reloaded on startup.

### L1 — Set a local display name (Yizhen He)

- **Primary actor:** Student.
- **Preconditions:** The Luna panel is open.
- **Trigger:** The student opens the name control and submits a name.
- **Main success scenario:**
  1. Enter a display name.
  2. The service validates and saves a new companion snapshot.
  3. The panel shows the name and restores it on a later launch.
- **Extensions:** 2a. Blank input or a save failure leaves the previous name intact and shows feedback.
- **Success outcome:** The user's display name is saved; the character's own name remains Luna.

### L2 — Interact with Luna (Yizhen He)

- **Primary actor:** Student.
- **Preconditions:** Luna and its current progress are visible; a display name is optional.
- **Trigger:** The student clicks Luna or focuses Luna and presses Space.
- **Main success scenario:**
  1. Read the current companion stage.
  2. Select an unlocked line.
  3. Display it, personalizing applicable lines when a name exists.
- **Extensions:** 2a. Without a name, use a generic line. 3a. Interaction does not alter progress or the saved session IDs.
- **Success outcome:** The student sees an eligible line, with the companion state unchanged.

### L3 — Reward a completed focus session (Yizhen He, with F1 integration)

- **Primary actor:** Student; the focus timer sends the trigger.
- **Preconditions:** The timer has successfully saved a new completed session.
- **Trigger:** The completion listener delivers its session ID.
- **Main success scenario:**
  1. Check whether the ID was already processed.
  2. Save the new ID and incremented point together.
  3. Show progress and encouragement.
- **Extensions:** 1a. A repeated ID adds no point, including after restart. 2a. On Luna save failure, keep the previous companion state. Use Retry rewards or reopen to recover an uncredited eligible session. Viewing history or completing a task never triggers a reward.
- **Success outcome:** The new saved ID earns one point. Saved eligible IDs can be recovered after a failure; previously processed IDs and legacy history are not rewarded again. The two files are not a single transaction.

### M1 — Import and select a local track (Junwei Xu)

- **Primary actor:** Student.
- **Preconditions:** The shared music dock or standalone music demo is available.
- **Trigger:** The student opens the playlist and selects a track or chooses a WAV file.
- **Main success scenario:**
  1. Choose an existing track or a compatible local WAV.
  2. Add it if it is a new import and update the selected track.
  3. Save the selection and imported paths and display the playlist.
- **Extensions:** 1a. Cancel the file picker: change nothing. 2a. An unreadable or unsupported import shows an error and adds no track. 3a. When restoring, missing files are reported; their saved paths are retained. A save warning remains visible separately from playback status; temporary in-memory selections can still change.
- **Success outcome:** The selected track and valid imports can be restored on restart, without moving or copying imported files.

### M2 — Control local playback (Junwei Xu)

- **Primary actor:** Student.
- **Preconditions:** A playable track and a supported audio device are available.
- **Trigger:** The student selects Play/Pause, Prev, Next or changes the volume.
- **Main success scenario:**
  1. Use a playback control.
  2. The player starts, pauses, resumes or plays the selected adjacent track; the dock applies volume through its audio control.
  3. The dock displays the current playback state.
- **Extensions:** 2a. At a playlist edge, navigation leaves the selection unchanged. 2b. A playback error is shown; a device without volume control disables the slider. Volume is not saved after restart.
- **Success outcome:** The requested supported playback action is reflected in the dock. There is no automatic advance, shuffle or streaming. Audio is loaded on a worker; an unavailable audio device disables only music.

### W1 — Choose a city and apply its weather (Zhe Qian)

- **Primary actor:** Student.
- **Preconditions:** The shared Swing room is open; a network is needed for a successful lookup.
- **Trigger:** Open Settings, enter a city and press Enter or Find City.
- **Main success scenario:**
  1. Search for a city.
  2. Choose a result by its place/region/country label and select Use City.
  3. Fetch current conditions for that result's coordinates.
  4. Save the city and update the weather text and room background.
- **Extensions:** 1a. Blank/too-short input or no match shows a helpful status and uses the default room; the previous saved city is not overwritten. 2a. Leaving the candidates unconfirmed does not change the room or saved city. 3a. A network/service failure shows status and uses the default room without saving. 4a. If saving fails, show status and use the default room. 4b. An unrecognized weather code displays “Unknown conditions” and uses the default background.
- **Success outcome:** The confirmed city is saved separately, the text identifies the current conditions, and a supported condition changes the scene. Other controls are not blocked while weather work is running.

### W2 — Restore the saved city's weather (Zhe Qian)

- **Primary actor:** Student, opening the shared application.
- **Preconditions:** The study-room window has been assembled.
- **Trigger:** The study room starts.
- **Main success scenario:**
  1. Load the saved city coordinates.
  2. Fetch fresh conditions for those coordinates.
  3. Restore the city text and corresponding background without rewriting the selected city.
- **Extensions:** 1a. No city saved: keep the default room and prompt for a city. 1b. Unreadable preferences: show a message and use the default; do not overwrite automatically. 2a. Offline or service error: use the default with a message; keep the saved city for a later retry.
- **Success outcome:** A previously saved city is restored and refreshed rather than presenting a stale observation.

## Domain entities

| Entity | Instance fields | Relevant methods and rules |
| --- | --- | --- |
| `Task` | `id: String`, `title: String`, `completed: boolean` | `setTitle(String)` rejects blank input; `setCompleted(boolean)`, `getTitle()`, `isCompleted()`. |
| `FocusSession` | `id: String`, `durationSeconds: int`, `completedAt: LocalDateTime` | Constructors create or reconstitute a record; `getId()`, `getDurationSeconds()`, `getCompletedAt()`. |
| `Companion` | `userName: String`, `progress: int`, `processedIds: Set<String>` | `initial()`; `withUserName(String)` and `completed(String)` return snapshots; repeated IDs do not increment progress. |
| `WeatherCity` | `name, region, country: String`, `latitude, longitude: double` | Constructor validates a nonblank name and finite coordinates in geographic bounds; `getName()`, `getRegion()`, `getCountry()`, `getLatitude()`, `getLongitude()`. |
| `WeatherReading` | `condition: Condition`, `celsius: double` | Constructor rejects non-finite temperatures; `getCondition()`, `getCelsius()`. |

## External APIs and local data

| Documented API | Purpose | Actual-call evidence |
| --- | --- | --- |
| [Open-Meteo Geocoding](https://open-meteo.com/en/docs/geocoding-api) | Get candidate names, regions and coordinates from a city query. | Verified with the production adapter: Toronto, Ontario returned usable coordinates ([evidence](docs/csc207-review.md#d-verification)). |
| [Open-Meteo Current Weather](https://open-meteo.com/en/docs) | Request `weather_code` and `temperature_2m` for the selected coordinates. | Verified with the production adapter: current fields were returned and refreshed after city restoration ([evidence](docs/csc207-review.md#d-verification)). |

No API key is needed for this project's non-commercial use of the [free endpoints](https://open-meteo.com/en/terms). Weather data: [Open-Meteo](https://open-meteo.com/) ([licence](https://open-meteo.com/en/licence)); place data: [GeoNames](https://www.geonames.org/). Weather codes are grouped for the scene and temperatures rounded for display. Java Sound is local playback, not the project's external API.

| Shared-window data | Default location |
| --- | --- |
| Tasks (ID, title and completion) | `~/.lofi-companion/tasks.json` |
| Completed focus history | `~/.lofi-companion/focus_sessions.txt` |
| Luna display name, progress and processed session IDs | `~/.lofi-companion/companion.properties` |
| Playlist import paths and selection | `~/.lofi-playlist.txt` |
| Last successfully selected city and its coordinates (not forecast data) | `~/.lofi-companion/weather-city.properties` |

## Build and run

On first use, enter your display name and search for a city. Select a matching result and choose **Enter study room** to save both, or choose **Set city later** to save your name and continue without changing the saved city. Settings provides name and city changes after setup. Saved names and city preferences are restored on later launches. Weather is fetched again asynchronously; failures are shown and use the cloudy room.

The room backgrounds and Luna artwork were supplied by the team and created with AI assistance. The skyline is decorative and does not identify the selected city. See [asset details](docs/art-assets.md).

On macOS or Linux, start the shared window with Java 11 and the runtime dependency classpath:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 11)
sh ./mvnw -B -ntp package -DskipTests dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/runtime-classpath.txt
"$JAVA_HOME/bin/java" -cp "target/classes:$(cat target/runtime-classpath.txt)" app.LoFiCompanionApp
```


- Production code and tests use **Java 11**. The official Maven Wrapper pins Maven 3.9.16 and verifies its distribution. In IntelliJ, import `pom.xml` and run `app.LoFiCompanionApp`; the `Tasks` button opens the shared save, while `app.TaskDemo` uses `~/.lofi-companion/tasks-demo.json`.
- On Windows run `.\mvnw.cmd -B -ntp -Djava.awt.headless=true verify checkstyle:check`. On macOS/Linux run `sh ./mvnw -B -ntp -Djava.awt.headless=true verify checkstyle:check`. This packages the project, runs the regular tests, and checks all Java source and test files. The PR workflow runs this headless command using Java 11.
- For the opt-in desktop and live checks, run `.\mvnw.cmd -B -ntp "-Djava.awt.headless=false" "-Dtest=StudyRoomHardeningIT,WeatherStudyRoomIT,OpenMeteoWeatherIT" test` on Windows, or use `sh ./mvnw` in place of `.\mvnw.cmd` on macOS/Linux. The weather tests contact the live API; the hardening test uses a simulated audio-device failure and disposable files.
- In the shared room, add, edit and complete a task, then reopen. A store that cannot be read is reported and left untouched; tasks and focus run temporarily in memory, while Luna remains available for dialogue without writing to its saved file. If the audio device is unavailable, the music dock still offers online song search but cannot play WAV files.
- Focus history accepts the legacy three-column format. Newly saved eligible records include a fourth `reward` marker; the current app reads both. An older binary may not recognize marked rows. Before using an older binary, make a copy of this history file.
- The bundled WAV keeps the original track length but uses a smaller mono WAV. The small decoding fixture is under test resources, not packaged for users.


### Online song search and preview

1. Open **Playlist → iTunes Search**, enter a song or artist name, and press **Enter** or **Search**.
2. Select a song and click **Play** to hear the available excerpt in the room. Click **Stop** to end it.
   The read-only bar shows elapsed and total preview time. Selecting another song, switching tabs, or closing
   the picker stops playback. Replay waits for the previous audio output to close.
3. Some results have no preview; the play button is disabled for those tracks. The iTunes Store link in the source credit is an
   optional link, not required for playback. **Local WAV** still plays local files and pauses when a preview starts.

**API to playback:** `ITunesCatalog` sends a keyless search to the [iTunes Search API](https://performance-partners.apple.com/search-api)
for the Canadian storefront. It reads `trackName`, `artistName`, `trackViewUrl`, and the optional `previewUrl`
from the results. `CatalogSearchPanel` starts a worker only when the user clicks Play.
`AacPreviewPlayer` reads the HTTPS stream and uses [JAAD](https://central.sonatype.com/artifact/de.sfuhrm/jaad/0.8.7)
to decode the AAC frames to PCM for Java Sound. Clips are not saved, cached, repeated, or added to the WAV playlist.
They are promotional excerpts, not full songs or focus background music.

Local and fixture-based tests run by default. For the opt-in live search and decode check, run
`.\mvnw.cmd -B -ntp "-Dtest=ITunesCatalogIT,ITunesPreviewIT" test` on Windows (or use `sh ./mvnw` on macOS/Linux).
The live audio test decodes to a silent test output; it does not use the speakers.

## Scope and limits

The MVP is one user, local WAV, one static companion, focus and history, tasks, and current city weather. Luna artwork, dialogue and stage thresholds can be revisited by the owner. Out of scope: full-song streaming, shuffle/automatic advance, task-linked or unfinished focus runs, animated backgrounds, forecasts in the UI, accounts, cloud sync and multi-user play.
