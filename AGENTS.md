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

## Quy trình làm việc
1. Trước khi tạo hàng loạt file hoặc chỉnh sửa cấu trúc lớn, hãy trình bày **Implementation Plan** ngắn gọn để tôi duyệt.
2. Thực hiện lần lượt từng Giai đoạn theo đúng `noti_ai_plan.md`.
3. Sau mỗi giai đoạn, chạy kiểm tra biên dịch bằng Gradle (`gradlew.bat assembleDebug` trên Windows hoặc `./gradlew assembleDebug`) để đảm bảo 0 lỗi biên dịch, không thiếu resource và xuất được file `.apk`.
