# UI overhaul report

## Implemented

- Central light and dark palette with immediate repaint of open Swing component trees, including backgrounds, foregrounds, text caret, borders and rounded panels. Theme preference still uses Java Preferences.
- Conversation rows capped at 76 px, message text rendered in a selectable wrapping text area with content based preferred width, and composer send button disabled for empty input.
- Login theme control made visible and readable; common navigation and composer actions use vector icons. Emoji popup is created on demand so it picks up the active theme.
- Upload completion now waits for server commit; the client shows a finishing state after 100% bytes and clears completed download progress. The additive `complete` flag preserves TCP framing and existing packet types.
- Voice player uses actual playback position instead of a generated waveform.
- Accent text and outgoing voice controls use colors chosen for contrast against their surfaces.
- Navigation rows use the rail background and support Enter/Space activation with a visible focus outline. Server shutdown waits briefly for client handlers to finish database work.
- Message rows cap their maximum height. Activity and Contacts stack identity, status and actions; Settings caps profile and connection blocks so content remains at the top.

## Files changed

- Theme and screens: `src/main/java/com/chatapp/client/ui/UiTheme.java`, `auth/LoginFrame.java`, `auth/RegisterPanel.java`, `main/MainChatFrame.java`, and dialogs `AddFriendDialog.java`, `CreateGroupDialog.java`, `GroupInfoDialog.java`, `ProfileDialog.java`.
- Components: `ChatBubblePanel.java`, `ConversationItemPanel.java`, `RoundedPanel.java`, `VoicePlayerWidget.java`, and new `UiIcon.java` under `src/main/java/com/chatapp/client/ui/components/`.
- TCP upload and shutdown: `src/main/java/com/chatapp/client/network/TcpClient.java`, `src/main/java/com/chatapp/server/service/FileTransferService.java`, `src/main/java/com/chatapp/server/core/ClientHandler.java`, `src/main/java/com/chatapp/server/core/TcpServer.java`.
- Tests: `src/test/java/com/chatapp/ChatServerIntegrationTest.java` and new `src/test/java/com/chatapp/client/ui/ChatLayoutTest.java`.
- Documentation and screenshots: `docs/ui-ux/`.

## Verification evidence

- `ChatLayoutTest` was observed failing on both row height and bubble width before the fix, then passing after it. A first chat screenshot also exposed row stretching in a tall timeline; a container regression test now covers it. Tests also check long Unicode wrapping, theme refresh without losing input text, main text contrast pairs and outgoing voice control color.
- Final `./mvnw clean test -q -DargLine=-Djava.awt.headless=true`: 26 tests, 0 failures, 0 errors. The run was outside the sandbox because the TCP integration test opens local sockets. One earlier run exposed an intermittent temp directory cleanup race; shutdown now awaits handler termination and subsequent runs passed. The TCP test also verifies a rejected upload reports its transfer ID and error.
- Two real TCP clients were opened against a disposable server database. Registration, login, friendship, private conversation, Unicode text exchange, online status and read state were observed. Switching theme twice kept a Vietnamese emoji draft intact. Layout checks reported composer and conversation row bounds at 1024×768, 1280×720, 1366×768, 1600×900 and 1920×1080.
- Visual review on Linux X11 covered [Login Light](screenshots/login-light.png), [Login Dark](screenshots/login-dark.png), [Chat Light](screenshots/chat-light.png), [Chat Dark](screenshots/chat-dark.png), [Activity Light](screenshots/activity-light.png), [Activity Dark](screenshots/activity-dark.png), [Contacts Light](screenshots/contacts-light.png), [Contacts Dark](screenshots/contacts-dark.png), [Settings Light](screenshots/settings-light.png) and [Settings Dark](screenshots/settings-dark.png). The first chat review revealed excessive vertical message spacing; the first Activity/Contacts/Settings review revealed clipping and excessive whitespace. A second review after fixes is represented by these final screenshots.
- A separate source archive of the original commit was built in `/tmp` and run against another disposable TCP database to capture [Chat Before](screenshots/before-chat-dark.png) and [Activity Before](screenshots/before-activity-dark.png). Those images show the oversized conversation row, distant bubbles, dark navigation blocks and clipped Activity action.

## Limitations

Image and voice message controls, dialogs, group creation, repeated manual navigation and disconnect/reconnect were not visually confirmed. The five size checks inspected layout bounds; they were not full pixel reviews on Windows. The automated TCP integration test covers message and file workflows, but does not replace GUI interaction testing.

## Run

```bash
./mvnw clean test
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Run server and client in separate terminals. Start another client in a third terminal for manual chat verification.
