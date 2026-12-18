# StarNote Quick Search

Free local-only Android accessibility companion for StarNote.

- Draggable floating Search button while StarNote is open.
- Attempts to read selected text from accessibility selection ranges.
- If unavailable, attempts the visible Copy menu action and reads clipboard through a short foreground activity (Android 10+ limits background clipboard reads).
- Attempts to find StarNote's overview and search controls by accessibility labels.
- Deliberately stops with a clear error rather than blind coordinate taps if StarNote exposes no accessible controls.
- No Internet permission, analytics, server, paid SDK, or subscription.

## Important validation boundary
StarNote's PDF reader and selection menu may be custom-rendered and not expose text/controls to Accessibility. End-to-end operation is not verified until installed and tested on the target tablet.

## Build
JDK 17, Gradle 8.9, Android SDK 35:
`gradle assembleDebug`
