# ZaloChat TCP — Ứng dụng chat thời gian thực bằng Java 21

Ứng dụng nhắn tin kiểu Zalo/Messenger gồm **máy chủ TCP thuần** và **ứng dụng desktop Swing**.
Toàn bộ giao tiếp đi qua `Socket`/`ServerSocket`, `DataInputStream`/`DataOutputStream` với giao thức
đóng khung nhị phân tự định nghĩa. Không sử dụng HTTP, WebSocket, Spring, RMI hay bất kỳ framework web nào.

- **Java 21**, Maven (hoặc dùng Maven Wrapper `./mvnw` có sẵn trong dự án)
- **Swing + FlatLaf + MigLayout** cho giao diện desktop
- **SQLite** cho lưu trữ phía máy chủ
- **BCrypt** cho mật khẩu, **Gson** cho JSON
- **javax.sound.sampled** cho ghi âm và phát tin nhắn thoại
- Toàn bộ chữ hiển thị trên giao diện là tiếng Việt

### Chạy nhanh (không cần cài Maven)

Dự án có sẵn Maven Wrapper. Lần đầu chạy, `./mvnw` sẽ tự tải Maven 3.9.9:

```bash
./mvnw clean compile

# Terminal 1 — máy chủ
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain

# Terminal 2 — client
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Nếu `./mvnw` báo `Permission denied`, chạy `chmod +x mvnw` một lần hoặc dùng `bash mvnw ...`.

---

## 1. Tính năng

### Tài khoản & hồ sơ
- [x] Đăng ký, đăng nhập, đăng xuất; mật khẩu băm bằng BCrypt
- [x] Chặn đăng nhập trùng tài khoản ở hai nơi
- [x] Cập nhật tên hiển thị, tiểu sử, trạng thái (`ONLINE`, `BUSY`, `OFFLINE`)
- [x] Ảnh đại diện (tối đa 2 MB), đồng bộ tới bạn bè và thành viên nhóm
- [x] Tìm kiếm người dùng theo tên hoặc username

### Bạn bè
- [x] Gửi lời mời kết bạn, chấp nhận/từ chối
- [x] Danh sách bạn bè, lời mời đến/đi
- [x] Ô tìm kiếm bạn bè ngay trong tab Danh bạ
- [x] Nút **Kết bạn** nổi bật: tìm theo tên hoặc username rồi gửi lời mời
- [x] Cập nhật trạng thái online/offline theo thời gian thực
- [x] Hiển thị trạng thái quan hệ khi tìm kiếm

### Hoạt động
- [x] Tab **Hoạt động** liệt kê những người đang trực tuyến trên máy chủ
- [x] Hiển thị trạng thái `Trực tuyến` / `Đang bận` và quan hệ bạn bè
- [x] Kết bạn hoặc mở chat ngay từ danh sách hoạt động
- [x] Tự làm mới mỗi 12 giây khi tab đang mở, kèm nút **Làm mới**

### Hội thoại
- [x] Chat riêng 1–1
- [x] Tạo nhóm, đổi tên nhóm, thêm thành viên, mời/kick, rời nhóm
- [x] Tự chuyển quyền quản trị khi trưởng nhóm rời đi
- [x] Tin nhắn hệ thống khi nhóm thay đổi
- [x] Đếm tin chưa đọc, sắp xếp theo hoạt động mới nhất
- [x] Tìm kiếm hội thoại theo tên

### Tin nhắn
- [x] Tin nhắn văn bản, emoji, sticker
- [x] Gửi ảnh, tệp đính kèm, tin nhắn thoại
- [x] Trả lời (reply), chuyển tiếp (forward)
- [x] Thu hồi tin nhắn của chính mình
- [x] Xoá tin nhắn ở phía người dùng (delete for me)
- [x] Cảm xúc: `LIKE`, `LOVE`, `HAHA`, `WOW`, `SAD`, `ANGRY`
- [x] Trạng thái đã gửi / đã nhận / đã xem
- [x] Hiển thị “đang soạn tin…”
- [x] Tải lịch sử theo trang khi cuộn lên, giữ nguyên vị trí cuộn
- [x] Tìm kiếm nội dung trong cuộc trò chuyện

### Tệp & đa phương tiện
- [x] Truyền tệp theo khung nhị phân, mỗi chunk 32 KB
- [x] Giới hạn 25 MB mỗi tệp, kiểm tra phía máy chủ
- [x] Tải lên/tải xuống có tiến trình, huỷ khi mất kết nối
- [x] Bộ nhớ đệm tệp tải về tại `~/.zalochat/cache`
- [x] Lưu tệp vào `~/Downloads/ZaloChat`
- [x] Xem ảnh trong cửa sổ riêng, phát lại tin nhắn thoại

### Giao diện & máy chủ
- [x] Giao diện 3 cột kiểu Zalo, bong bóng chat bo tròn, avatar tròn
- [x] Chủ đề sáng/tối, màu thương hiệu `#0068FF`
- [x] Bảng điều khiển máy chủ: bật/tắt, đổi cổng, thống kê, danh sách kết nối, kick, nhật ký
- [x] Cập nhật giao diện từ luồng mạng luôn qua `SwingUtilities.invokeLater`
- [x] Tự tạo `data/chatroom.db` từ `schema.sql` ở lần chạy đầu

### 1.1. Cách hai người dùng tìm thấy nhau

1. Mỗi người mở một cửa sổ client và đăng nhập bằng tài khoản riêng (cùng trỏ tới một máy chủ).
2. Mở tab **Hoạt động** để xem những ai đang trực tuyến. Tại đây có thể bấm **Kết bạn**
   (nếu chưa phải bạn) hoặc **Nhắn tin** (nếu đã là bạn).
3. Hoặc mở tab **Danh bạ**, bấm nút **Kết bạn** ở góc phải, nhập tên/username rồi gửi lời mời.
   Ô tìm kiếm trong Danh bạ lọc nhanh danh sách bạn bè hiện có.
4. Người nhận thấy lời mời trong mục **Lời mời kết bạn**, bấm **Chấp nhận**. Sau khi kết bạn,
   cả hai có thể mở chat 1–1 và nhắn tin, gửi tệp, tạo nhóm.

> Máy chủ chỉ cho phép tạo hội thoại 1–1 giữa hai người **đã là bạn bè**, nên hãy kết bạn trước.

---

## 2. Kiến trúc

### Biểu đồ lớp tổng quát

```mermaid
classDiagram
    direction LR

    class ServerMain
    class ServerMonitorFrame
    class ClientMain
    class TcpServer {
        -ServerSocket serverSocket
        -ConnectionManager connections
        -ExecutorService clientPool
        -HeartbeatMonitor heartbeat
        +start()
        +stop()
        +getPort()
        +stats()
    }
    class ClientHandler {
        -Socket socket
        -User user
        -OutboundSenderQueue sender
        +run()
        +send(Packet)
        +close()
    }
    class ConnectionManager {
        +add(ClientHandler)
        +remove(ClientHandler)
        +authenticate(ClientHandler, User) boolean
        +broadcast(Packet)
    }
    class HeartbeatMonitor
    class OutboundSenderQueue {
        +sendJson(Packet)
        +sendBinary(metadata, chunk)
    }

    class AuthService
    class FriendService
    class ChatService
    class FileTransferService

    class UserDAO
    class FriendDAO
    class ConversationDAO
    class MessageDAO
    class DatabaseManager

    class TcpClient {
        +connect(host, port, listener)
        +send(Packet)
        +uploadFile(file, purpose, conversationId)
        +downloadAttachment(attachment, saveToDownloads)
        +getCachedFile(id)
    }
    class ClientSession {
        +setInitial(friends, incoming, outgoing, conversations)
        +addMessage(Message)
        +setHistory(conversationId, messages, replace)
        +updateReactions(messageId, reactions)
        +addReadReceipt(messageId, user)
    }
    class LoginFrame
    class MainChatFrame

    ServerMain --> ServerMonitorFrame
    ServerMonitorFrame --> TcpServer
    TcpServer *-- ConnectionManager
    TcpServer *-- HeartbeatMonitor
    TcpServer --> ClientHandler
    TcpServer --> AuthService
    TcpServer --> FriendService
    TcpServer --> ChatService
    TcpServer --> FileTransferService
    TcpServer --> DatabaseManager

    ClientHandler --> OutboundSenderQueue
    ClientHandler --> AuthService
    ClientHandler --> FriendService
    ClientHandler --> ChatService
    ClientHandler --> FileTransferService

    AuthService --> UserDAO
    FriendService --> FriendDAO
    FriendService --> UserDAO
    ChatService --> ConversationDAO
    ChatService --> MessageDAO
    ChatService --> UserDAO
    ChatService --> FriendDAO
    FileTransferService --> ChatService
    FileTransferService --> MessageDAO

    DatabaseManager <-- UserDAO
    DatabaseManager <-- FriendDAO
    DatabaseManager <-- ConversationDAO
    DatabaseManager <-- MessageDAO

    ClientMain --> LoginFrame
    LoginFrame --> TcpClient
    LoginFrame --> MainChatFrame
    MainChatFrame --> TcpClient
    MainChatFrame --> ClientSession
```

### Luồng đăng nhập

```mermaid
sequenceDiagram
    autonumber
    participant C as Client (Swing)
    participant S as TcpServer
    participant H as ClientHandler
    participant A as AuthService
    participant DB as SQLite

    C->>S: Kết nối TCP
    S->>H: Tạo handler + OutboundSenderQueue
    C->>H: LOGIN {username, password}
    H->>A: login(username, password)
    A->>DB: SELECT user theo username
    DB-->>A: password_hash
    A->>A: BCrypt.checkpw(...)
    A-->>H: User hợp lệ
    H->>S: connections.authenticate(...)
    alt Tài khoản đã đăng nhập nơi khác
        S-->>H: false
        H-->>C: ERROR "Tài khoản đang được đăng nhập ở nơi khác"
    else Hợp lệ
        H->>DB: Cập nhật ONLINE
        H->>DB: Lấy bạn bè, lời mời, hội thoại
        H-->>C: LOGIN_RESULT {user, friends, incoming, outgoing, conversations}
        H-->>C: Broadcast USER_STATUS_CHANGED tới bạn bè
    end
```

### Luồng gửi tin nhắn, nhận và đọc

```mermaid
sequenceDiagram
    autonumber
    participant A as Client A
    participant S as Server
    participant DB as SQLite
    participant B as Client B

    A->>S: MESSAGE_SEND {conversationId, msgType, content, replyToId}
    S->>S: Kiểm tra thành viên + quyền
    S->>DB: INSERT message
    DB-->>S: message.id
    S->>DB: SELECT thông tin người gửi, reply preview
    S-->>A: MESSAGE_NEW {message}
    S-->>B: MESSAGE_NEW {message}
    B->>B: Hiển thị + tăng unread
    B->>S: READ_RECEIPT {conversationId, messageId}
    S->>DB: Cập nhật last_read_message_id
    S-->>A: READ_RECEIPT {messageId, userId}
    A->>A: Đánh dấu "Đã xem"
```

### Luồng truyền tệp

```mermaid
sequenceDiagram
    autonumber
    participant A as Client A
    participant S as Server
    participant FS as FileTransferService
    participant B as Client B

    A->>S: FILE_START {transferId, fileName, fileSize, mimeType, conversationId}
    S->>FS: Tạo UploadSession, kiểm tra ≤ 25 MB
    loop Mỗi chunk 32 KB
        A->>S: BINARY {transferId, offset} + chunk
        FS->>FS: Ghi vào server_storage/tmp
    end
    A->>S: FILE_END {transferId}
    FS->>FS: Di chuyển tệp vào server_storage/files
    FS->>S: Tạo message + attachment
    S-->>A: MESSAGE_NEW
    S-->>B: MESSAGE_NEW (kèm attachment)

    B->>S: FILE_DOWNLOAD {attachmentId, transferId}
    S-->>B: FILE_DOWNLOAD_START {fileSize}
    loop Mỗi chunk 32 KB
        S-->>B: BINARY {transferId, offset} + chunk
    end
    S-->>B: FILE_DOWNLOAD_END {transferId}
    B->>B: Lưu cache / Downloads/ZaloChat
```

---

## 3. Giao thức TCP

### 3.1. Đóng khung

Mỗi frame có dạng:

| Trường | Kích thước | Mô tả |
|---|---:|---|
| `frameLength` | 4 byte, big-endian | Độ dài phần sau, gồm 1 byte type + payload |
| `frameType` | 1 byte | `0x01` = JSON, `0x02` = binary |
| `payload` | `frameLength - 1` byte | Nội dung frame |

Giới hạn một frame là **8 MB**. JSON frame chứa UTF-8 của một `Packet`:

```json
{
  "type": "MESSAGE_SEND",
  "requestId": "6f1c...",
  "data": {
    "conversationId": 12,
    "msgType": "TEXT",
    "content": "Xin chào!"
  }
}
```

Binary frame dùng cho chunk tệp:

```text
int32 metadataLength | metadata JSON (UTF-8) | raw chunk
```

Ví dụ metadata:

```json
{ "transferId": "a3f2...", "offset": 65536, "attachmentId": 9 }
```

### 3.2. Nhóm loại gói

| Nhóm | PacketType |
|---|---|
| Kết nối | `PING`, `PONG`, `ERROR`, `KICKED` |
| Tài khoản | `REGISTER`, `REGISTER_RESULT`, `LOGIN`, `LOGIN_RESULT`, `LOGOUT`, `PROFILE_UPDATE`, `PROFILE_UPDATED`, `USER_SEARCH`, `USER_SEARCH_RESULT` |
| Bạn bè | `FRIEND_REQUEST`, `FRIEND_RESPOND`, `FRIEND_DATA`, `USER_STATUS_CHANGED`, `USER_ONLINE`, `USER_ONLINE_RESULT` |
| Hội thoại | `CONVERSATION_LIST`, `CONVERSATION_CREATE`, `CONVERSATION_CREATED`, `CONVERSATION_NEW`, `GROUP_CREATE`, `GROUP_UPDATE`, `GROUP_UPDATED`, `GROUP_LEAVE` |
| Tin nhắn | `MESSAGE_SEND`, `MESSAGE_NEW`, `MESSAGE_HISTORY`, `MESSAGE_HISTORY_RESULT`, `MESSAGE_RECALL`, `MESSAGE_DELETE`, `MESSAGE_FORWARD`, `MESSAGE_UPDATED`, `MESSAGE_DELIVERED`, `MESSAGE_REACTION`, `REACTION_SET`, `REACTION_UPDATED` |
| Trạng thái | `TYPING`, `READ_RECEIPT` |
| Tệp | `FILE_START`, `FILE_END`, `FILE_PROGRESS`, `FILE_DOWNLOAD`, `FILE_DOWNLOAD_START`, `FILE_DOWNLOAD_END`, `FILE_DOWNLOAD_COMPLETE` |

### 3.3. Heartbeat và gửi an toàn

- Client gửi `PING` mỗi **10 giây**; máy chủ trả `PONG`.
- Máy chủ đóng kết nối nếu không nhận được hoạt động trong **35 giây**.
- Mỗi đầu kết nối có **một luồng ghi duy nhất** (`OutboundSenderQueue`), các luồng khác chỉ đưa gói vào hàng đợi.
  Nhờ vậy nhiều luồng có thể gửi mà không xen byte của nhau.

---

## 4. Cơ sở dữ liệu

```mermaid
erDiagram
    USERS ||--o{ FRIENDSHIPS : "user_id_1 / user_id_2"
    USERS ||--o{ CONVERSATION_MEMBERS : "tham gia"
    CONVERSATIONS ||--o{ CONVERSATION_MEMBERS : "có"
    CONVERSATIONS ||--o{ MESSAGES : "chứa"
    USERS ||--o{ MESSAGES : "gửi"
    MESSAGES ||--o{ ATTACHMENTS : "đính kèm"
    MESSAGES ||--o{ MESSAGE_REACTIONS : "cảm xúc"
    USERS ||--o{ MESSAGE_REACTIONS : "bày tỏ"
    USERS ||--o{ DELETED_MESSAGES : "xoá phía mình"
    MESSAGES ||--o{ DELETED_MESSAGES : "bị xoá"

    USERS {
        INTEGER id PK
        TEXT username UK
        TEXT password_hash
        TEXT display_name
        TEXT avatar_path
        TEXT bio
        TEXT status
        TEXT last_seen
        TEXT created_at
    }
    FRIENDSHIPS {
        INTEGER id PK
        INTEGER user_id_1 FK
        INTEGER user_id_2 FK
        TEXT status
        INTEGER action_user_id FK
    }
    CONVERSATIONS {
        INTEGER id PK
        TEXT type
        TEXT name
        TEXT avatar_path
        INTEGER creator_id FK
    }
    CONVERSATION_MEMBERS {
        INTEGER conversation_id PK, FK
        INTEGER user_id PK, FK
        TEXT role
        INTEGER last_read_message_id
        INTEGER is_pinned
    }
    MESSAGES {
        INTEGER id PK
        INTEGER conversation_id FK
        INTEGER sender_id FK
        TEXT msg_type
        TEXT content
        INTEGER reply_to_msg_id FK
        INTEGER is_recalled
        TEXT created_at
    }
    ATTACHMENTS {
        INTEGER id PK
        INTEGER message_id FK
        TEXT file_name
        TEXT file_path
        INTEGER file_size
        TEXT mime_type
        INTEGER duration_sec
    }
    MESSAGE_REACTIONS {
        INTEGER id PK
        INTEGER message_id FK
        INTEGER user_id FK
        TEXT reaction_type
    }
    DELETED_MESSAGES {
        INTEGER user_id PK, FK
        INTEGER message_id PK, FK
    }
```

Máy chủ tự chạy `src/main/resources/schema.sql` khi khởi động. Cơ sở dữ liệu mặc định:
`data/chatroom.db`. Tệp tải lên nằm trong `server_storage/`.

---

## 5. Cấu trúc dự án

```text
CK-LTM/
├── pom.xml
├── README.md
├── data/                         # SQLite (tự tạo khi chạy)
├── server_storage/               # Tệp & avatar phía máy chủ (tự tạo)
└── src/
    ├── main/
    │   ├── java/com/chatapp/
    │   │   ├── common/
    │   │   │   ├── protocol/     # Frame, Packet, PacketType, FramingUtils
    │   │   │   ├── model/        # User, Conversation, Message, Attachment, ...
    │   │   │   └── util/         # Constants, FileUtils, AudioRecorderUtil, ...
    │   │   ├── server/
    │   │   │   ├── core/         # TcpServer, ClientHandler, ConnectionManager, ...
    │   │   │   ├── service/      # Auth, Friend, Chat, FileTransfer
    │   │   │   ├── dao/          # SQLite DAO
    │   │   │   ├── ui/           # ServerMonitorFrame
    │   │   │   └── ServerMain.java
    │   │   └── client/
    │   │       ├── network/      # TcpClient, OutboundSenderQueue
    │   │       ├── state/        # ClientSession
    │   │       ├── ui/           # LoginFrame, MainChatFrame, components, dialogs
    │   │       └── ClientMain.java
    │   └── resources/
    │       ├── schema.sql
    │       └── stickers/         # 8 sticker PNG
    └── test/java/com/chatapp/
        ├── common/protocol/FramingUtilsTest.java
        ├── client/state/ClientSessionTest.java
        └── ChatServerIntegrationTest.java
```

---

## 6. Yêu cầu môi trường

- **JDK 21** trở lên (`java -version`)
- **Không bắt buộc cài Maven toàn hệ thống**: dự án đã kèm **Maven Wrapper** (`mvnw`, `mvnw.cmd`,
  `.mvn/wrapper/maven-wrapper.properties`). Lần chạy đầu, wrapper tự tải Maven 3.9.9 vào
  `~/.m2/wrapper/dists`.
- Môi trường desktop có đồ hoạ (X11/Wayland) để mở Swing
- Micro và loa nếu dùng tin nhắn thoại

Kiểm tra nhanh:

```bash
java -version
./mvnw -v
```

> Nếu terminal báo `Permission denied` với `./mvnw`, cấp quyền chạy một lần:
>
> ```bash
> chmod +x mvnw
> ```
>
> Hoặc chạy trực tiếp bằng shell: `bash mvnw ...`.
>
> Nếu máy đã cài Maven, có thể thay `./mvnw` bằng `mvn` trong mọi lệnh bên dưới.
>
> Muốn dùng lệnh `mvn` như bình thường thì cài Maven toàn hệ thống:
>
> ```bash
> sudo apt install maven
> mvn -version
> ```
>
> Lần chạy `./mvnw` đầu tiên cần Internet để tải Maven 3.9.9 và các thư viện phụ thuộc.

---

## 7. Biên dịch, kiểm thử và chạy

### 7.1. Biên dịch

```bash
./mvnw clean compile
```

### 7.2. Chạy kiểm thử

```bash
./mvnw test
```

Bộ test gồm **20 test**:

- `FramingUtilsTest`: round-trip JSON/binary, bố cục frame, chuyển kiểu dữ liệu, frame lỗi
- `ClientSessionTest`: gộp lịch sử, chưa đọc, reaction, thu hồi/xoá, đã nhận/đã xem, typing, hồ sơ,
  sắp xếp, danh sách người đang hoạt động và đồng bộ trạng thái bạn bè
- `ChatServerIntegrationTest`: chạy máy chủ thật trên cổng ngẫu nhiên và 3 client socket thật;
  đăng ký/đăng nhập, tìm kiếm, danh sách người trực tuyến, kết bạn, chat riêng, reaction, thu hồi,
  chuyển tiếp, cập nhật hồ sơ, tải lên/tải xuống tệp, tạo nhóm, đổi tên, kick, rời nhóm

### 7.3. Chạy máy chủ

Mở terminal thứ nhất:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
```

Cửa sổ **Bảng điều khiển máy chủ** hiện ra. Cổng mặc định là **8888**.
Có thể đổi cổng trên giao diện rồi bấm **Khởi động**.

### 7.4. Chạy client

Mở terminal thứ hai (và thêm terminal cho mỗi client khác):

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Ở màn hình đăng nhập:

1. Giữ `localhost` và cổng `8888` (hoặc nhập IP máy chủ).
2. Chọn **Tạo tài khoản** để đăng ký.
3. Đăng nhập bằng tài khoản vừa tạo.
4. Mở client thứ hai với tài khoản khác để thử chat 1–1, nhóm, gửi tệp, reaction, thu hồi, v.v.

### 7.5. Đóng gói JAR (tuỳ chọn)

```bash
./mvnw clean package
```

JAR chính nằm ở `target/zalo-chat.jar`. Vì dự án dùng nhiều thư viện, khi chạy độc lập cần thêm
classpath phụ thuộc hoặc dùng `exec:java` như trên. Ví dụ với Maven Wrapper:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
```

---

## 8. Cấu hình

| Thuộc tính hệ thống | Mặc định | Ý nghĩa |
|---|---|---|
| `chatapp.data.dir` | `data` | Thư mục chứa `chatroom.db` |
| `chatapp.storage.dir` | `server_storage` | Thư mục gốc lưu tệp, avatar, tệp tạm phía máy chủ |
| `chatapp.data.dir` (test) | thư mục tạm JUnit | Cô lập dữ liệu kiểm thử |

Ví dụ chạy máy chủ với thư mục dữ liệu riêng:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain \
  -Dexec.args="" \
  -Dchatapp.data.dir=/tmp/zalochat-data \
  -Dchatapp.storage.dir=/tmp/zalochat-storage
```

Phía client:

- Bộ nhớ đệm tệp: `~/.zalochat/cache`
- Tệp người dùng chủ động lưu: `~/Downloads/ZaloChat`

---

## 9. Ghi chú kỹ thuật

### An toàn luồng
- Mỗi kết nối có một luồng đọc và một luồng ghi riêng.
- `OutboundSenderQueue` dùng hàng đợi blocking, đảm bảo thứ tự gói và không đan xen byte.
- `ConnectionManager` dùng cấu trúc đồng thời; trạng thái người dùng được cập nhật tập trung.
- Mọi cập nhật Swing từ luồng mạng đều đi qua `SwingUtilities.invokeLater`.

### Tin cậy dữ liệu
- Truy vấn SQL dùng `PreparedStatement`.
- Mật khẩu chỉ lưu dạng BCrypt hash.
- Tên tệp được làm sạch trước khi ghi; kích thước và loại tệp được kiểm tra.
- Upload dở dang được dọn khi client ngắt kết nối.
- Giới hạn avatar 2 MB, tệp chat 25 MB.

### Giới hạn có chủ đích
- Giao thức TCP thuần **không mã hoá TLS** theo yêu cầu bài tập. Khi triển khai thật cần bọc `SSLSocket`.
- Chưa hỗ trợ gọi thoại/video thời gian thực; tin nhắn thoại là tệp WAV gửi qua cơ chế tệp.
- Một tài khoản chỉ đăng nhập ở một kết nối tại một thời điểm.

---

## 10. Xử lý sự cố

| Hiện tượng | Cách xử lý |
|---|---|
| `Address already in use` | Cổng 8888 đang bận. Đổi cổng trên bảng điều khiển hoặc dừng tiến trình đang dùng cổng |
| Không kết nối được | Kiểm tra máy chủ đã khởi động, đúng IP/cổng, firewall |
| “Tài khoản đang được đăng nhập ở nơi khác” | Đăng xuất client cũ hoặc đợi heartbeat đóng kết nối cũ |
| Không ghi âm được | Kiểm tra micro, quyền truy cập thiết bị âm thanh |
| Không phát được tin nhắn thoại | Kiểm tra loa và định dạng WAV |
| Giao diện không mở | Cần môi trường desktop; kiểm tra biến `DISPLAY` |
| Dữ liệu cũ ảnh hưởng kiểm thử | Dùng `-Dchatapp.data.dir` trỏ tới thư mục tạm |

---

## 11. Tác giả & mục đích

Đồ án môn **Lập trình mạng (CK-LTM)**: xây dựng ứng dụng chatroom client–server bằng Java với
giao thức TCP tự định nghĩa, truyền tệp theo chunk, xử lý đồng thời và giao diện desktop hoàn chỉnh.
