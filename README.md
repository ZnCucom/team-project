# Lo-Fi Companion

[English](README.md) | [中文](README.zh-CN.md)

## Project Description

Lo-Fi Companion is a Java Swing desktop application for studying or working. The first version will bring task management, a focus timer, a static on-screen companion, local WAV music, and weather-based scenery into a single window.

## Core User Stories

### 1. Task Management

**Owner — Baoer Yuan**

As a student, I want to manage my to-do list so I can plan my work and track what I have finished.

I can add, edit, and delete tasks, mark them complete, and mark them incomplete again. The application will save my tasks and their completion status and restore them when I reopen it. I decide when a task is complete, even if the focus timer has ended.

### 2. Focus Timer

**Owner — Baoer Yuan**

As a student, I want to time my focus sessions and review the sessions I have completed so I can track my study time.

I can set a duration and start, pause, resume, or reset the timer. The application will record completed focus sessions and restore those records when I reopen it. Linking the timer to a specific task and restoring an unfinished countdown are outside the first-version scope.

### 3. Static Companion

**Owner — Yizhen He**

As a student, I want to interact with Luna and see my companion progress as I complete focus sessions.

- The application will show a static character named Luna. I can set and change my own name as a local single-user preference. The application will reject an empty or whitespace-only user name and restore a saved user name when reopened.
- The interaction button will show a locally stored, prewritten line, using my name when available and a generic line otherwise. The application will display my companion progress and unlock more prewritten lines when I reach the required thresholds. Thresholds, stage names, and line content are still to be decided.
- Each valid completed focus session will add one point to companion progress and show an encouraging message. A session can earn credit only once, including after the application reopens. Reloading past sessions, clicking the interaction button, completing a task, or pausing, resuming, cancelling, or resetting a session will never add a point.
- The application will save and restore my name and companion progress.

### 4. Local WAV Music Player

**Owner — Junwei Xu**

As a student, I want to play built-in music and add compatible local WAV files to a single playlist so I can choose what to listen to while studying.

The first version will let me select a track, play it, pause it, and resume it. It will save and restore imported file paths and the selected track. Imported tracks will stay in their original locations. The application will show an error when a file is missing, unsupported, or cannot be played.

**Current prototype.** The standalone music demo loads one built-in WAV track and accepts compatible local WAV files in the same playlist. It supports selecting tracks, playback, pausing, resuming, and moving to the previous or next track. It saves and restores imported file paths and the selected track, and displays basic errors for failed imports and playback. Integrating the player into the main application window is still planned.

### 5. Weather-Based Scenery

**Owner — [Member D]**

As a student, I want to select a city, see its current weather, and have the room background reflect the conditions.

The application will fetch and display the city's current weather and map it to a background, such as sunny, cloudy, rainy, or snowy. The backgrounds may use static images. The application will save and restore the selected city. If the city is invalid or the query fails, it will show a message and use the default background so I can keep using the application.

## Feature Ownership

Each member is responsible for their module's user interface, application logic, and tests. The team will design, review, and integrate the shared main window together.

| Team Member | Area | Responsibilities |
| --- | --- | --- |
| [Member A] | Task Management and Focus Timer | Task editing and completion, timer controls, completed-session tracking, and notifying the companion module when a session completes |
| Yizhen He | Static Companion | Luna’s image, local user name, interaction, prewritten lines, companion progress, and responses to completed focus sessions |
| Junwei Xu | Local WAV Music Player | Built-in and imported tracks, unified playlist, playback controls, persistence, and error handling |
| [Member D] | Weather-Based Scenery | City selection, weather retrieval and display, background mapping, persistence, and fallback handling |

## Feature Integration

- The focus module determines whether a session has completed and notifies the companion module. The companion module awards progress once per valid completed session and displays the encouragement.
- The weather module owns the room background and updates it based on the selected city's weather.
- Music can keep playing while the user works with the other features.

## Data Persistence

Each module will use an appropriate local file format to save and restore its data when the application reopens.

- Tasks and their completion status, plus completed focus-session records.
- The user's name and companion progress. Restoring completed-session records will not award progress again.
- Imported WAV file paths and the selected track.
- The selected city.

Credentials and other secrets will be kept out of the repository.

## Technical Plan

- The team will build the interface in Java Swing and follow Clean Architecture and SOLID principles. Interfaces will keep application logic separate from playback, weather services, and local storage.
- The weather service will satisfy the project's external API requirement. The provider is still to be decided. Java Sound is a local playback API and does not count as an external service API.
- Each member will test their module. The team will test interactions between modules and review changes through pull requests.

## Initial Scope

The first version will support a single user in one Swing window with a to-do list, a focus timer and completed-session history, one static companion with companion progress and prewritten lines, a local WAV player, current weather and weather-based backgrounds, and local data persistence.

## Features Outside the Initial Scope

- Companion animation, walking, dragging, desktop overlays, feeding, outfit changes, a shop, complex storylines, and AI-generated dialogue.
- Linking the timer to a specific task and restoring unfinished countdowns.
- Spotify and other streaming services, automatic track advance, and shuffle.
- Animated weather backgrounds, multiplayer, user accounts, cloud sync, and multiple companions.
