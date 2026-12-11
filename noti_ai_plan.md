# Kế Hoạch Dự Án: NotiDigest AI (Android APK)
**Ứng dụng đọc toàn bộ thông báo trong ngày (kèm thời gian chính xác), phân loại Offline-first & Highlight công việc tùy chỉnh, Tóm tắt AI đa nguồn (tự động theo lịch hoặc bấm tay) & Trò chuyện trực tiếp với AI trên điện thoại Android.**

---

## 1. Tổng Quan & Lựa Chọn Công Nghệ

Để đọc thông báo hệ thống ổn định (Zalo, Telegram, Messenger, Gmail, ngân hàng...), chạy nền bền bỉ khi tắt màn hình và xuất file `.apk` cài trực tiếp mượt mà nhất, lựa chọn tối ưu là **Native Android (Kotlin)**:

| Thành phần | Công nghệ đề xuất | Lý do lựa chọn |
| :--- | :--- | :--- |
| **Ngôn ngữ & UI** | **Kotlin + Jetpack Compose + Material 3** | Gọn, hiện đại, hỗ trợ Dark Mode đẹp, tương thích trực tiếp 100% với API thông báo của Android không cần cầu nối native phức tạp. |
| **Đọc thông báo nền** | **`NotificationListenerService`** | Cơ chế chính thống của Android cho phép bắt mọi thông báo (kèm thời gian thực `postTime`) từ tất cả app trên máy. |
| **Database trên điện thoại** | **Room (SQLite cục bộ)** | Toàn bộ lịch sử thông báo, luật Highlight, bản tóm tắt và lịch sử chat lưu ngay trên điện thoại — **riêng tư tuyệt đối**, mở xem offline cực nhanh. |
| **AI đa nguồn (`LlmProvider`)** | **Interface chung hỗ trợ: Gemini (`gemini-2.5-flash`), OpenAI, Groq, OpenRouter & Ollama (Local Wi-Fi)** | Không phụ thuộc duy nhất 1 hãng AI; hỗ trợ các gói miễn phí/siêu rẻ (Gemini, Groq) hoặc chạy AI nội bộ trên máy tính cá nhân (Ollama) theo chuẩn OpenAI-compatible API. |
| **Hẹn giờ tóm tắt tự động** | **Android `WorkManager`** | Tự động tổng hợp bản tin theo khung giờ user chọn (VD: `12:00`, `18:30`) rồi đẩy 1 thông báo gọn, ổn định ngay cả khi app đang đóng. |
| **Lưu cấu hình bảo mật** | **EncryptedSharedPreferences / DataStore** | Lưu API Key, endpoint Ollama, lịch hẹn giờ và cài đặt riêng tư an toàn. |
| **Build & Đóng gói** | **Gradle (`./gradlew assembleDebug` / `assembleRelease`)** | Build trực tiếp ra file `NotiDigestAI.apk` copy sang điện thoại cài ngay. |

---

## 2. Kiến Trúc Xử Lý 2 Tầng (Offline-First → AI Theo Lô)

Học hỏi điểm mạnh tối ưu chi phí và bảo mật từ các dự án mã nguồn mở hàng đầu (`NotiSift`, `Jist`), ứng dụng tách bạch 2 tầng xử lý:

### Tầng 1: Xử lý tức thì trên máy (Offline-First · 0đ chi phí · Không gửi mạng)
Ngay khi có thông báo mới (`onNotificationPosted(sbn: StatusBarNotification)`):
1. **Trích xuất đầy đủ nội dung & mốc giờ chính xác:**
   - `packageName` & Tên ứng dụng (`com.zing.zalo` → **Zalo**, `org.telegram.messenger` → **Telegram**, `com.facebook.orca` → **Messenger**).
   - `postTime` (mốc thời gian chính xác tới giây, lưu kèm `dateKey` dạng `YYYY-MM-DD`).
   - Đọc ưu tiên `EXTRA_MESSAGES` (MessagingStyle) → `EXTRA_BIG_TEXT` → `EXTRA_TEXT` cùng `EXTRA_TITLE` và `EXTRA_CONVERSATION_TITLE` để không bị cắt mất nội dung dài trên Zalo/Messenger.
2. **Chống trùng lặp & Lọc thông báo rác (Deduplication):**
   - Bỏ qua thông báo `isOngoing` (nhạc, tải xuống, VPN), `FLAG_GROUP_SUMMARY` rỗng và các app nằm trong *Danh sách loại trừ*.
   - Tạo `contentHash` từ `(packageName + title + content)` trong cửa sổ 30 giây để tránh việc Zalo/Messenger đẩy lại thông báo cũ làm loãng dữ liệu.
3. **Chấm điểm Highlight tức thì (`HighlightEngine`):**
   - Đối chiếu ngay với bảng `highlight_rules` (App + Người gửi VIP + Từ khóa). Nếu khớp → gắn ngay `importanceLevel`, `matchedRuleName`, `matchedRuleColor` và lưu vào Room DB. Không gọi API AI cho từng thông báo lẻ để tiết kiệm 100% chi phí và giữ độ trễ bằng 0.

### Tầng 2: Xử lý AI theo lô & Hỏi đáp (On-Demand / Scheduled / Chat)
Chỉ gọi `LlmProvider` khi:
- Người dùng bấm **"✨ Tóm tắt thông báo hôm nay"**.
- Đến khung giờ hẹn tự động qua **`WorkManager`** (VD: `12:00` và `18:30`).
- Người dùng gửi câu hỏi hoặc yêu cầu tạo luật trong tab **💬 Hỏi AI**.

### Hướng dẫn cấp quyền chuẩn cho file APK cài ngoài (Android 13/14/15+)
- Android mới khóa quyền *Truy cập thông báo (Notification Access)* đối với file APK cài ngoài (sideload) cho đến khi user bật **Cho phép cài đặt bị hạn chế (Allow restricted settings)** trong *Thông tin ứng dụng*.
- App tích hợp sẵn **Onboarding 3 bước trực quan** hướng dẫn bật đúng quyền + tắt tối ưu pin (*Unrestricted Battery*) để Samsung/Xiaomi/Oppo không giết dịch vụ chạy ngầm.

---

## 3. Thiết Kế Cơ Sở Dữ Liệu Cục Bộ (Room SQLite)

Gồm **4 bảng chính** lưu hoàn toàn trong điện thoại:

### Bảng 1: `notifications` (Lịch sử thông báo)
- `id`: Long (Primary Key, auto-increment)
- `packageName`: String (VD: `com.zing.zalo`)
- `appName`: String (VD: `Zalo`)
- `senderOrTitle`: String (Tên người gửi hoặc tên nhóm)
- `content`: String (Nội dung đầy đủ đã trích xuất)
- `timestamp`: Long (Epoch ms chính xác)
- `dateKey`: String (`YYYY-MM-DD` để lọc nhanh theo ngày)
- `importanceLevel`: Int (`0 = Thường`, `1 = Đáng chú ý`, `2 = Quan trọng / Công việc`)
- `matchedRuleName`: String? (Tên luật Highlight đã khớp, VD: `"Công việc"`)
- `matchedRuleColorHex`: String? (Màu thẻ hiển thị nhanh)
- `contentHash`: String (Chống lưu trùng)
- `isDemoData`: Boolean (Đánh dấu dữ liệu mẫu để dễ xóa sạch sau khi test)

### Bảng 2: `highlight_rules` (Luật Highlight tùy chỉnh của người dùng)
- `id`: Long (Primary Key)
- `name`: String (VD: `"Công việc"`, `"Khách hàng VIP"`, `"Tài chính"`)
- `colorHex`: String (Màu thẻ nổi bật, VD: `#EF4444` đỏ, `#F59E0B` cam, `#10B981` xanh)
- `priority`: Int (`2 = Rất cao`, `1 = Trung bình`)
- `targetPackagesJson`: String (Danh sách App áp dụng, VD: Zalo, Slack, Gmail, Teams — rỗng = áp dụng mọi app)
- `vipSendersJson`: String (Tên người gửi/nhóm ưu tiên, VD: `["Sếp", "HR", "Nhóm Dự Án"]`)
- `keywordsJson`: String (Từ khóa kích hoạt, VD: `["deadline", "họp", "gấp", "duyệt", "báo cáo", "chuyển khoản"]`)
- `isEnabled`: Boolean

### Bảng 3: `daily_summaries` (Lưu bản tóm tắt AI đã tạo)
- `id`: Long (Primary Key)
- `dateKey`: String (`YYYY-MM-DD`)
- `summaryJson`: String (JSON cấu trúc: mục Highlight quan trọng, việc cần làm, tóm tắt theo app/nhóm và timeline)
- `providerUsed`: String (VD: `Gemini 2.5 Flash`, `Groq Llama`, `Ollama`)
- `notificationCount`: Int (Số lượng thông báo đã tổng hợp)
- `createdAt`: Long

### Bảng 4: `chat_messages` (Lịch sử hỏi đáp trực tiếp với AI)
- `id`: Long (Primary Key)
- `dateKey`: String (Ngữ cảnh ngày đang hỏi)
- `role`: String (`"user"` | `"assistant"`)
- `message`: String
- `proposedRuleJson`: String? (Nếu AI đề xuất tạo/sửa luật Highlight từ câu chat, lưu JSON luật tại đây để render thẻ xác nhận 1 chạm)
- `isRuleApplied`: Boolean
- `createdAt`: Long

---

## 4. Kiến Trúc AI Đa Nguồn, Tóm Tắt Theo Lịch & Chat Tạo Luật

### A. Giao diện kết nối Đa Nguồn AI (`LlmProvider`)
Thiết kế 1 interface duy nhất `LlmProvider` với 2 adapter cài đặt sẵn trong app:
1. **`GeminiProvider`:** Gọi trực tiếp Google Gemini REST API (`gemini-2.5-flash`, `gemini-2.5-pro`).
2. **`OpenAiCompatibleProvider`:** Dùng chung cho **OpenAI (`gpt-4o-mini`)**, **Groq (`llama-3.3-70b-versatile` — siêu nhanh & có gói free)**, **OpenRouter**, và **Ollama / LM Studio chạy trên máy tính trong mạng Wi-Fi** (nhập Base URL VD: `http://192.168.1.15:11434/v1`).

Người dùng chỉ cần chọn Nhà cung cấp + nhập API Key (hoặc URL Ollama) trong Cài đặt và bấm **Test kết nối AI**.

### B. Tóm tắt AI có cấu trúc (Structured Daily Digest) + Lịch tự động (`WorkManager`)
- **Lớp bảo vệ riêng tư (Privacy Filter - bật mặc định):**
  - Tự động che các chuỗi mã OTP 4–8 chữ số (`[OTP_HIDDEN]`) trước khi gửi lên Cloud AI.
  - Bỏ qua các app thuộc danh sách loại trừ.
- **Bố cục bản tin cực dễ đọc (Structured JSON → Card UI):**
  1. **🔥 Nổi bật & Công việc cần xử lý (Highlight):** Liệt kê các đầu mục khớp luật user cài + các việc AI tự phát hiện có yếu tố gấp/deadline, ghi rõ giờ nhận và ai nhắn.
  2. **✅ Danh sách việc cần làm / Cần phản hồi (Action Items):** Các tin nhắn đang chờ anh trả lời hoặc lịch hẹn sắp tới.
  3. **💬 Tóm tắt theo từng App / Nhóm chat:** Gom gọn nội dung Zalo, Telegram, Messenger, Email... theo từng cuộc hội thoại.
  4. **🕒 Điểm tin theo khung giờ:** Sáng · Trưa · Chiều · Tối.
- **Lịch tự động tóm tắt (`DailyDigestWorker`):**
  - Người dùng bật công tắc và chọn 1 hoặc 2 mốc giờ trong ngày (mặc định gợi ý `12:00` và `18:30`).
  - Đến giờ hẹn, nếu trong ngày có thông báo mới chưa tóm tắt, `WorkManager` tự chạy tóm tắt nền và đẩy 1 thông báo hệ thống gọn: *"✨ Bản tin hôm nay đã sẵn sàng: 4 việc công việc quan trọng, 38 thông báo khác"* (chạm vào mở thẳng Tab Tóm tắt).

### C. Trò chuyện trực tiếp với AI & Tạo luật Highlight bằng ngôn ngữ tự nhiên
- **Hỏi đáp ngữ cảnh sâu:**
  - *"Lúc chiều sếp nhắn gì trên Zalo?"*
  - *"Hôm nay có tin nhắn nào liên quan tới báo giá hoặc lịch họp không?"*
  - *"Soạn giúp anh câu trả lời lịch sự cho tin nhắn của chị Lan lúc 15:40."*
  - Chọn nhanh phạm vi dữ liệu AI đọc: `Hôm nay` | `3 ngày gần nhất` | `Chỉ mục Công việc (Highlight)`.
- **Tạo luật Highlight ngay trong khung Chat (Natural Language Rule Card):**
  - Người dùng có thể nhắn tự nhiên: *"Từ giờ tin nhắn từ Sếp Minh hoặc chứa từ 'báo giá' trên Zalo luôn đánh dấu Công việc màu đỏ"* hoặc *"Đừng đọc thông báo của Shopee nữa"*.
  - AI nhận diện ý định tạo luật và trả kèm khối JSON đề xuất → Giao diện hiển thị **Thẻ xác nhận Luật Highlight (Rule Proposal Card)** ngay dưới tin nhắn AI với nút **`✓ Áp dụng luật`** và **`↩ Hoàn tác`**. Khi bấm áp dụng, app tự lưu vào `highlight_rules` và quét đánh dấu lại toàn bộ thông báo trong ngày.

---

## 5. Thiết Kế Giao Diện (4 Tab Chính - Mobile First)

1. **Tab 1 — `✨ Tóm tắt` (Trang chủ):**
   - Thanh chọn ngày (`Hôm nay`, `Hôm qua`, lịch chọn ngày) + thống kê nhanh (*Tổng thông báo · Số mục Công việc · Trạng thái lịch hẹn giờ*).
   - Nút lớn **"Tóm tắt AI ngay"** (tự hiện badge khi có thông báo mới kể từ lần tóm tắt trước).
   - Khối **Highlight Quan trọng / Công việc** nổi bật với viền màu theo luật user cài; bấm vào từng mục mở chi tiết thông báo gốc.
   - Các thẻ nhóm thông báo theo ứng dụng & dòng thời gian dễ lướt.
2. **Tab 2 — `💬 Hỏi AI`:**
   - Giao diện chat nhiều lượt nhớ ngữ cảnh, có bộ chọn phạm vi (`Hôm nay` / `3 ngày` / `Chỉ Highlight`) ở thanh trên cùng.
   - Các chip gợi ý nhanh (*"Việc gấp hôm nay?"*, *"Ai đang chờ tôi trả lời?"*, *"Tạo luật Highlight mới"*).
   - Hỗ trợ hiển thị **Thẻ xác nhận Luật Highlight 1 chạm** khi người dùng yêu cầu tạo luật qua chat.
3. **Tab 3 — `🔔 Thông báo` (Dòng thời gian gốc):**
   - Danh sách toàn bộ thông báo nhận được trong ngày theo đúng thứ tự thời gian (`14:32 · Zalo · Sếp Minh`) kèm nhãn màu Highlight.
   - Bộ lọc nhanh: `Tất cả` · `🔥 Highlight` · `Zalo` · `Telegram` · `Messenger` · thanh tìm kiếm từ khóa.
4. **Tab 4 — `⚙️ Cài đặt & Highlight`:**
   - **Trạng thái quyền hệ thống:** Đèn báo xanh/đỏ cho *Quyền đọc thông báo*, *Quyền gửi thông báo (Android 13+)* & *Chạy nền không bị tối ưu pin* + nút mở thẳng trang cài đặt Android.
   - **Quản lý Luật Highlight tùy chỉnh:**
     - Tạo sẵn luật mẫu **"Công việc"** (từ khóa: *deadline, họp, gấp, báo cáo, duyệt, khách hàng, báo giá, KPI...*).
     - User tự thêm/sửa/xóa luật: tên nhóm, màu thẻ, tick chọn App đã cài trên máy, tên người gửi VIP, danh sách từ khóa; bấm Lưu sẽ tự quét lại thông báo trong ngày.
   - **Lịch tự động tóm tắt (`WorkManager`):** Bật/tắt + chọn giờ nhận bản tin (VD: `12:00`, `18:30`).
   - **Cấu hình Đa Nguồn AI:** Chọn Provider (`Gemini` / `OpenAI` / `Groq` / `OpenRouter` / `Ollama Local`), nhập API Key / Base URL, tên Model, nút **Test kết nối AI**.
   - **Danh sách App bỏ qua & Bảo mật:** Tick tắt app không muốn đọc + công tắc tự động che mã OTP.
   - **Công cụ kiểm thử nhanh (Demo Seeder):**
     - Nút **"🧪 Tạo 10 thông báo mẫu tiếng Việt"** (tự sinh 10 thông báo thực tế gồm tin nhắn sếp/nhóm dự án trên Zalo, tin Telegram, Messenger, lịch họp Gmail, giao dịch ngân hàng có mã OTP, khuyến mãi Shopee... rải đều theo các khung giờ trong ngày) và nút **"🗑️ Xóa dữ liệu mẫu"** để test ngay toàn bộ app mà không cần lấy điện thoại khác nhắn tin thử.

---

## 6. Cấu Trúc Thư Mục Dự Án (Android Gradle)

```text
NotiDigestAI/
├── AGENTS.md
├── noti_ai_plan.md
├── settings.gradle.kts
├── build.gradle.kts
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        └── java/com/notidigest/ai/
            ├── MainActivity.kt
            ├── NotiDigestApp.kt
            ├── service/
            │   └── AppNotificationListener.kt     # Bắt thông báo nền + chống trùng + chấm điểm Offline
            ├── worker/
            │   ├── DailyDigestWorker.kt           # WorkManager tự động tóm tắt theo giờ hẹn
            │   └── DigestScheduler.kt             # Lên lịch & đẩy thông báo bản tin hoàn tất
            ├── data/
            │   ├── db/
            │   │   ├── AppDatabase.kt
            │   │   ├── Entities.kt                # Notification, HighlightRule, DailySummary, ChatMessage
            │   │   └── Daos.kt
            │   ├── ai/
            │   │   ├── LlmProvider.kt             # Interface chung cho mọi hãng AI
            │   │   ├── GeminiProvider.kt          # Adapter Google Gemini API
            │   │   ├── OpenAiCompatibleProvider.kt # Adapter OpenAI / Groq / OpenRouter / Ollama
            │   │   ├── LlmFactory.kt              # Chọn provider theo cài đặt người dùng
            │   │   └── PromptBuilder.kt           # Gom context + che OTP + parser tạo luật qua chat
            │   ├── demo/
            │   │   └── DemoNotificationSeeder.kt  # Tạo & xóa 10 thông báo mẫu tiếng Việt để test nhanh
            │   ├── prefs/
            │   │   └── SettingsStore.kt           # Lưu API Key, Provider, lịch hẹn giờ, app loại trừ
            │   └── repository/
            │       └── DigestRepository.kt
            ├── domain/
            │   └── HighlightEngine.kt             # Bộ máy đối chiếu Offline (App + VIP Sender + Keyword)
            └── ui/
                ├── theme/Theme.kt
                ├── navigation/AppNav.kt
                ├── screens/
                │   ├── DigestScreen.kt            # Tab 1: Tóm tắt AI & Highlight
                │   ├── ChatScreen.kt              # Tab 2: Hỏi đáp AI + Thẻ xác nhận tạo luật 1 chạm
                │   ├── FeedScreen.kt              # Tab 3: Dòng thông báo gốc theo giờ
                │   ├── SettingsScreen.kt          # Tab 4: Quyền, Đa nguồn AI, Lịch hẹn giờ, Demo Seeder
                │   └── RuleEditorSheet.kt         # Tạo/sửa luật Highlight tùy chỉnh
                └── viewmodel/MainViewModel.kt
```

---

## 7. Lộ Trình Thực Hiện Theo Từng Giai Đoạn (Cho Antigravity)

- **Giai đoạn 1 — Khung dự án, Đọc thông báo thật & Demo Seeder:**
  - Khởi tạo project Android Kotlin + Jetpack Compose + Material 3 + Room + OkHttp + WorkManager.
  - Xây dựng `AppNotificationListener` (đọc đầy đủ Zalo/Tele/Mess + chống trùng), `HighlightEngine` (Offline-first), Database Room và `DemoNotificationSeeder` (tạo 10 thông báo mẫu tiếng Việt).
  - Hoàn thiện màn hình Onboarding cấp quyền + Tab **Thông báo** để kiểm thử ngay cả thông báo thật lẫn dữ liệu mẫu.
- **Giai đoạn 2 — Bộ Luật Highlight Tùy Chỉnh:**
  - Xây dựng `RuleEditorSheet` cho phép user chọn app cài trên máy, thêm từ khóa, người gửi VIP, màu thẻ và tự động quét lại (re-evaluate) toàn bộ thông báo trong ngày.
- **Giai đoạn 3 — Hệ thống AI Đa Nguồn (`LlmProvider`), Tóm Tắt & Chat Tạo Luật:**
  - Xây dựng `LlmProvider`, `GeminiProvider`, `OpenAiCompatibleProvider` (OpenAI/Groq/OpenRouter/Ollama) và `PromptBuilder` (lọc OTP + cấu trúc JSON).
  - Hoàn thiện Tab **Tóm tắt** (Card Highlight, Action Items, theo App & Timeline) và Tab **Hỏi AI** (chat nhiều lượt + thẻ xác nhận tạo luật Highlight từ ngôn ngữ tự nhiên).
- **Giai đoạn 4 — Lịch Tự Động `WorkManager`, Build APK & Kiểm Thử Thực Tế:**
  - Tích hợp `DailyDigestWorker` + `DigestScheduler` (hẹn giờ tự tóm tắt và đẩy thông báo bản tin).
  - Chạy `./gradlew assembleDebug` (hoặc `gradlew.bat assembleDebug`) kiểm tra biên dịch sạch 0 lỗi, xuất file `app-debug.apk` và hướng dẫn ký số build `assembleRelease` cài lâu dài trên điện thoại Android.