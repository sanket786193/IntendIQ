# State management

TanStack Query caches server state for the active session. The project list includes user identity. Resource keys include project and, where relevant, filters, record IDs and pages. The shared client clears on login, logout and session loss. Most resource keys depend on that cache reset for user isolation. Project changes remount the workspace. Log queries consume abort signals and debounce text input. Some older queries finish under their original cache key after navigation.

The shell opens one authenticated fetch stream per active project. A bounded event ID set suppresses duplicates. Reconnection invalidates scoped queries. Events invalidate incident, knowledge, dashboard, analysis and notification reads. Live logs poll the first cursor page every five seconds on demand. Notifications also poll to recover missed changes. Local storage retains preferences and project selection. No service key is persisted.
