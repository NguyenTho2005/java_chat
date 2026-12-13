# ZaloChat TCP — Hướng dẫn chạy và sử dụng

Tài liệu thao tác nhanh cho ứng dụng chat **Java 21 + TCP socket thuần + Swing + SQLite**.

- Kiến trúc, giao thức, thiết kế: xem [`README.md`](README.md)
- Báo cáo đồ án: xem [`BAO_CAO_DO_AN.md`](BAO_CAO_DO_AN.md)
- Cập nhật: **14/12/2026** — đã kiểm chứng `./mvnw compile` và `./mvnw test` (20/20 test pass) trên Java 21 / Maven Wrapper 3.9.9.

---

## Mục lục

1. [Chạy nhanh](#1-chạy-nhanh)
2. [Yêu cầu môi trường](#2-yêu-cầu-môi-trường)
3. [Chạy máy chủ và client](#3-chạy-máy-chủ-và-client)
4. [Hướng dẫn sử dụng client](#4-hướng-dẫn-sử-dụng-client)
5. [Bảng điều khiển máy chủ](#5-bảng-điều-khiển-máy-chủ)
6. [Kịch bản demo 5–10 phút](#6-kịch-bản-demo-510-phút)
7. [Dữ liệu và cấu hình](#7-dữ-liệu-và-cấu-hình)
8. [Lệnh hữu ích](#8-lệnh-hữu-ích)
9. [Lỗi thường gặp](#9-lỗi-thường-gặp)
10. [Giới hạn đã biết](#10-giới-hạn-đã-biết)

---

## 1. Chạy nhanh

Mở **2 terminal** tại thư mục dự án:

```bash
cd /home/tho/Documents/23IT265_NguyenXuanTho_DAMH/Chatroom
```

**Terminal 1 — máy chủ:**

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
```

Cửa sổ **Bảng điều khiển máy chủ ZaloChat** hiện ra → bấm **Khởi động máy chủ**
(cổng mặc định **8888**).

**Terminal 2 — client:**

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Ở màn hình đăng nhập: giữ `localhost` + `8888` → bấm **Tạo tài khoản** để đăng ký
→ quay lại đăng nhập.

> Mỗi client cần một terminal riêng. Mỗi tài khoản chỉ đăng nhập được ở **một** client
> tại một thời điểm.

---

## 2. Yêu cầu môi trường

| Thành phần | Yêu cầu |
|---|---|
| JDK | **21 trở lên** (`java -version`) |
| Maven | Không bắt buộc — dự án có sẵn Maven Wrapper `./mvnw` (tự tải Maven 3.9.9 lần đầu) |
| Màn hình | Môi trường desktop X11/Wayland để mở giao diện Swing |
| Âm thanh | Micro + loa nếu dùng tin nhắn thoại |
| Mạng | Lần chạy đầu cần Internet để tải thư viện Maven |

Kiểm tra nhanh:

```bash
java -version
./mvnw -v
```

Nếu `./mvnw` báo `Permission denied`:

```bash
chmod +x mvnw
# hoặc chạy: bash mvnw ...
```

---

## 3. Chạy máy chủ và client

### 3.1. Biên dịch lần đầu

```bash
./mvnw clean compile
```

### 3.2. Chạy máy chủ

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain
```

- Cửa sổ bảng điều khiển hiện IP, cổng, số người dùng, kết nối, nhật ký mạng.
- Bấm **Khởi động máy chủ** để mở cổng. Trạng thái chuyển thành
  `● Máy chủ đang chạy trên cổng 8888`.
- Có thể đổi cổng **trước khi** khởi động; khi máy chủ đang chạy, ô cổng bị khoá.
- Cơ sở dữ liệu `data/chatroom.db` và thư mục `server_storage/` được tạo tự động
  ở lần chạy đầu (nếu chưa có).

### 3.3. Chạy client

Mỗi client mở một terminal:

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain
```

Ở màn hình đăng nhập:

| Trường | Giá trị |
|---|---|
| Máy chủ | `localhost` (hoặc IP máy chủ nếu chạy khác máy) |
| Cổng | `8888` (hoặc cổng đã đổi trên bảng điều khiển) |
| Tên đăng nhập | Tài khoản đã đăng ký |
| Mật khẩu | Mật khẩu đã đăng ký |

Nút 🌙 / ☀ ở góc màn hình đăng nhập để đổi giao diện sáng/tối.

### 3.4. Đóng gói JAR (tuỳ chọn)

```bash
./mvnw clean package
```

Tạo `target/zalo-chat.jar`. **JAR này không tự chạy độc lập** vì chưa gộp thư viện
phụ thuộc — vẫn chạy bằng `exec:java` như trên.

---

## 4. Hướng dẫn sử dụng client

### 4.1. Đăng ký tài khoản

1. Ở màn hình đăng nhập, bấm **Tạo tài khoản** / **Đăng ký ngay**.
2. Nhập:
   - **Tên đăng nhập**: 3–32 ký tự, chỉ gồm chữ, số, dấu chấm (`.`) hoặc gạch dưới (`_`).
   - **Mật khẩu**: tối thiểu 6 ký tự.
   - **Nhập lại mật khẩu**: phải khớp.
   - **Tên hiển thị**: không được để trống.
3. Bấm **Tạo tài khoản**. Thành công sẽ quay về màn hình đăng nhập với tên đăng nhập
   được điền sẵn.
4. Đăng nhập bằng tài khoản vừa tạo.

> Không có tài khoản mặc định. Nếu không biết mật khẩu của tài khoản cũ trong
> `data/chatroom.db`, hãy đăng ký tài khoản mới hoặc đặt lại dữ liệu (mục 7.4).

### 4.2. Đăng nhập và giao diện chính

Sau khi đăng nhập, cửa sổ chính có 3 cột kiểu Zalo:

- **Cột trái** — thanh điều hướng:
  - **Tin nhắn**: danh sách hội thoại, tìm kiếm, số tin chưa đọc, nút `+` tạo nhóm.
  - **Danh bạ**: bạn bè, lời mời kết bạn, tìm/kết bạn.
  - **Hoạt động**: những người đang trực tuyến trên máy chủ.
  - **Cài đặt**: hồ sơ, đổi giao diện sáng/tối, thông tin kết nối, đăng xuất.
  - **Đăng xuất**: xác nhận rồi thoát về màn hình đăng nhập.
- **Cột giữa**: danh sách hội thoại hoặc nội dung tab đang chọn.
- **Cột phải**: cửa sổ trò chuyện.

Thanh trạng thái dưới cùng hiển thị `● Đã kết nối • host:port` và các thông báo tạm thời
(đang gửi tệp, đã lưu tệp, mất kết nối…).

### 4.3. Kết bạn

**Gửi lời mời:**

1. Mở tab **Danh bạ**.
2. Bấm **Kết bạn** (hoặc **＋ Tìm và kết bạn**).
3. Nhập tên hiển thị hoặc tên đăng nhập → chọn người dùng → gửi lời mời.
4. Nút trạng thái quan hệ hiển thị: **Kết bạn** / **Đã gửi** / **Nhắn tin**.

**Nhận lời mời:**

1. Người nhận mở tab **Danh bạ** → mục **Lời mời kết bạn (n)**.
2. Bấm **Chấp nhận** hoặc **Từ chối**.
3. Sau khi chấp nhận, hai người xuất hiện trong danh sách bạn bè của nhau.

**Từ tab Hoạt động:**

- Tab **Hoạt động** liệt kê người đang trực tuyến, trạng thái `Trực tuyến` / `Đang bận`
  và quan hệ bạn bè.
- Tự làm mới mỗi **12 giây** khi tab đang mở; có nút **Làm mới**.
- Có thể **Kết bạn** hoặc **Nhắn tin** ngay từ danh sách này.

> Máy chủ chỉ cho phép tạo hội thoại 1–1 giữa hai người **đã là bạn bè**.
> Hãy kết bạn trước khi nhắn tin.

### 4.4. Chat 1–1

1. Chọn hội thoại ở cột giữa, hoặc từ **Danh bạ** / **Hoạt động** bấm **Nhắn tin**.
2. Gõ nội dung vào ô nhập:
   - **Enter** — gửi tin nhắn.
   - **Shift + Enter** — xuống dòng.
   - Hoặc bấm nút **Gửi**.
3. Tin nhắn hiện ngay trong cửa sổ chat; người kia thấy số tin chưa đọc trên hội thoại.

Các nút cạnh ô nhập:

| Nút | Chức năng | Giới hạn |
|---|---|---|
| 🖼 | Gửi hình ảnh | JPG/PNG/GIF/WEBP, tối đa **25 MB** |
| 📎 | Gửi tệp tin | Mọi loại tệp, tối đa **25 MB** |
| 😊 | Cảm xúc & nhãn dán | Emoji chèn vào ô nhập; 8 sticker PNG |
| 🎙 / ⏹ | Ghi tin nhắn thoại | WAV mono 16 kHz; bấm 🎙 để bắt đầu, ⏹ để gửi |
| Gửi | Gửi tin nhắn văn bản | — |

**Tin nhắn thoại:** bấm 🎙, nói, bấm ⏹ để gửi. Nếu máy không có micro, ứng dụng báo
`Không tìm thấy micro trên thiết bị của bạn.`

**Ảnh đại diện:** vào **Cài đặt** → **Chỉnh sửa hồ sơ** → **Đổi ảnh đại diện**
(JPG/PNG, tối đa **2 MB**). Ảnh được đồng bộ tới bạn bè và thành viên nhóm.

### 4.5. Trả lời, cảm xúc, chuyển tiếp, thu hồi, xoá

Di chuột lên một tin nhắn để hiện thanh thao tác:

| Thao tác | Biểu tượng | Ghi chú |
|---|---|---|
| Trả lời | ↩ | Trích tin nhắn gốc phía trên ô nhập; bấm **Hủy trả lời** để bỏ |
| Cảm xúc | 😊 | 👍 Thích, ❤️ Yêu thích, 😂 Haha, 😮 Ngạc nhiên, 😢 Buồn, 😡 Phẫn nộ |
| Chuyển tiếp | ➦ | Chọn một hoặc nhiều hội thoại đích |
| Thu hồi | ↺ | Chỉ với tin nhắn của chính mình; mọi người thấy `Tin nhắn đã được thu hồi` |
| Xoá phía tôi | 🗑 | Chỉ ẩn ở phía bạn; người khác vẫn thấy |

**Trạng thái tin nhắn** dưới bong bóng chat của bạn:

- **Đã gửi** — máy chủ đã nhận.
- **Đã nhận** — người nhận đã nhận.
- **Đã xem** — người nhận đã mở hội thoại.

**Đang soạn tin…** hiện ở đầu cửa sổ chat khi người kia đang gõ.

### 4.6. Tìm kiếm và lịch sử

- **Tìm cuộc trò chuyện**: ô `Tìm cuộc trò chuyện...` ở tab **Tin nhắn**.
- **Tìm bạn bè**: ô `Tìm bạn bè hoặc tên đăng nhập...` ở tab **Danh bạ** (lọc danh sách bạn bè hiện có).
- **Tìm trong cuộc trò chuyện**: bấm biểu tượng tìm kiếm ở phần đầu cửa sổ chat,
  nhập `Nhập nội dung cần tìm...` để lọc tin nhắn đang hiển thị.
- **Tải lịch sử**: mỗi lần mở hội thoại tải **100 tin nhắn** gần nhất; cuộn lên gần đỉnh
  để tải thêm 100 tin cũ hơn, vị trí cuộn được giữ nguyên.

### 4.7. Nhóm chat

**Tạo nhóm:**

1. Tab **Tin nhắn** → bấm nút **+** ở góc phải tiêu đề.
2. Nhập tên nhóm, chọn **ít nhất 2 người bạn**.
3. Bấm **Tạo nhóm**. Nhóm xuất hiện trong danh sách hội thoại.

**Quản lý nhóm:**

- Mở nhóm → bấm **Quản lý nhóm** (hoặc biểu tượng thông tin nhóm).
- **Quản trị viên** có thể:
  - **Đổi tên** nhóm.
  - **Thêm thành viên** (chỉ chọn từ bạn bè, người chưa ở trong nhóm).
  - **Xóa** thành viên khác khỏi nhóm.
- Mọi thành viên có thể **Rời khỏi nhóm**.
- Khi trưởng nhóm/quản trị viên rời đi, quyền quản trị được tự chuyển cho thành viên khác.
- Các thay đổi thành viên/tên nhóm sinh **tin nhắn hệ thống** trong nhóm.

### 4.8. Hồ sơ và cài đặt

Vào **Cài đặt**:

- Xem avatar, tên hiển thị, `@username`, trạng thái.
- **Chỉnh sửa hồ sơ**: đổi tên hiển thị, tiểu sử, trạng thái **Trực tuyến** / **Đang bận**, avatar.
- **Chuyển giao diện sáng/tối**.
- Xem máy chủ đang kết nối, giao thức, phiên bản.
- **Đăng xuất** (có xác nhận).

---

## 5. Bảng điều khiển máy chủ

Cửa sổ **Bảng điều khiển máy chủ ZaloChat** gồm:

- **IP / Cổng**: IP máy chủ và ô cổng (mặc định 8888).
- **Khởi động máy chủ / Dừng máy chủ**: bật/tắt lắng nghe TCP.
  Khi dừng, toàn bộ client bị ngắt kết nối.
- **4 thẻ thống kê**:
  - Tổng người dùng
  - Máy khách trực tuyến
  - Nhóm hoạt động
  - Tin nhắn đã gửi
- **Kết nối đang hoạt động**: bảng client đang online. Chọn một dòng → **Ngắt kết nối**
  để kick client đó.
- **Nhật ký mạng**: lọc theo `Tất cả`, `INFO`, `PACKET`, `FILE`, `ERROR`.
- **Footer**: đường dẫn SQLite, thư mục lưu trữ, mô tả khung giao thức.

Đóng cửa sổ khi máy chủ đang chạy sẽ hỏi:
`Máy chủ đang chạy. Dừng máy chủ và thoát?`

---

## 6. Kịch bản demo 5–10 phút

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Terminal 1: chạy `ServerMain`, bấm **Khởi động máy chủ** | Trạng thái xanh, cổng 8888, nhật ký có sự kiện khởi động |
| 2 | Terminal 2: chạy `ClientMain`, đăng ký tài khoản `an` | `Đăng ký thành công`, quay về đăng nhập |
| 3 | Terminal 3: chạy client thứ hai, đăng ký `binh` | Tài khoản thứ hai được tạo |
| 4 | Đăng nhập `an` và `binh` ở hai client | Cả hai thấy nhau trong tab **Hoạt động** |
| 5 | `an` → **Danh bạ** → **Kết bạn** → tìm `binh` → gửi lời mời | Nút chuyển **Đã gửi** |
| 6 | `binh` → **Danh bạ** → **Lời mời kết bạn** → **Chấp nhận** | Hai người thấy nhau trong danh sách bạn bè |
| 7 | `an` bấm **Nhắn tin** với `binh`, gửi `Xin chào` | `binh` thấy số tin chưa đọc; mở hội thoại thấy tin nhắn |
| 8 | `binh` đang gõ trả lời | `an` thấy **đang soạn tin…** |
| 9 | Gửi emoji, sticker, ảnh, tệp, tin nhắn thoại | Tin nhắn hiển thị đúng loại, tải xuống được |
| 10 | Di chuột lên tin nhắn: trả lời, cảm xúc, chuyển tiếp, thu hồi, xoá | Các thao tác cập nhật ở cả hai client |
| 11 | Tab **Tin nhắn** → `+` → tạo nhóm với `an` + `binh`, đổi tên nhóm | Nhóm xuất hiện, có tin nhắn hệ thống |
| 12 | Mở bảng điều khiển máy chủ | Thấy 2 kết nối, số người dùng/nhóm/tin nhắn tăng; thử kick một client |
| 13 | Bấm **Dừng máy chủ** | Các client báo `Mất kết nối tới máy chủ` |

---

## 7. Dữ liệu và cấu hình

### 7.1. Vị trí dữ liệu

| Dữ liệu | Đường dẫn |
|---|---|
| SQLite máy chủ | `data/chatroom.db` |
| Ảnh đại diện, tệp, tệp tạm phía máy chủ | `server_storage/` (`avatars/`, `files/`, `tmp/`) |
| Bộ nhớ đệm tệp phía client | `~/.zalochat/cache` |
| Tệp người dùng chủ động lưu | `~/Downloads/ZaloChat` |

Đường dẫn máy chủ được tính theo **thư mục đang đứng khi chạy lệnh**, nên hãy `cd`
vào thư mục dự án trước khi chạy.

### 7.2. Thuộc tính hệ thống

| Thuộc tính | Mặc định | Ý nghĩa |
|---|---|---|
| `chatapp.data.dir` | `data` | Thư mục chứa `chatroom.db` |
| `chatapp.storage.dir` | `server_storage` | Thư mục gốc lưu tệp/avatar phía máy chủ |

Chạy máy chủ với dữ liệu riêng (không ảnh hưởng dữ liệu demo):

```bash
./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain \
  -Dexec.args="" \
  -Dchatapp.data.dir=/tmp/zalochat-data \
  -Dchatapp.storage.dir=/tmp/zalochat-storage
```

### 7.3. Chạy trong mạng LAN

1. Máy chủ chạy trước, xem IP bằng `hostname -I` (hoặc IP hiện trên bảng điều khiển).
2. Mở firewall cho cổng 8888 nếu cần, ví dụ:
   ```bash
   sudo ufw allow 8888/tcp
   ```
3. Trên client khác máy, nhập IP máy chủ (ví dụ `192.168.1.10`) và cổng `8888`
   thay cho `localhost`.

> Giao thức TCP thuần **không mã hoá TLS** — chỉ dùng trong mạng tin cậy cho mục đích
> học tập/demo.

### 7.4. Đặt lại dữ liệu demo

> ⚠️ **Xoá vĩnh viễn toàn bộ tài khoản, tin nhắn, tệp.** Sao lưu trước nếu cần.

1. Dừng máy chủ và đóng các client.
2. Xoá dữ liệu:
   ```bash
   rm -f data/chatroom.db
   rm -rf server_storage/avatars server_storage/files server_storage/tmp
   rm -rf ~/.zalochat/cache
   ```
3. Chạy lại máy chủ — `schema.sql` được áp dụng và tạo DB rỗng tự động.

Sao lưu nhanh trước khi xoá:

```bash
cp data/chatroom.db ~/chatroom-backup-$(date +%Y%m%d-%H%M).db
```

---

## 8. Lệnh hữu ích

| Mục đích | Lệnh |
|---|---|
| Kiểm tra phiên bản Java/Maven | `java -version` và `./mvnw -v` |
| Biên dịch | `./mvnw clean compile` |
| Chạy 20 test | `./mvnw test` |
| Chạy máy chủ | `./mvnw exec:java -Dexec.mainClass=com.chatapp.server.ServerMain` |
| Chạy client | `./mvnw exec:java -Dexec.mainClass=com.chatapp.client.ClientMain` |
| Đóng gói JAR | `./mvnw clean package` → `target/zalo-chat.jar` |
| Đóng gói bỏ qua test | `./mvnw -DskipTests clean package` |

Bộ test gồm:

- `FramingUtilsTest` — đóng khung nhị phân/JSON.
- `ClientSessionTest` — trạng thái phía client (lịch sử, chưa đọc, reaction, thu hồi…).
- `ChatServerIntegrationTest` — máy chủ thật + 3 client socket thật.

---

## 9. Lỗi thường gặp

| Hiện tượng | Nguyên nhân / cách xử lý |
|---|---|
| `./mvnw: Permission denied` | `chmod +x mvnw` hoặc `bash mvnw ...` |
| `mvn: command not found` | Dùng `./mvnw`, không cần cài Maven toàn hệ thống |
| `Address already in use` | Cổng 8888 đang bận. Đổi cổng trên bảng điều khiển hoặc dừng tiến trình đang dùng cổng (`ss -ltnp \| grep 8888`) |
| Không kết nối được / `Connection refused` | Máy chủ chưa **Khởi động**, sai IP/cổng, firewall chặn |
| `Tài khoản đang được đăng nhập ở nơi khác` | Đăng xuất client cũ, hoặc đợi heartbeat đóng kết nối cũ (tối đa ~35 giây), hoặc kick trên bảng điều khiển |
| Giao diện không mở | Cần môi trường desktop; kiểm tra biến `DISPLAY` |
| `Không tìm thấy micro trên thiết bị` | Kiểm tra micro và quyền truy cập âm thanh của hệ điều hành |
| `Tệp quá lớn` | Giới hạn 25 MB/tệp; avatar tối đa 2 MB |
| Không tạo được chat 1–1 | Hai người chưa là bạn bè — gửi và chấp nhận lời mời kết bạn trước |
| Không thấy ai trong **Hoạt động** | Chỉ hiện người đang online; bấm **Làm mới** hoặc đợi 12 giây |
| `SLF4J: Failed to load class ... StaticLoggerBinder` | Cảnh báo vô hại (logger NOP của SQLite JDBC), bỏ qua |
| Dữ liệu cũ ảnh hưởng test | Chạy test với `-Dchatapp.data.dir` trỏ thư mục tạm |

---

## 10. Giới hạn đã biết

- Không mã hoá TLS (bài tập yêu cầu TCP thuần).
- Không hỗ trợ gọi thoại/video thời gian thực; tin nhắn thoại là tệp WAV gửi qua cơ chế tệp.
- Mỗi tài khoản chỉ đăng nhập một phiên tại một thời điểm.
- Tệp tối đa 25 MB; avatar tối đa 2 MB.
- Lịch sử tải theo trang 100 tin/lần.
- Giao diện chỉ có tiếng Việt.
