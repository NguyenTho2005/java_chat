# UI audit and implementation plan

## Repository baseline

- Java 21, Swing, FlatLaf 3.5.4, MigLayout 11.4.2, Maven Wrapper.
- Client UI: `LoginFrame`, `RegisterPanel`, `MainChatFrame`, conversation rows, message bubbles, voice player, emoji picker, image viewer, and dialogs for contacts, groups and profile. Server monitor is a separate Swing window.
- Networking remains TCP sockets with binary framing and JSON packets. SQLite and files are held server side; this work does not migrate or clear either store.
- Existing untracked `TK.md` and `use.md` were present before work and were left untouched.
- Initial `./mvnw test -q` passed outside the sandbox. The sandbox blocks opening TCP sockets, so integration tests need an unsandboxed run.

## Root causes found

1. `UiTheme.apply` changed FlatLaf but existing Swing components kept explicit colors and borders. The manual theme toggle updated only a subset of panels, omitting Activity and other descendants.
2. `ConversationItemPanel` had a preferred height but no maximum height. A `BoxLayout` parent could allocate excessive height.
3. Message text used an HTML label with a fixed 340 px width. Bubble and layout preferred widths therefore stayed large even for short messages.
4. The login theme button used a font dependent emoji and its MigLayout placement hid it at the observed window width.
5. Client upload completion was inferred from received byte count before `FILE_END` had committed the attachment on the server.
6. Voice playback rendered a synthetic waveform unrelated to the audio samples.
7. Navigation items inherited the default panel background, which differed from the navigation rail color and produced visible blocks.
8. Server shutdown did not await client handler termination, so temporary SQLite files could race JUnit cleanup.
9. Message rows had no maximum height, so `BoxLayout` expanded them vertically and created large gaps. Activity and Contacts placed too much metadata and actions on one line for a 320 px panel. Settings profile had no maximum height and used a grid without wrapping, leaving a large blank region.

## Implementation sequence

1. Establish failing layout regression tests and baseline TCP integration run.
2. Centralize light and dark palette and refresh existing component trees when switching.
3. Correct conversation row and bubble sizing; improve composer and functional icons.
4. Make upload completion reflect server commit and add a TCP regression assertion.
5. Build, test, capture available GUI screenshots, review and document any unverified flows.

## Scope and open issues

The client reuses the current TCP protocol; the upload completion packet gains an additive `complete` flag. Chat, Activity, Contacts and Settings were visually checked on Linux with two TCP clients and accounts in a disposable database. Image, voice, dialogs, all keyboard paths and every window size still need broader hands on verification. No test data was inserted into the user's database.
