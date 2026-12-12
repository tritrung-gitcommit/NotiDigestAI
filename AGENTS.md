# Project Rules — NotiDigest AI (Android APK)

## Ngôn ngữ & Giao tiếp
- Luôn trao đổi, viết kế hoạch (Implementation Plan) và toàn bộ giao diện (UI text) của ứng dụng bằng **Tiếng Việt tự nhiên, ngắn gọn, dễ hiểu**.

## Công nghệ bắt buộc
- Android Native dùng **Kotlin**, **Jetpack Compose (Material 3)**, **Room (SQLite)**, **Coroutines/Flow**, **OkHttp**, **Kotlinx Serialization**, và **WorkManager**.
- Target SDK 35 (Android 15), Min SDK 26 (Android 8.0) để tương thích rộng các máy Android hiện nay.
- Kiến trúc **Offline-first & Riêng tư tuyệt đối**: Toàn bộ lịch sử thông báo lưu 100% cục bộ bằng Room DB; phân loại Highlight chạy ngay trên máy không tốn API; chỉ gửi văn bản đã lọc sang AI khi người dùng bấm tóm tắt, đến giờ hẹn `WorkManager`, hoặc chat.

## 5 Nguyên tắc kỹ thuật cốt lõi
1. **Đọc thông báo chuẩn cho Zalo / Telegram / Messenger:**
   - `NotificationListenerService` phải bỏ qua thông báo `isOngoing` và group summary rỗng.
   - Đọc ưu tiên `EXTRA_MESSAGES` (MessagingStyle) → `EXTRA_BIG_TEXT` → `EXTRA_TEXT` để không mất nội dung dài.
   - Chống lưu trùng thông báo bằng hash `(packageName + title + content)` trong cửa sổ 30 giây.
2. **Đa nguồn AI qua interface `LlmProvider`:**
   - Không đóng cứng vào 1 hãng AI. Bắt buộc tách interface `LlmProvider` hỗ trợ cả **Google Gemini** (`GeminiProvider`) lẫn **OpenAI / Groq / OpenRouter / Ollama Local Wi-Fi** (`OpenAiCompatibleProvider`).
   - Không hardcode API Key vào source code; lưu bảo mật qua màn hình Cài đặt và luôn che mã OTP (4–8 chữ số) trước khi gửi lên Cloud AI khi người dùng bật chế độ bảo mật.
3. **Highlight Công việc tùy chỉnh + Tạo luật qua Chat:**
   - Có sẵn luật mẫu **"Công việc"**; cho phép user tùy chỉnh tên nhóm, màu, danh sách app, người gửi VIP, từ khóa và tự quét lại thông báo trong ngày.
   - Trong Tab **Hỏi AI**, hỗ trợ AI trả về đề xuất tạo luật Highlight dưới dạng **Thẻ xác nhận 1 chạm (Áp dụng / Hoàn tác)** khi user gõ yêu cầu bằng tiếng Việt tự nhiên.
4. **Hẹn giờ tóm tắt tự động (`WorkManager`):**
   - Hỗ trợ đặt 1–2 mốc giờ trong ngày (VD: `12:00`, `18:30`) để tự chạy tóm tắt nền và đẩy 1 thông báo gọn khi bản tin sẵn sàng.
5. **Tích hợp sẵn công cụ test nhanh (`DemoNotificationSeeder`):**
   - Trong màn hình Cài đặt, bắt buộc có nút **"Tạo 10 thông báo mẫu tiếng Việt"** (Zalo công việc, Telegram, Messenger, Gmail, Ngân hàng có OTP, Shopee...) và nút **"Xóa dữ liệu mẫu"** để kiểm thử nhanh mọi luồng Highlight, Tóm tắt và Chat.

## Quy trình làm việc & Memory Bank (Bắt buộc)
1. **Đọc Memory Bank trước khi bắt đầu:** Ở đầu mỗi phiên làm việc hoặc trước khi khảo sát mã nguồn, bắt buộc đọc `memory-bank/activeContext.md` và `memory-bank/architecture.md` (cùng `decisions.md`, `techContext.md` khi cần) để nắm trọn bối cảnh, bản đồ file và các quyết định đã chốt mà không mất thời gian quét lại toàn bộ dự án.
2. **Trình bày kế hoạch trước khi sửa lớn:** Trước khi tạo hàng loạt file hoặc chỉnh sửa cấu trúc lớn, hãy trình bày **Implementation Plan** ngắn gọn để tôi duyệt.
3. **Kiểm tra biên dịch & test sau mỗi thay đổi:** Chạy kiểm tra bằng Gradle (`.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon` trên Windows) để đảm bảo 0 lỗi biên dịch, 0 cảnh báo Kotlin, toàn bộ unit test PASS và xuất được file `.apk`.
4. **Cập nhật Memory Bank sau mỗi lần chỉnh sửa:** Trước khi báo hoàn tất bất kỳ thay đổi mã nguồn, sửa lỗi hay phát hành phiên bản nào, bắt buộc cập nhật `memory-bank/activeContext.md`, `memory-bank/changelog.md` và đồng bộ sơ đồ tổng quan `memory-bank/mindmap.md` (và cập nhật `memory-bank/architecture.md`, `memory-bank/decisions.md` nếu có thêm module hoặc quyết định kỹ thuật mới). Tuyệt đối không ghi API Key, mật khẩu keystore hay thông tin nhạy cảm vào `memory-bank/`.
