# BÁO CÁO ĐỒ ÁN MÔN LẬP TRÌNH MẠNG (CK-LTM)

## Ứng dụng Chatroom Thời gian thực **"ZaloChat TCP"** — Client–Server bằng Java 21

| Hạng mục | Thông tin |
|---|---|
| Tên đồ án | ZaloChat TCP Messenger |
| Môn học | Lập trình mạng (LTM) |
| Ngôn ngữ | Java 21 |
| Nền tảng | Máy chủ TCP thuần + Ứng dụng desktop Swing |
| Kiến trúc | Client – Server qua `Socket` / `ServerSocket` |
| Quy mô mã nguồn | 53 lớp Java chính, 3 lớp kiểm thử, 9 tài nguyên — **~11.000 dòng mã** |
| Cơ sở dữ liệu | SQLite (phía máy chủ) |
| Ngôn ngữ giao diện | Tiếng Việt |

---

## MỤC LỤC

1. [Giới thiệu tổng quan](#1-giới-thiệu-tổng-quan)
2. [Yêu cầu & mục tiêu](#2-yêu-cầu--mục-tiêu)
3. [Công nghệ & Stack sử dụng](#3-công-nghệ--stack-sử-dụng)
4. [Kiến trúc tổng thể](#4-kiến-trúc-tổng-thể)
5. [Cấu trúc dự án](#5-cấu-trúc-dự-án)
6. [Thiết kế giao thức TCP](#6-thiết-kế-giao-thức-tcp)
7. [Thiết kế cơ sở dữ liệu](#7-thiết-kế-cơ-sở-dữ-liệu)
8. [Mô tả chi tiết các thành phần](#8-mô-tả-chi-tiết-các-thành-phần)
9. [Luồng hoạt động của hệ thống](#9-luồng-hoạt-động-của-hệ-thống)
10. [Xử lý đồng thời & an toàn luồng](#10-xử-lý-đồng-thời--an-toàn-luồng)
11. [Bảo mật & ràng buộc dữ liệu](#11-bảo-mật--ràng-buộc-dữ-liệu)
12. [Danh sách tính năng](#12-danh-sách-tính-năng)
13. [Xử lý lỗi & ngoại lệ](#13-xử-lý-lỗi--ngoại-lệ)
14. [Hướng dẫn cài đặt & chạy](#14-hướng-dẫn-cài-đặt--chạy)
15. [Hệ thống kiểm thử](#15-hệ-thống-kiểm-thử)
16. [Đóng gói & triển khai](#16-đóng-gói--triển-khai)
17. [Cấu hình hệ thống](#17-cấu-hình-hệ-thống)
18. [Xử lý sự cố](#18-xử-lý-sự-cố)
19. [Đánh giá kết quả & hướng phát triển](#19-đánh-giá-kết-quả--hướng-phát-triển)
20. [Phụ lục](#20-phụ-lục)

---

## 1. Giới thiệu tổng quan

Đồ án xây dựng một **ứng dụng nhắn tin (chatroom) thời gian thực** mang phong cách Zalo/Messenger, bao gồm:

- **Máy chủ TCP thuần** (`server`) — quản lý kết nối, xác thực, lưu trữ, truyền tệp, điều phối tin nhắn.
- **Ứng dụng desktop Swing** (`client`) — giao diện 3 cột kiểu Zalo, hiển thị hội thoại, bạn bè, nhóm, gửi/nhận tin nhắn và tệp.

Toàn bộ giao tiếp giữa client và server đi qua `Socket` / `ServerSocket`, sử dụng `DataInputStream` / `DataOutputStream` với **giao thức đóng khung nhị phân tự định nghĩa**. Dự án **không sử dụng** HTTP, WebSocket, Spring, RMI hay bất kỳ framework web nào — đúng tinh thần của môn Lập trình mạng (làm việc trực tiếp trên socket TCP).

Điểm đáng chú ý của đồ án:

- Giao thức frame (khung) với tiền tố độ dài (length-prefixed), chia làm 2 loại: JSON (điều khiển) và nhị phân (truyền tệp).
- Mô hình **một luồng ghi duy nhất trên mỗi kết nối** (`OutboundSenderQueue`) để tránh đan xen byte khi nhiều luồng cùng gửi.
- Xử lý đồng thời trên máy chủ bằng thread pool, heartbeat để phát hiện kết nối chết.
- Truyền tệp theo từng chunk 32 KB với tiến trình, giới hạn 25 MB, hỗ trợ ảnh đại diện và tin nhắn thoại WAV.
- Giao diện desktop hoàn chỉnh, đa chủ đề sáng/tối, toàn bộ tiếng Việt.

## 2. Yêu cầu & mục tiêu

### 2.1. Mục tiêu tổng quan

Xây dựng một ứng dụng chatroom client–server hoàn chỉnh bằng Java, minh hoạ các kiến thức cốt lõi của lập trình mạng:

1. Lập trình socket TCP (client/server) thuần túy.
2. Thiết kế và triển khai một **giao thức ứng dụng tự định nghĩa** trên nền TCP.
3. Xử lý **đa kết nối đồng thời** (concurrency) an toàn.
4. Truyền **dữ liệu nhị phân** (tệp, ảnh, thoại) qua socket theo chunk.
5. Xây dựng giao diện desktop kết nối trực tiếp tới socket.
6. Lưu trữ dữ liệu bền vững phía máy chủ.

### 2.2. Yêu cầu chức năng đã hoàn thành

| Nhóm | Chức năng |
|---|---|
| Tài khoản | Đăng ký, đăng nhập, đăng xuất, cập nhật hồ sơ (tên, tiểu sử, trạng thái), ảnh đại diện, chặn đăng nhập trùng |
| Bạn bè | Gửi/chấp nhận/từ chối lời mời, danh sách bạn bè, tìm kiếm người dùng, trạng thái online/offline thời gian thực |
| Hội thoại | Chat 1–1, tạo nhóm, đổi tên, thêm/kick/rời nhóm, tự chuyển quyền admin, tin nhắn hệ thống |
| Tin nhắn | Văn bản, emoji, sticker, ảnh, tệp, thoại; reply, forward, recall, delete-for-me, reaction, trạng thái gửi/nhận/xem, đang soạn tin, tải lịch sử theo trang, tìm kiếm tin |
| Tệp | Truyền chunk 32 KB, giới hạn 25 MB, tiến trình tải lên/xuống, bộ nhớ đệm, lưu vào Downloads |
| Hệ thống | Bảng điều khiển máy chủ (bật/tắt, đổi cổng, thống kê, danh sách kết nối, kick, nhật ký), chủ đề sáng/tối |

### 2.3. Yêu cầu phi chức năng

- **Độ tin cậy**: tin nhắn được lưu vào SQLite trước khi gửi tới người nhận; xác thực trước khi thao tác.
- **Đồng thời**: nhiều client cùng lúc, không xung đột dữ liệu.
- **Dễ dùng**: giao diện thân thiện, tiếng Việt, chủ đề sáng/tối.
- **Mở rộng được**: tách lớp rõ ràng (protocol → service → DAO), dễ thêm tính năng.

---

## 3. Công nghệ & Stack sử dụng

### 3.1. Bảng tổng kết công nghệ

| Công nghệ | Phiên bản | Vai trò |
|---|---|---|
| **Java** | 21 (LTS) | Ngôn ngữ lập trình chính; dùng record, switch expression, pattern matching, text blocks, `Optional`, `java.time` |
| **Maven Wrapper** | Maven 3.9.9 | Quản lý build & phụ thuộc; không cần cài Maven toàn hệ thống |
| **Swing** | có sẵn trong JDK | Nền tảng GUI desktop (JFrame, JPanel, JTable, JTextPane,...) |
| **FlatLaf** | 3.5.4 (flatlaf + flatlaf-extras) | Look-and-feel hiện đại cho Swing (hiệu ứng bo góc, cuộn mượt) |
| **MigLayout** | 11.4.2 (miglayout-swing) | Bộ quản lý bố cục linh hoạt cho Swing |
| **SQLite (JDBC)** | 3.46.1.0 (sqlite-jdbc) | Cơ sở dữ liệu phía máy chủ, file `data/chatroom.db` |
| **jBCrypt** | 0.4 | Băm & kiểm tra mật khẩu (`BCrypt.hashpw`, `BCrypt.checkpw`) |
| **Gson** | 2.11.0 | Tuần tự hóa/giải tuần tự JSON cho packet |
| **javax.sound.sampled** | có sẵn trong JDK | Ghi âm & phát lại tin nhắn thoại (định dạng WAV) |
| **JUnit 5 (Jupiter)** | 5.11.0 | Viết & chạy kiểm thử |
| **Maven plugins** | compiler 3.13.0, surefire 3.3.1, exec 3.4.1 | Biên dịch, kiểm thử, chạy nhanh |

### 3.2. Vì sao chọn các công nghệ này

- **Java socket thuần + không framework web**: đúng yêu cầu môn học — sinh viên phải tự lo việc đóng khung, đọc/ghi dữ liệu, phân luồng.
- **SQLite**: không cần server DB riêng, nhúng trực tiếp, cấu hình nhẹ, phù hợp đồ án; dùng WAL cho ghi song song.
- **BCrypt (cost 12)**: chuẩn băm mật khẩu hiện đại có "salt" ngẫu nhiên, chống tấn công từ điển/rainbow table.
- **Gson**: thư viện JSON phổ biến, nhẹ, không Hibernate/phản chiếu quá nặng.
- **FlatLaf + MigLayout**: làm cho Swing trông hiện đại như ứng dụng desktop hiện hành, giảm công sức viết layout.
- **JUnit 5**: bộ kiểm thử chuẩn của hệ sinh thái Java/Maven.

### 3.3. Phụ thuộc Maven (pom.xml)

Các khai báo phụ thuộc trong `pom.xml`:

```xml
<dependency> com.formdev / flatlaf             : 3.5.4   </dependency>
<dependency> com.formdev / flatlaf-extras       : 3.5.4   </dependency>
<dependency> com.miglayout / miglayout-swing    : 11.4.2  </dependency>
<dependency> org.xerial / sqlite-jdbc           : 3.46.1.0</dependency>
<dependency> org.mindrot / jbcrypt              : 0.4     </dependency>
<dependency> com.google.code.gson / gson        : 2.11.0  </dependency>
<dependency> org.junit.jupiter / junit-jupiter  : 5.11.0  (scope: test)</dependency>
```

Thông tin định danh dự án: `groupId=com.chatapp`, `artifactId=zalo-messenger-tcp`, `version=1.0.0`, `finalName=zalo-chat` → JAR xuất ra là `target/zalo-chat.jar`.

---

## 4. Kiến trúc tổng thể

### 4.1. Mô hình client–server

Hệ thống gồm **một máy chủ** tiếp nhận nhiều kết nối TCP từ **nhiều client**. Máy chủ chịu trách nhiệm xác thực, lưu trữ, và điều phối (fan-out) tin nhắn giữa các client. Client chỉ kết nối tới máy chủ; hai client không nói chuyện trực tiếp với nhau.

```mermaid
flowchart LR
    subgraph ServerSide
        A[ServerMain] --> B[ServerMonitorFrame]
        B --> C[TcpServer]
        C --> D[ConnectionManager]
        C --> E[HeartbeatMonitor]
        C --> F[ClientHandler x N]
        F --> G[OutboundSenderQueue]
        C --> H[AuthService]
        C --> I[FriendService]
        C --> J[ChatService]
        C --> K[FileTransferService]
        H & I & J & K --> L[(DatabaseManager / SQLite)]
        K --> M[(server_storage / files & avatars)]
    end
    subgraph ClientSide
        N[ClientMain] --> O[LoginFrame]
        O --> P[TcpClient]
        P --> Q[OutboundSenderQueue]
        P --> R[MainChatFrame]
        R --> S[ClientSession]
        R --> P
    end
    C == "Socket TCP<br/>(frame)" ==> P
```

### 4.2. Sơ đồ lớp tổng quát (class diagram)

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

### 4.3. Phân tầng kiến trúc

1. **Tầng giao thức (common/protocol)** — dùng chung cho cả client và server: định nghĩa frame, packet, packet type, công cụ đóng/giải khung.
2. **Tầng mô hình (common/model)** — các đối tượng truyền qua mạng: `User`, `Conversation`, `Message`, `Attachment`, `FriendRequest`, `Reaction`.
3. **Tầng tiện ích (common/util)** — hằng số, xử lý file, ghi âm, thời gian, avatar.
4. **Tầng máy chủ (server)**:
   - `core`: `TcpServer`, `ClientHandler`, `ConnectionManager`, `HeartbeatMonitor`, `OutboundSenderQueue`.
   - `service`: `AuthService`, `FriendService`, `ChatService`, `FileTransferService` — chứa nghiệp vụ.
   - `dao`: `DatabaseManager`, `UserDAO`, `FriendDAO`, `ConversationDAO`, `MessageDAO` — truy cập SQLite.
   - `ui`: `ServerMonitorFrame` — bảng điều khiển máy chủ.
5. **Tầng client (client)**:
   - `network`: `TcpClient`, `OutboundSenderQueue`, `PacketListener`.
   - `state`: `ClientSession` — bộ nhớ trạng thái phía client.
   - `ui`: `LoginFrame`, `MainChatFrame`, các `components` và `dialogs`.

## 5. Cấu trúc dự án

### 5.1. Sơ đồ cây thư mục

```text
CK-LTM/
├── pom.xml                        # Cấu hình Maven, phụ thuộc, plugin
├── README.md                      # Tài liệu hướng dẫn sử dụng
├── mvnw / mvnw.cmd                # Maven Wrapper (Linux / Windows)
├── .mvn/wrapper/                  # Cấu hình Wrapper (Maven 3.9.9)
├── .gitignore
├── data/                          # (tự tạo) chứa chatroom.db khi chạy
├── server_storage/                # (tự tạo) lưu tệp, avatar, tệp tạm phía máy chủ
│   ├── files/                     # tệp chat đã hoàn tất
│   ├── avatars/                   # ảnh đại diện
│   └── tmp/                       # tệp tạm khi đang upload
├── target/                        # (tự tạo) kết quả build, zalo-chat.jar
└── src/
    ├── main/
    │   ├── java/com/chatapp/
    │   │   ├── common/
    │   │   │   ├── protocol/      # Frame, FrameType, Packet, PacketType, FramingUtils
    │   │   │   ├── model/         # User, Conversation, Message, Attachment, FriendRequest, Reaction
    │   │   │   └── util/          # Constants, FileUtils, DateTimeUtils, AudioRecorderUtil, AvatarDataUtil
    │   │   ├── server/
    │   │   │   ├── core/          # TcpServer, ClientHandler, ConnectionManager, HeartbeatMonitor, OutboundSenderQueue
    │   │   │   ├── service/       # AuthService, FriendService, ChatService, FileTransferService, ServiceException
    │   │   │   ├── dao/           # DatabaseManager, UserDAO, FriendDAO, ConversationDAO, MessageDAO
    │   │   │   ├── ui/            # ServerMonitorFrame
    │   │   │   └── ServerMain.java
    │   │   └── client/
    │   │       ├── network/       # TcpClient, OutboundSenderQueue, PacketListener
    │   │       ├── state/         # ClientSession
    │   │       ├── ui/
    │   │       │   ├── auth/      # LoginFrame, RegisterPanel
    │   │       │   ├── main/      # MainChatFrame
    │   │       │   ├── components/# RoundedPanel, AvatarUtil, ChatBubblePanel, ConversationItemPanel,
    │   │       │   │              #   EmojiPickerPopup, ImageViewerDialog, VoicePlayerWidget
    │   │       │   ├── dialogs/   # AddFriendDialog, CreateGroupDialog, GroupInfoDialog, ProfileDialog
    │   │       │   └── UiTheme.java
    │   │       └── ClientMain.java
    │   └── resources/
    │       ├── schema.sql         # Script tạo bảng, chạy ở lần khởi động đầu
    │       └── stickers/          # 8 sticker PNG (sticker_1..8)
    └── test/java/com/chatapp/
        ├── common/protocol/FramingUtilsTest.java     (6 test)
        ├── client/state/ClientSessionTest.java       (13 test)
        └── ChatServerIntegrationTest.java            (1 test e2e)
```

### 5.2. Thống kê mã nguồn

| Hạng mục | Số lượng |
|---|---|
| Lớp Java chính (`src/main`) | 53 lớp |
| Dòng mã chính | ~10.146 dòng |
| Lớp kiểm thử (`src/test`) | 3 lớp |
| Dòng kiểm thử | ~860 dòng |
| **Tổng dòng Java** | **~11.006 dòng** |
| Tài nguyên (schema.sql + 8 sticker) | 9 file |

### 5.3. Sơ đồ package `common` (dùng chung)

```
com.chatapp.common
├── protocol
│   ├── Frame            (record Frame(FrameType type, byte[] payload))
│   ├── FrameType        (JSON=0x01, BINARY=0x02)
│   ├── Packet           (type, requestId, Map<String,Object> data + accessor tiện ích)
│   ├── PacketType       (enum ~39 loại gói)
│   └── FramingUtils     (write/read frame, encode/decode binary)
├── model
│   ├── User             (id, username, passwordHash[transient], displayName, avatar..., status, relation...)
│   ├── Conversation     (id, type, name, members, adminIds, lastMessage, unreadCount, otherUser...)
│   ├── Message          (id, conversationId, senderId, msgType, content, replyToId, recalled, reactions, readBy...)
│   ├── Attachment       (id, messageId, fileName, filePath, fileSize, mimeType, durationSec)
│   ├── FriendRequest    (id, requesterId, targetId, status, createdAt...)
│   └── Reaction         (id, messageId, userId, userName, reactionType)
└── util
    ├── Constants        (APP_NAME, DEFAULT_PORT=8888, CHUNK_SIZE=32KB, MAX_FILE_SIZE=25MB, heartbeat...)
    ├── FileUtils        (formatSize, safeFileName, uniqueStorageName, mimeType, isImage, iconFor, ensureDirectories)
    ├── DateTimeUtils    (nowSql, parseSql, relative, full, time, lastSeen, duration)
    ├── AudioRecorderUtil(ghi âm WAV 16kHz mono 16-bit PCM)
    └── AvatarDataUtil   (nhúng avatar dạng base64 data-URI vào model)
```

## 6. Thiết kế giao thức TCP

### 6.1. Đóng khung (framing)

Mỗi khung (frame) trên đường truyền có cấu trúc **tiền tố độ dài** (length-prefixed):

| Trường | Kích thước | Mô tả |
|---|---:|---|
| `frameLength` | 4 byte, **big-endian** | Độ dài phần còn lại = 1 byte loại + nội dung |
| `frameType` | 1 byte (unsigned) | `0x01` = JSON, `0x02` = binary |
| `payload` | `frameLength − 1` byte | Nội dung frame |

Giới hạn một frame là **8 MB** (`FramingUtils.MAX_FRAME_SIZE`).

Quy ước byte thấp nhất (`>` = big-endian) giúp hai bên đọc đúng qua `DataInputStream.readInt()` / `DataOutputStream.writeInt()`.

### 6.2. Frame JSON (điều khiển)

JSON frame chứa UTF-8 của một đối tượng `Packet`:

```json
{
  "type": "MESSAGE_SEND",
  "requestId": "6f1c2a9e-...",
  "data": {
    "conversationId": 12,
    "msgType": "TEXT",
    "content": "Xin chào!"
  }
}
```

### 6.3. Frame binary (truyền tệp)

Binary frame dùng cho chunk tệp, bên trong payload:

```text
int32 metadataLength | metadata JSON (UTF-8) | raw chunk bytes
```

Ví dụ metadata:

```json
{ "transferId": "a3f2...", "offset": 65536, "attachmentId": 9 }
```

### 6.4. Cấu trúc Packet

`Packet` có 3 trường:

| Trường | Kiểu | Mô tả |
|---|---|---|
| `type` | `PacketType` | Loại gói (xem mục 6.5) |
| `requestId` | `String` | Mã định danh yêu cầu (UUID) để client khớp phản hồi |
| `data` | `Map<String, Object>` | Dữ liệu tuỳ loại gói |

`Packet` cung cấp các accessor tiện ích: `getString`, `getLong`, `getInt`, `getBoolean`, `getObject`, `getList`, `getMap`, `getLongListMap` — tự động ép kiểu từ JSON về kiểu Java.

### 6.5. Danh sách các loại gói (PacketType)

| Nhóm | PacketType |
|---|---|
| Kết nối | `PING`, `PONG`, `ERROR`, `KICKED` |
| Tài khoản | `REGISTER`, `REGISTER_RESULT`, `LOGIN`, `LOGIN_RESULT`, `LOGOUT`, `PROFILE_UPDATE`, `PROFILE_UPDATED`, `USER_SEARCH`, `USER_SEARCH_RESULT` |
| Bạn bè | `FRIEND_REQUEST`, `FRIEND_RESPOND`, `FRIEND_DATA`, `USER_STATUS_CHANGED`, `USER_ONLINE`, `USER_ONLINE_RESULT` |
| Hội thoại | `CONVERSATION_LIST`, `CONVERSATION_CREATE`, `CONVERSATION_CREATED`, `CONVERSATION_NEW`, `GROUP_CREATE`, `GROUP_UPDATE`, `GROUP_UPDATED`, `GROUP_LEAVE` |
| Tin nhắn | `MESSAGE_SEND`, `MESSAGE_NEW`, `MESSAGE_HISTORY`, `MESSAGE_HISTORY_RESULT`, `MESSAGE_RECALL`, `MESSAGE_DELETE`, `MESSAGE_FORWARD`, `MESSAGE_UPDATED`, `MESSAGE_DELIVERED`, `MESSAGE_REACTION`, `REACTION_SET`, `REACTION_UPDATED` |
| Trạng thái | `TYPING`, `READ_RECEIPT` |
| Tệp | `FILE_START`, `FILE_END`, `FILE_PROGRESS`, `FILE_DOWNLOAD`, `FILE_DOWNLOAD_START`, `FILE_DOWNLOAD_END`, `FILE_DOWNLOAD_COMPLETE` |

### 6.6. Heartbeat (giữ kết nối sống & phát hiện kết nối chết)

- Client gửi `PING` mỗi **10 giây** (`Constants.HEARTBEAT_INTERVAL_SECONDS`).
- Máy chủ trả `PONG`; client cập nhật `lastPong`.
- Máy chủ đóng kết nối nếu không nhận **hoạt động** (mọi frame cập nhật `lastActivity`) trong **35 giây** (`HEARTBEAT_TIMEOUT_SECONDS`), do `HeartbeatMonitor` kiểm tra định kỳ 5 giây.
- Client tự ngắt và báo "mất kết nối" nếu không nhận `PONG` quá 35 giây.

### 6.7. Gửi an toàn — mô hình "single writer"

Mỗi đầu kết nối (cả máy chủ lẫn client) đều có **một luồng ghi duy nhất** (`OutboundSenderQueue`):

- Các luồng khác chỉ **đưa frame vào hàng đợi blocking** (`LinkedBlockingQueue`), không ghi trực tiếp vào socket.
- Luồng ghi lần lượt lấy frame ra và gọi `FramingUtils.writeFrame(...)`.
- Nhờ vậy, nhiều luồng có thể cùng lúc gửi dữ liệu mà **không xen byte của nhau**, đảm bảo thứ tự gói.
- Dùng một "poison pill" (`POISON`) để dừng luồng ghi khi đóng kết nối.

## 7. Thiết kế cơ sở dữ liệu

Cơ sở dữ liệu **SQLite** được tạo tự động từ `src/main/resources/schema.sql` khi máy chủ khởi động lần đầu (`DatabaseManager.initialize()`). File mặc định: `data/chatroom.db`.

### 7.1. Sơ đồ ER (Entity–Relationship)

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

### 7.2. Chi tiết các bảng

| Bảng | Mục đích | Ghi chú |
|---|---|---|
| `users` | Tài khoản người dùng | `username` UNIQUE (COLLATE NOCASE); `password_hash` lưu BCrypt |
| `friendships` | Mối quan hệ bạn bè / lời mời | `status` = PENDING / ACCEPTED / BLOCKED; cặp `(user_id_1, user_id_2)` UNIQUE |
| `conversations` | Hội thoại (riêng/nhóm) | `type` = PRIVATE / GROUP |
| `conversation_members` | Thành viên của hội thoại | PK ghép `(conversation_id, user_id)`; `role` = ADMIN/MEMBER; `last_read_message_id` phục vụ đếm chưa đọc |
| `messages` | Tin nhắn | `msg_type` = TEXT/IMAGE/FILE/VOICE/STICKER/SYSTEM; `is_recalled` đánh dấu thu hồi |
| `attachments` | Tệp đính kèm tin nhắn | `file_path` là đường dẫn trong `server_storage/files` |
| `message_reactions` | Cảm xúc lên tin nhắn | UNIQUE `(message_id, user_id)`; `LIKE/LOVE/HAHA/WOW/SAD/ANGRY` |
| `deleted_messages` | Xoá phía một người (delete for me) | PK ghép `(user_id, message_id)` |

### 7.3. Các index phục vụ truy vấn

```sql
CREATE INDEX idx_messages_conversation ON messages(conversation_id, id);
CREATE INDEX idx_members_user          ON conversation_members(user_id);
CREATE INDEX idx_friendship_users      ON friendships(user_id_1, user_id_2);
CREATE INDEX idx_attachments_message   ON attachments(message_id);
CREATE INDEX idx_reactions_message     ON message_reactions(message_id);
```

### 7.4. Cấu hình kết nối (DatabaseManager)

- `PRAGMA foreign_keys = ON` — bảo đảm toàn vẹn tham chiếu.
- `busy_timeout = 5000` ms — chờ khi có giao tác song song.
- **Journal mode WAL** — cho phép đọc/ghi đồng thời tốt hơn.

### 7.5. Cây thư mục lưu trữ tệp

```
server_storage/
├── files/     # tệp đính kèm hoàn tất (đặt tên UUID_safename)
├── avatars/   # ảnh đại diện
└── tmp/       # tệp `.part` đang upload (dọn khi client ngắt kết nối)
```

Tên tệp lưu trữ dùng `UUID` + tên sạch để tránh trùng và an toàn đường dẫn.

---

## 8. Mô tả chi tiết các thành phần

### 8.1. Gói `common.protocol`

| Lớp | Vai trò | Chi tiết |
|---|---|---|
| `Frame` | Bản ghi khung dữ liệu | `record Frame(FrameType type, byte[] payload)` |
| `FrameType` | Loại khung | `JSON(0x01)`, `BINARY(0x02)`; `fromCode()` chuyển mã→hằng |
| `Packet` | Gói điều khiển tầng ứng dụng | Giữ `type`, `requestId`, `data`; serial hóa bằng Gson (`disableHtmlEscaping`) |
| `PacketType` | Enum các loại gói | ~39 giá trị, nhóm theo chức năng |
| `FramingUtils` | Đóng/giải khung | `writeJson`, `writeBinary`, `writeFrame`, `readFrame`, `readJson`, `decodeBinary`; giới hạn 8 MB |

`FramingUtils` đóng vai trò then chốt **hai phía dùng chung**, đảm bảo client và server luôn nói đúng định dạng với nhau.

### 8.2. Gói `common.model`

| Lớp | Trường quan trọng | Mô tả |
|---|---|---|
| `User` | `id`, `username`, `displayName`, `avatarPath`, `avatarData`, `bio`, `status`, `lastSeen`, `passwordHash` (transient), `relationStatus`, `pendingRequestId` | Người dùng; `avatarData` là ảnh base64 để mọi client hiển thị được |
| `Conversation` | `id`, `type`, `name`, `members`, `adminIds`, `lastMessage`, `unreadCount`, `pinned`, `otherUserId/Avatar/Status` | Hội thoại; `isGroup()`, `displayName()`, `statusText()` |
| `Message` | `id`, `conversationId`, `senderId`, `senderName`, `msgType`, `content`, `replyToId`, `replyPreview`, `recalled`, `attachments`, `reactions`, `readBy`, `delivered` | Tin nhắn; `reactionOf(userId)`, `firstAttachment()` |
| `Attachment` | `id`, `messageId`, `fileName`, `filePath`, `fileSize`, `mimeType`, `durationSec` | Tệp đính kèm |
| `FriendRequest` | `requesterId`, `requesterName`, `targetId`, `targetName`, `status`, `createdAt` | Lời mời kết bạn |
| `Reaction` | `messageId`, `userId`, `userName`, `reactionType` | Cảm xúc |

> Lưu ý thiết kế: `passwordHash` được khai báo `transient` để Gson **không** tuần tự hóa mật khẩu ra mạng — chỉ gửi kèm khi nội bộ cần (và hiện tại không gửi ra ngoài).

### 8.3. Gói `common.util`

| Lớp | Vai trò |
|---|---|
| `Constants` | Hằng số toàn cục: `DEFAULT_PORT=8888`, `CHUNK_SIZE=32KB`, `MAX_FILE_SIZE=25MB`, `HEARTBEAT_INTERVAL_SECONDS=10`, `HEARTBEAT_TIMEOUT_SECONDS=35`, `HISTORY_PAGE_SIZE=100`; đường dẫn data/storage/download theo property hệ thống |
| `FileUtils` | Định dạng dung lượng, làm sạch tên tệp, tạo tên lưu trữ duy nhất, nhận diện kiểu MIME, phân loại icon tệp, tạo thư mục |
| `DateTimeUtils` | Chuyển đổi thời gian SQL ↔ `Instant`; định dạng tương đối ("Vừa xong", "5 phút", "Hôm qua"...), thời gian đầy đủ, `lastSeen` |
| `AudioRecorderUtil` | Ghi âm micro ra file WAV (16 kHz, mono, 16-bit PCM); kiểm tra micro sẵn sàng; ghi/dừng/huỷ; thời lượng |
| `AvatarDataUtil` | Đọc ảnh đại diện (≤2 MB) và nhúng thành `data:mime;base64,...` vào `User`/`FriendRequest` để client hiển thị không phụ thuộc đường dẫn server |

### 8.4. Máy chủ — gói `core`

#### TcpServer
- Lớp trung tâm của máy chủ. Khởi tạo toàn bộ DAO + Service + thread pool.
- `start()`: mở `ServerSocket` (backlog 100, `setReuseAddress`), tạo `Executors.newCachedThreadPool` cho các `ClientHandler`, khởi động `HeartbeatMonitor`, chạy vòng lặp `accept`.
- `acceptLoop()`: chấp nhận socket mới → tạo `ClientHandler` → thêm vào `ConnectionManager` → nộp vào thread pool.
- `stop()`: đóng server socket, đóng mọi kết nối, dừng heartbeat và thread pool.
- `kick(handler)`: gửi `KICKED` rồi đóng kết nối (dùng cho quản trị viên).
- `stats()`: trả `ServerStats(port, running, totalUsers, onlineClients, activeGroups, totalMessages, startedAt)`.
- `log(...)`: phát sự kiện nhật ký tới các listener (ServerMonitorFrame) — mô hình observer.

#### ClientHandler (implements Runnable)
- Mỗi kết nối một handler; chạy trong thread của pool.
- Đọc vòng lặp: `FramingUtils.readFrame` → nếu JSON gọi `handlePacket`, nếu binary gọi `FileTransferService.handleChunk`.
- `handlePacket` dùng `switch` trên `PacketType` để điều hướng tới các service; bắt lỗi `ServiceException` → trả `ERROR` cho client.
- Đảm bảo mọi yêu cầu có dữ liệu đều yêu cầu đã đăng nhập (`requireAuth()`).
- `close()` được gọi một lần (AtomicBoolean) khi đóng kết nối.

#### ConnectionManager
- Quản lý tập kết nối: `CopyOnWriteArraySet<ClientHandler>` và `ConcurrentHashMap<Long, ClientHandler>` (userId → handler).
- `authenticate(handler, user)` dùng `putIfAbsent` để **đảm bảo 1 tài khoản chỉ ở 1 kết nối**.
- Các thao tác gửi: `sendToUser`, `sendToUsers`, `broadcast` (chỉ tới handler đã xác thực).

#### HeartbeatMonitor
- Chạy mỗi 5 giây, quét mọi handler, đóng kết nối nào `now - lastActivity > 35s`.

#### OutboundSenderQueue (server)
- Luồng ghi duy nhất cho mỗi kết nối (xem 6.7).

### 8.5. Máy chủ — gói `service`

#### AuthService
- `register`: kiểm tra username (regex `[a-zA-Z0-9_.]{3,32}`), password ≥ 6 ký tự, tên ≤ 50 ký tự; băm BCrypt cost 12; chống trùng username.
- `login`: tra username (NOCASE), `BCrypt.checkpw`, chống đăng nhập khi đang online.
- `markOnline` / `goOffline`: cập nhật status DB và broadcast `USER_STATUS_CHANGED` tới bạn bè.
- `updateProfile`: cập nhật tên, tiểu sử (≤180), trạng thái; broadcast `PROFILE_UPDATED`.
- `broadcastProfile`: gửi hồ sơ mới cho mọi client đang online (để avatar/tên đồng bộ).

#### FriendService
- `search`: tìm theo username/tên, kèm `relationStatus` và `pendingRequestId`.
- `onlineUsers`: trả danh sách người đang trực tuyến (từ `ConnectionManager.authenticatedSnapshot()`), sắp xếp bạn bè lên trước.
- `sendRequest` / `respond`: gửi/xử lý lời mời kết bạn; thông báo `FRIEND_DATA` cho cả hai phía.
- `dataPacket(userId)`: tạo gói `FRIEND_DATA` gồm bạn bè + lời mời đến/đi.

#### ChatService (service phức tạp nhất)
- `createPrivate`: chỉ tạo hội thoại 1–1 khi **hai người đã là bạn bè**; tái sử dụng hội thoại có sẵn.
- `createGroup`: cần ≥ 2 thành viên khác, phải là bạn bè của người tạo; tạo tin nhắn hệ thống; người tạo là ADMIN.
- `sendMessage`: kiểm tra thành viên, loại tin nhắn (chặn SYSTEM tự gửi), độ dài ≤ 10.000; lưu DB rồi `broadcastMessage`.
- `broadcastMessage`: gửi `MESSAGE_NEW` tới mọi thành viên; gửi `MESSAGE_DELIVERED` cho người gửi với các thành viên đang online.
- `history`: phân trang theo `beforeId`, giới hạn tối đa 200/tối thiểu theo `HISTORY_PAGE_SIZE`.
- `recall`: chỉ người gửi; cập nhật `is_recalled`, broadcast `MESSAGE_UPDATED(recalled=true)`.
- `deleteForMe`: thêm vào bảng `deleted_messages`, chỉ gửi `MESSAGE_DELETE` cho chính người xoá.
- `react`: chỉ 6 loại cảm xúc; toggle nếu trùng; broadcast `REACTION_UPDATED`.
- `typing` / `readReceipt`: broadcast `TYPING` / `READ_RECEIPT` cho các thành viên khác.
- `forward`: kiểm tra thành viên cả 2 hội thoại, sao chép nội dung (và attachment nếu có).
- `updateGroup`: RENAME/ADD/KICK/LEAVE với kiểm tra quyền ADMIN; khi admin rời sẽ **tự chuyển quyền** cho thành viên còn lại; nhóm rỗng bị xoá.

#### FileTransferService
- `handleStart`: kiểm tra transferId, dung lượng ≤ 25 MB (avatar ≤ 2 MB), thành viên hội thoại; tạo `UploadSession` ghi vào `server_storage/tmp/<id>.part`.
- `handleChunk`: kiểm tra **thứ tự offset**, dung lượng vượt mức; ghi chunk; gửi `FILE_PROGRESS` định kỳ (mỗi 10 chunk).
- `handleEnd`: kiểm tra đủ dung lượng, di chuyển vào `files/` (hoặc `avatars/`), tạo message+attachment (hoặc cập nhật avatar).
- `handleDownload`: kiểm tra thành viên, gửi `FILE_DOWNLOAD_START`, stream theo chunk 32 KB từ luồng riêng (`downloadExecutor`, 3 thread).
- `cleanup`: khi client ngắt kết nối, đóng & xoá mọi upload đang dở của handler đó.

### 8.6. Máy chủ — gói `dao`

| Lớp | Vai trò |
|---|---|
| `DatabaseManager` | Quản lý kết nối SQLite; tự chạy `schema.sql`; cấu hình WAL, FK, busy timeout |
| `UserDAO` | CRUD người dùng, tìm kiếm, cập nhật status/profile/avatar, `countAll()` |
| `FriendDAO` | Lời mời, bạn bè, trạng thái quan hệ (`relation`, `areFriends`, `pendingRequestId`) |
| `ConversationDAO` | Hội thoại & thành viên (tạo, tìm, thành viên, admin, đọc, pin, xoá nhóm rỗng) |
| `MessageDAO` | Lưu/đọc tin nhắn, lịch sử, chưa đọc, thu hồi, xoá cho tôi, reaction, `markRead`, attachment info |

Điểm chung: **mọi truy vấn đều dùng `PreparedStatement`**, giao tác dùng `setAutoCommit(false)` + `commit/rollback` cho các thao tác nhiều bước (tạo hội thoại + thành viên; lưu message + attachment).

### 8.7. Máy chủ — gói `ui`

`ServerMonitorFrame`: cửa sổ **Bảng điều khiển máy chủ** Swing với:
- Ô nhập cổng (mặc định 8888), nút Khởi động/Dừng máy chủ.
- 4 thẻ chỉ số (`MetricCard`): Tổng người dùng, Máy khách trực tuyến, Nhóm hoạt động, Tin nhắn đã gửi.
- Bảng `JTable` liệt kê kết nối (IP, cổng, tên, trạng thái, thời gian kết nối) kèm nút **Ngắt kết nối** (kick).
- Khung nhật ký mạng (`JTextPane`) với bộ lọc INFO/PACKET/FILE/ERROR, nhật ký màu theo mức.
- Nhận nhật ký qua `addLogListener` (observer) và cập nhật qua `SwingUtilities.invokeLater`.

### 8.8. Client — gói `network`

#### TcpClient
- `connect(host, port, listener)`: mở socket (timeout 5s kết nối, `setTcpNoDelay`, `setKeepAlive`, `setSoTimeout(60s)`), khởi động luồng đọc + heartbeat.
- `readLoop`: đọc frame; xử lý `PONG`, `FILE_PROGRESS`, gói tải xuống; còn lại chuyển cho `PacketListener.onPacket`.
- `heartbeatTick`: gửi `PING` mỗi 10s; nếu quá 35s không có `PONG` → tự ngắt kết nối.
- `uploadFile`: luồng upload riêng; gửi `FILE_START`, đọc file và gửi chunk binary 32 KB kèm `offset`, sau đó `FILE_END`; báo tiến trình qua callback.
- `downloadAttachment`: kiểm tra bộ nhớ đệm `~/.zalochat/cache`; nếu thiếu thì gửi `FILE_DOWNLOAD`, nhận chunk và ghi `.part`, hoàn tất → lưu cache hoặc `~/Downloads/ZaloChat`.
- Quản lý callback upload/download bằng `ConcurrentHashMap` theo `transferId`.

#### OutboundSenderQueue (client)
- Cùng kiến trúc single-writer như phía server, luồng tên `client-writer`.

#### PacketListener (interface)
- `onPacket`, `onDisconnected`, và các method default cho tải xuống — được `LoginFrame` / `MainChatFrame` triển khai.

### 8.9. Client — gói `state`

`ClientSession` là **bộ nhớ trạng thái** phía client (không đụng GUI), giúp:
- Lưu hội thoại, tin nhắn, bạn bè, lời mời, người trực tuyến.
- Gộp lịch sử phân trang (dedupe theo id, giữ thứ tự tăng dần).
- Đếm tin chưa đọc, sắp xếp hội thoại (pin trước → hoạt động mới nhất).
- Tracking reaction, thu hồi/xoá, "đã gửi/đã nhận/đã xem", trạng thái đang soạn tin (tự hết hạn sau 4 giây).
- Đồng bộ trạng thái bạn bè từ danh sách hoạt động; cập nhật hồ sơ lan toả tới hội thoại & tin nhắn.

### 8.10. Client — gói `ui`

| Thành phần | Vai trò |
|---|---|
| `LoginFrame` | Màn hình đăng nhập 2 cột: bảng thương hiệu (gradient) + form đăng nhập/đăng ký (CardLayout); ô host:port; nhận `LOGIN_RESULT` → mở `MainChatFrame` |
| `RegisterPanel` | Form đăng ký với kiểm tra đầu vào, thông báo thành công/lỗi |
| `MainChatFrame` | Cửa sổ chính 3 cột kiểu Zalo: thanh điều hướng (nav rail) + danh sách hội thoại/bạn bè/hoạt động/cài đặt + khung chat; xử lý gần như toàn bộ nghiệp vụ giao diện (~2.000 dòng) |
| `UiTheme` | Trung tâm giao diện: FlatLaf sáng/tối (lưu bằng `Preferences`), bảng màu (`ACCENT=#0068FF`), font, style nút/input, palette màu |
| `components/ChatBubblePanel` | Bong bóng chat bo tròn, gradient cho tin của mình, emoji reaction, sticker, reply preview, menu ngữ cảnh (reply/react/recall/delete/forward/download) |
| `components/ConversationItemPanel` | Một dòng hội thoại trong danh sách (avatar, tên, tin cuối, thời gian, badge chưa đọc, ghim) |
| `components/AvatarUtil` | Tạo/gán avatar (chữ cái đầu + màu ngẫu nhiên) |
| `components/RoundedPanel` | Panel nền bo góc |
| `components/EmojiPickerPopup` | Popup chọn emoji |
| `components/ImageViewerDialog` | Xem ảnh phóng to |
| `components/VoicePlayerWidget` | Nút phát tin nhắn thoại với thanh tiến trình |
| `dialogs/*` | `AddFriendDialog`, `CreateGroupDialog`, `GroupInfoDialog`, `ProfileDialog` |

## 9. Luồng hoạt động của hệ thống

### 9.1. Luồng đăng nhập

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

### 9.2. Luồng gửi tin nhắn, nhận và đọc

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
    S-->>A: MESSAGE_NEW {message} (ack)
    S-->>B: MESSAGE_NEW {message}
    B->>B: Hiển thị + tăng unread
    B->>S: READ_RECEIPT {conversationId, messageId}
    S->>DB: Cập nhật last_read_message_id
    S-->>A: READ_RECEIPT {messageId, userId}
    A->>A: Đánh dấu "Đã xem"
```

### 9.3. Luồng truyền tệp (upload + download)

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

### 9.4. Luồng kết bạn

1. Client A gửi `FRIEND_REQUEST {targetUserId}`.
2. Server kiểm tra không phải chính mình, chưa có lời mời/bạn bè → INSERT bản ghi `friendships` trạng thái `PENDING`.
3. Server gửi `FRIEND_DATA` cho cả A (thấy "lời mời đã gửi") và B (thấy "lời mời đến").
4. Client B gửi `FRIEND_RESPOND {requestId, accept:true}` → server cập nhật `ACCEPTED`, gửi `FRIEND_DATA` cho cả hai.
5. Từ nay cả hai thuộc danh sách bạn bè; có thể tạo hội thoại 1–1.

### 9.5. Luồng tạo & quản lý nhóm

1. `GROUP_CREATE {name, memberIds}` → server kiểm tra ≥2 bạn bè hợp lệ → tạo `conversations` + `conversation_members` (người tạo = ADMIN).
2. Gửi tin nhắn hệ thống và broadcast `CONVERSATION_NEW` cho mọi thành viên.
3. `GROUP_UPDATE` với action `RENAME` (admin), `ADD` (admin, chỉ thêm thành viên chưa có), `KICK` (admin, trừ chính mình), `LEAVE` (ai cũng rời được; admin rời → tự chuyển quyền; nhóm rỗng → xoá).

### 9.6. Cách hai người dùng "tìm thấy nhau"

1. Mỗi người mở client riêng, cùng trỏ về một máy chủ.
2. Mở tab **Hoạt động** để xem ai đang trực tuyến → có thể **Kết bạn** hoặc **Nhắn tin** ngay.
3. Hoặc mở **Danh bạ** → nút **Kết bạn** → nhập tên/username → gửi lời mời.
4. Người nhận thấy lời mời trong **Lời mời kết bạn** → chấp nhận → bắt đầu chat 1–1, tạo nhóm.

> Lưu ý: máy chủ chỉ cho phép tạo hội thoại 1–1 **giữa hai người đã là bạn bè**.

---

## 10. Xử lý đồng thời & an toàn luồng

### 10.1. Mô hình luồng của máy chủ

| Luồng | Mục đích |
|---|---|
| `tcp-accept` | Vòng lặp `accept()`, nhận kết nối mới |
| `client-handler` (đa luồng, `newCachedThreadPool`) | Mỗi kết nối một luồng đọc/điều phối (`ClientHandler.run()`) |
| `server-writer` (mỗi kết nối) | Luồng ghi duy nhất (`OutboundSenderQueue`) |
| `heartbeat-monitor` | Quét & đóng kết nối quá giới hạn (mỗi 5s) |
| `file-downloader` (fixed pool 3) | Stream tệp tải xuống tới các client |
| `kick-client` | Đóng kết nối sau khi đã gửi `KICKED` |

### 10.2. Mô hình luồng của client

| Luồng | Mục đích |
|---|---|
| `client-reader` | Đọc frame từ server, phân phối sự kiện |
| `client-writer` | Luồng ghi duy nhất (`OutboundSenderQueue`) |
| `client-heartbeat` | Gửi PING định kỳ |
| `client-upload` (cached pool) | Gửi file theo chunk |

### 10.3. Các kỹ thuật an toàn luồng đã dùng

1. **Single writer** cho mỗi socket → `DataOutputStream` chỉ bị một luồng ghi, không đan xen byte.
2. **Cấu trúc đồng thời**: `ConcurrentHashMap`, `CopyOnWriteArraySet`, `LinkedBlockingQueue`, `AtomicBoolean`.
3. **Đăng ký tài khoản một chỗ**: `ConnectionManager.authenticate` dùng `putIfAbsent` — chỉ một kết nối thắng; kết nối cũ bị từ chối đăng nhập.
4. **Đồng bộ phiên upload**: `FileTransferService.handleChunk` dùng `synchronized(session)` và kiểm tra offset liên tục — đảm bảo chunk không ghi lệch.
5. **Cập nhật giao diện Swing từ luồng mạng** luôn qua `SwingUtilities.invokeLater(...)` để tránh lỗi EDT (Event Dispatch Thread).
6. **Giao tác DB**: `setAutoCommit(false)` + `commit/rollback` cho các thao tác nhiều bước; `busy_timeout=5000` + journal WAL giảm khoá chết.
7. **Đóng idempotent**: `ClientHandler.close()` dùng `compareAndSet` để chỉ đóng một lần; `OutboundSenderQueue.close()` dùng `AtomicBoolean` + poison pill.

## 11. Bảo mật & ràng buộc dữ liệu

### 11.1. Bảo mật

| Biện pháp | Mô tả |
|---|---|
| Mật khẩu băm | `BCrypt.hashpw(password, BCrypt.gensalt(12))` — salt tự sinh, cost 12 |
| Không lộ mật khẩu | Trường `passwordHash` đánh dấu `transient` (Gson không serial hóa ra mạng) |
| Kiểm tra quyền | `requireMember` trước mọi thao tác trên hội thoại; `requireAuth` trước mọi yêu cầu dữ liệu |
| Chống đăng nhập trùng | `ConnectionManager.authenticate` + kiểm tra `isOnline` trong `login` |
| Vệ sinh tên tệp | `FileUtils.safeFileName` loại bỏ ký tự nguy hiểm (`\ / : * ? " < > |`), giới hạn độ dài |
| Tên lưu trữ duy nhất | UUID + tên sạch, chống ghi đè/trùng |
| Kiểm tra kích thước | Tệp ≤ 25 MB, avatar ≤ 2 MB, tin nhắn ≤ 10.000 ký tự, kiểm tra cả 2 phía |
| Kiểm tra thứ tự chunk | Server từ chối chunk nếu `offset` không khớp hoặc vượt dung lượng khai báo |
| PreparedStatement | Chống SQL injection ở mọi truy vấn |
| Lọc mức chuyển tiếp | `replyToId` phải thuộc cùng hội thoại; `forward` phải là thành viên của cả 2 hội thoại |
| Upload dở dang | `cleanup()` đóng và xoá `.part` khi client ngắt kết nối |

### 11.2. Giới hạn có chủ đích

- Giao thức TCP thuần **không mã hoá TLS** theo yêu cầu bài tập (khi triển khai thật cần bọc `SSLSocket`).
- Chưa có gọi thoại/video thời gian thực; tin nhắn thoại là file WAV gửi qua cơ chế truyền tệp.
- Một tài khoản chỉ đăng nhập ở một nơi tại một thời điểm.

## 12. Danh sách tính năng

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
- [x] Nút **Kết bạn** nổi bật: tìm theo tên/username rồi gửi lời mời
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
- [x] Hiển thị "đang soạn tin…"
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

## 13. Xử lý lỗi & ngoại lệ

### 13.1. Cơ chế

- **`ServiceException`** (checked) dành cho lỗi nghiệp vụ phía server; được `ClientHandler.handlePacket` bắt và trả về gói `ERROR {message}` cho client.
- **Lỗi mạng**: `EOFException`/`SocketException` → coi như client đóng kết nối bình thường; `SocketTimeoutException` → client hiện thông báo mất kết nối.
- **Lỗi không mong đợi** trong xử lý packet → ghi nhật ký `ERROR` và trả `ERROR` chung.
- **Phía client**: các lỗi upload/download được trả về qua callback `onError(message)` và hiển thị bởi UI.

### 13.2. Các thông báo lỗi nghiệp vụ tiêu biểu

- "Tên đăng nhập phải từ 3-32 ký tự..."
- "Mật khẩu phải có ít nhất 6 ký tự"
- "Tên đăng nhập đã tồn tại"
- "Sai mật khẩu"
- "Tài khoản đang được đăng nhập ở nơi khác"
- "Hai bạn cần là bạn bè trước khi trò chuyện"
- "Chỉ người gửi mới có thể thu hồi tin nhắn"
- "Chỉ quản trị viên mới có thể đổi tên nhóm / thêm thành viên / xóa thành viên"
- "Tệp phải có dung lượng từ 1 byte đến 25 MB"
- "Ảnh đại diện tối đa 2 MB"
- "Bạn không thuộc hội thoại này"

### 13.3. Khôi phục lỗi truyền tệp

- Nếu client ngắt kết nối giữa chừng → `FileTransferService.cleanup` xoá phiên và tệp `.part`.
- Nếu chunk gửi sai thứ tự/dung lượng → `fail()` đóng phiên, xoá tệp tạm, thông báo lỗi.
- Khi tải xuống, nếu lỗi ghi → xoá tệp `.part`, gọi `onError`.

---

## 14. Hướng dẫn cài đặt & chạy

### 14.1. Yêu cầu môi trường

- **JDK 21 trở lên** (`java -version`).
- **Không bắt buộc cài Maven toàn hệ thống**: dự án kèm **Maven Wrapper** (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`). Lần chạy đầu, wrapper tự tải Maven 3.9.9 về `~/.m2/wrapper/dists`.
- Môi trường desktop có đồ hoạ (X11/Wayland) để mở Swing.
- Micro và loa nếu muốn dùng tin nhắn thoại.

Kiểm tra nhanh:

```bash
java -version
./mvnw -v
```

### 14.2. Biên dịch

```bash
./mvnw clean compile
```

### 14.3. Chạy máy chủ

Terminal thứ nhất:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
```

Cửa sổ **Bảng điều khiển máy chủ** hiện ra. Cổng mặc định **8888**; có thể đổi trên giao diện rồi bấm **Khởi động**.

### 14.4. Chạy client

Mở terminal thứ hai (mỗi tài khoản thêm một terminal/client):

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Ở màn hình đăng nhập:
1. Giữ `localhost` và cổng `8888` (hoặc nhập IP máy chủ).
2. Chọn **Tạo tài khoản** để đăng ký.
3. Đăng nhập bằng tài khoản vừa tạo.
4. Mở client thứ hai với tài khoản khác để thử chat 1–1, nhóm, gửi tệp, reaction, thu hồi, v.v.

### 14.5. Kiểm thử

```bash
./mvnw test
```

### 14.6. Lưu ý về quyền chạy Wrapper

Nếu `./mvnw` báo `Permission denied`:

```bash
chmod +x mvnw
```

Hoặc chạy trực tiếp: `bash mvnw ...`. Nếu máy đã cài Maven hệ thống, có thể thay `./mvnw` bằng `mvn` trong mọi lệnh. Lần chạy `./mvnw` đầu tiên cần Internet để tải Maven và các thư viện phụ thuộc.

## 15. Hệ thống kiểm thử

### 15.1. Tổng quan

Bộ kiểm thử JUnit 5 gồm **20 test** ở 3 lớp, chia 3 tầng:

| Lớp kiểm thử | Số test | Phạm vi |
|---|---|---|
| `FramingUtilsTest` | 6 | Đơn vị — giao thức frame/packet |
| `ClientSessionTest` | 13 | Đơn vị — bộ nhớ trạng thái client |
| `ChatServerIntegrationTest` | 1 | Tích hợp (end-to-end) trên socket TCP thật |

Kết quả chạy gần nhất (từ `target/surefire-reports/`):

| Test set | Tests | Failures | Errors | Skipped | Time |
|---|---:|---:|---:|---:|---:|
| `ChatServerIntegrationTest` | 1 | 0 | 0 | 0 | 1.788 s |
| `ClientSessionTest` | 13 | 0 | 0 | 0 | 0.076 s |
| `FramingUtilsTest` | 6 | 0 | 0 | 0 | 0.080 s |
| **Tổng** | **20** | **0** | **0** | **0** | — |

### 15.2. `FramingUtilsTest` (protocol)

- `jsonFrameRoundTrip...`: mã hoá/giải mã JSON frame giữ nguyên tiếng Việt, emoji, đối tượng lồng nhau.
- `binaryFrameRoundTrip...`: chunk 32 KB gồm byte nhị phân, metadata (transferId, offset, attachmentId).
- `frameLayoutStartsWithIntLengthThenUnsignedTypeByte`: kiểm tra bố cục 4 byte chiều dài + 1 byte loại.
- `typedPacketAccessorsConvertJsonNumbersAndCollections`: accessor ép kiểu số & collection.
- `rejectsInvalidFrameLengthsAndWrongFrameTypes`: chiều dài frame 0 / nhầm loại frame bị từ chối.
- `userModelSupportsAvatarAndOnlineStatus`: kiểm tra model.

### 15.3. `ClientSessionTest` (state)

Gồm 13 test bao phủ: khởi tạo dữ liệu, sắp xếp bạn bè (online trước), đếm chưa đọc, gộp/dedupe lịch sử, reaction/thu hồi/xoá, biên nhận đã nhận/đã xem, trạng thái soạn tin, lan toả cập nhật hồ sơ, đồng bộ danh sách hoạt động & quan hệ bạn bè, sắp xếp hội thoại (pin → mới nhất), xoá hội thoại.

### 15.4. `ChatServerIntegrationTest` (E2E)

- Khởi động **máy chủ thật** trên cổng random (cổng `0`), dữ liệu vào thư mục tạm (`@TempDir`) qua property `chatapp.data.dir`/`chatapp.storage.dir` để **cô lập** với dữ liệu thật.
- Nối **3 client socket thật** và đẩy/đọc frame theo giao thức thật.
- Kịch bản đầu cuối: đăng ký → đăng nhập 3 tài khoản → tìm kiếm người dùng → danh sách trực tuyến → kết bạn → chat 1–1 → biên nhận đã đọc → typing → reaction → thu hồi → chuyển tiếp → cập nhật hồ sơ → **tải lên/tải xuống tệp** (so khớp byte) → tạo nhóm → tin nhắn nhóm → đổi tên nhóm → kick thành viên → rời nhóm.

---

## 16. Đóng gói & triển khai

### 16.1. Đóng gói JAR

```bash
./mvnw clean package
```

JAR chính nằm ở `target/zalo-chat.jar`. Vì dự án dùng nhiều thư viện ngoài, khi chạy độc lập cần đủ classpath phụ thuộc; cách thuận tiện là dùng `exec:java` (như ở mục 14). Có thể bổ sung plugin `maven-shade-plugin` nếu muốn JAR béo (fat jar) chạy độc lập.

### 16.2. Các thư mục được tạo khi chạy

| Thư mục | Nội dung |
|---|---|
| `data/` | `chatroom.db` (SQLite) |
| `server_storage/files` | tệp đính kèm |
| `server_storage/avatars` | ảnh đại diện |
| `server_storage/tmp` | tệp tạm upload (tự dọn) |
| `~/.zalochat/cache` | bộ nhớ đệm tải xuống của client |
| `~/Downloads/ZaloChat` | nơi lưu tệp người dùng chủ động tải |

### 16.3. File `.gitignore`

`target/`, `data/`, `server_storage/`, các file `*.db`, `*.db-journal/wal/shm`, thư mục IDE (`.idea/`, `.vscode/`), v.v. — dữ liệu chạy thực và kết quả build không commit lên git.

## 17. Cấu hình hệ thống

### 17.1. Thuộc tính hệ thống

| Thuộc tính | Mặc định | Ý nghĩa |
|---|---|---|
| `chatapp.data.dir` | `data` | Thư mục chứa `chatroom.db` |
| `chatapp.storage.dir` | `server_storage` | Thư mục gốc lưu tệp, avatar, tệp tạm phía máy chủ |
| `chatapp.data.dir` (test) | thư mục tạm JUnit | Cô lập dữ liệu kiểm thử |

Ví dụ chạy máy chủ với dữ liệu riêng:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain \
  -Dexec.args="" \
  -Dchatapp.data.dir=/tmp/zalochat-data \
  -Dchatapp.storage.dir=/tmp/zalochat-storage
```

### 17.2. Hằng số quan trọng (`Constants`)

| Hằng | Giá trị | Ý nghĩa |
|---|---:|---|
| `DEFAULT_PORT` | 8888 | Cổng mặc định |
| `CHUNK_SIZE` | 32 KB | Kích thước chunk truyền tệp |
| `MAX_FILE_SIZE` | 25 MB | Giới hạn tệp chat |
| `HEARTBEAT_INTERVAL_SECONDS` | 10 | Chu kỳ PING |
| `HEARTBEAT_TIMEOUT_SECONDS` | 35 | Ngắt khi không hoạt động |
| `HISTORY_PAGE_SIZE` | 100 | Kích thước trang lịch sử |

## 18. Xử lý sự cố

| Hiện tượng | Cách xử lý |
|---|---|
| `Address already in use` | Cổng 8888 đang bận. Đổi cổng trên bảng điều khiển hoặc dừng tiến trình đang dùng cổng |
| Không kết nối được | Kiểm tra máy chủ đã khởi động, đúng IP/cổng, firewall cho phép |
| "Tài khoản đang được đăng nhập ở nơi khác" | Đăng xuất client cũ hoặc chờ heartbeat đóng kết nối cũ |
| Không ghi âm được | Kiểm tra micro, quyền truy cập thiết bị âm thanh |
| Không phát được tin nhắn thoại | Kiểm tra loa và định dạng WAV |
| Giao diện không mở | Cần môi trường desktop; kiểm tra biến `DISPLAY` |
| Dữ liệu cũ ảnh hưởng kiểm thử | Dùng `-Dchatapp.data.dir` trỏ tới thư mục tạm |
| `./mvnw`: Permission denied | `chmod +x mvnw` hoặc `bash mvnw ...` |
| Lần đầu chạy chậm | Wrapper tải Maven + phụ thuộc; cần Internet |

## 19. Đánh giá kết quả & hướng phát triển

### 19.1. Kết quả đạt được

- Đã xây dựng trọn vẹn một ứng dụng chat client–server **hoạt động được qua TCP thuần**, không framework web.
- Hội tụ đủ các kỹ năng lập trình mạng: đóng khung dữ liệu, giao thức ứng dụng tự định nghĩa, xử lý đồng thời, truyền tệp nhị phân, heartbeat, đồng bộ trạng thái theo thời gian thực.
- Giao diện desktop hoàn chỉnh, gần gũi với Zalo, hỗ trợ tiếng Việt và hai chủ đề.
- Có bộ kiểm thử tự động (20 test, gồm test tích hợp end-to-end) và README/tài liệu đầy đủ.
- Tính mở rộng tốt nhờ phân tầng rõ ràng (protocol → service → DAO; network → state → UI).

### 19.2. Hạn chế hiện tại

- Chưa mã hoá TLS trên đường truyền (đúng yêu cầu bài tập dùng TCP thuần).
- Chưa có gọi thoại/video thời gian thực (WebRTC/RTCP); tin nhắn thoại là tệp WAV.
- Không hỗ trợ nhiều phiên đăng nhập cùng lúc cho một tài khoản.
- Lưu trữ tệp đơn giản trên đĩa (chưa có nén, phân đoạn, chống trùng lặp).

### 19.3. Hướng phát triển đề xuất

1. Bọc `SSLServerSocket`/`SSLSocket` để mã hoá toàn bộ luồng dữ liệu.
2. Thêm giao thức **WebSocket/STOMP** hoặc duy trì TCP nhưng hỗ trợ **nhiều thiết bị** cho một tài khoản.
3. Hỗ trợ **gọi thoại/video** thời gian thực (UDP/RTP) và phát lại tin nhắn thoại streaming.
4. Tìm kiếm tin nhắn toàn cục, phân trang hiệu quả hơn, đánh dấu "chưa đọc" ở cấp nhóm lớn.
5. Xây dựng **client web/mobile** tái sử dụng giao thức; triển khai RMI/JMX hoặc REST API riêng cho quản trị.
6. Thêm mã hoá đầu cuối (E2E) cho nội dung tin nhắn.

## 20. Phụ lục

### 20.1. Bảng ánh xạ gói tin ↔ luồng server

| PacketType (client → server) | Xử lý tại | Gói phản hồi/kết quả |
|---|---|---|
| `REGISTER` | AuthService.register | `REGISTER_RESULT` |
| `LOGIN` | AuthService.login | `LOGIN_RESULT` + `USER_STATUS_CHANGED` |
| `LOGOUT` | ClientHandler | đóng kết nối |
| `PROFILE_UPDATE` | AuthService.updateProfile | `PROFILE_UPDATED` |
| `USER_SEARCH` | FriendService.search | `USER_SEARCH_RESULT` |
| `USER_ONLINE` | FriendService.onlineUsers | `USER_ONLINE_RESULT` |
| `FRIEND_REQUEST` | FriendService.sendRequest | `FRIEND_DATA` (2 phía) |
| `FRIEND_RESPOND` | FriendService.respond | `FRIEND_DATA` (2 phía) |
| `CONVERSATION_CREATE` | ChatService.createPrivate | `CONVERSATION_CREATED` + `CONVERSATION_NEW` |
| `GROUP_CREATE` | ChatService.createGroup | `CONVERSATION_CREATED` + `CONVERSATION_NEW` |
| `GROUP_UPDATE` | ChatService.updateGroup | `GROUP_UPDATED` / `CONVERSATION_NEW` |
| `GROUP_LEAVE` | ChatService.updateGroup(LEAVE) | `GROUP_UPDATED` + `CONVERSATION_NEW` |
| `MESSAGE_SEND` | ChatService.sendMessage | `MESSAGE_NEW` (ack + broadcast) + `MESSAGE_DELIVERED` |
| `MESSAGE_HISTORY` | ChatService.history | `MESSAGE_HISTORY_RESULT` |
| `MESSAGE_RECALL` | ChatService.recall | `MESSAGE_UPDATED` |
| `MESSAGE_DELETE` | ChatService.deleteForMe | `MESSAGE_DELETE` |
| `MESSAGE_FORWARD` | ChatService.forward | `MESSAGE_NEW` (ack) |
| `REACTION_SET` | ChatService.react | `REACTION_UPDATED` |
| `TYPING` | ChatService.typing | `TYPING` (broadcast) |
| `READ_RECEIPT` | ChatService.readReceipt | `READ_RECEIPT` (broadcast) |
| `FILE_START` / `BINARY` / `FILE_END` | FileTransferService | `FILE_PROGRESS`, `MESSAGE_NEW` |
| `FILE_DOWNLOAD` | FileTransferService | `FILE_DOWNLOAD_START`, `BINARY` chunks, `FILE_DOWNLOAD_END` |

### 20.2. Bảng thuật ngữ

| Thuật ngữ | Giải nghĩa |
|---|---|
| Frame | Khung dữ liệu trên đường truyền (tiền tố độ dài + loại + payload) |
| Packet | Gói điều khiển tầng ứng dụng (JSON) bên trong frame |
| Chunk | Khối 32 KB khi truyền tệp |
| Heartbeat | Gói PING/PONG giữ kết nối sống |
| payload | Phần dữ liệu thực bên trong frame |
| DAO | Data Access Object — lớp truy cập dữ liệu |
| EDT | Event Dispatch Thread — luồng duy nhất cập nhật Swing |

### 20.3. Tác giả & mục đích

Đồ án môn **Lập trình mạng (CK-LTM)**: xây dựng ứng dụng chatroom client–server bằng Java với giao thức TCP tự định nghĩa, truyền tệp theo chunk, xử lý đồng thời và giao diện desktop hoàn chỉnh.

---

*Báo cáo được tổng hợp từ mã nguồn, README, `pom.xml`, `schema.sql` và kết quả kiểm thử của dự án.*
