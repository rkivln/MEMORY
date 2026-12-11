# MindVault Desktop

MindVault is a private, local-first knowledge environment for Windows. This repository begins the desktop client of a broader Android-compatible ecosystem.

## Current implementation

- Kotlin Multiplatform + Compose Desktop project configuration
- Windows EXE packaging configuration with bundled runtime support through `jpackage`
- Premium three-panel desktop navigation shell
- Collapsible navigation sidebar and resizable content panel
- Functional light/dark themes and keyboard-focusable controls
- Quick Capture with local persistence
- Design tokens and reusable composables
- SQLite local database with versioned schema, transactions, FTS5 search, tags, collections, favorites, trash, change log and backup
- Persistent note editor with debounced autosave

## Run locally

Install JDK 17+ and run `gradlew.bat :composeApp:run` from the project root. Data is stored under `%LOCALAPPDATA%\MindVault`.

## Planned milestones

Milestone 2 adds the local SQLDelight knowledge library, notes persistence, collections, tags, and autosave. Later milestones add archive/import/search, graph/journal/device management, sync/security/backup, then packaging and accessibility/performance hardening.
