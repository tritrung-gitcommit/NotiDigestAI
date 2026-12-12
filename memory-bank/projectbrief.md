# Project Brief — NotiDigest AI

## Định danh dự án
- **Tên ứng dụng:** NotiDigest AI
- **Package ID:** `com.notidigest.ai`
- **Nền tảng:** Android Native (Kotlin · Jetpack Compose Material 3 · Room SQLite · DataStore · WorkManager · OkHttp · Kotlinx Serialization)
- **SDK:** `minSdk = 26` (Android 8.0) · `compileSdk = 35` · `targetSdk = 35` (Android 15)
- **Kho GitHub công khai:** `https://github.com/tritrung-gitcommit/NotiDigestAI` (nhánh `main`)
- **Ngôn ngữ giao tiếp & UI:** 100% **Tiếng Việt tự nhiên, ngắn gọn, dễ hiểu**

## Mục tiêu cốt lõi
Ứng dụng Android cá nhân chạy **Offline-first & Riêng tư tuyệt đối**, giúp:
1. Lắng nghe & lưu cục bộ toàn bộ thông báo đến trên máy (Zalo, Telegram, Messenger, Knox Teams, Gmail, SMS, Ngân hàng... mọi ngôn ngữ UTF-8).
2. Phân loại **Highlight Offline (0đ)** tức thì trên máy theo bộ luật tùy chỉnh (tên nhóm, màu, app thật kèm avatar, người gửi VIP, từ khóa).
3. **Tóm tắt AI đa nguồn** (Google Gemini, Groq, OpenAI, OpenRouter, Ollama Local Wi-Fi) theo khoảng ngày linh hoạt (*Hôm nay / Hôm qua / Từ ngày–Đến ngày*) và **tự động tóm tắt AI theo từng ứng dụng** có bộ nhớ đệm Room `0ms`.
4. **Hỏi đáp AI & tạo luật Highlight 1 chạm** (Thẻ xác nhận Áp dụng / Hoàn tác).
5. **Hẹn giờ tóm tắt nền** 1–2 mốc/ngày bằng `WorkManager`.
6. **Studio tùy biến Giao diện UI/UX** (6 mẫu giao diện hiện đại + 4 kiểu thẻ tách nền chuẩn WCAG + Sáng/Tối/Hệ thống + tương phản & mật độ).
7. **Tự động cập nhật APK từ GitHub Releases** ngay trong ứng dụng (tự kiểm tra nền & khi mở app → thông báo → tải có `%` → mở trình cài đặt đè giữ nguyên dữ liệu).

## Ràng buộc bất di bất dịch
- **Riêng tư tuyệt đối:** Toàn bộ lịch sử lưu 100% cục bộ bằng Room DB; API Key mã hóa bằng `AndroidKeyStore` (AES-256-GCM) tách riêng từng hãng AI; luôn che mã OTP 4–8 chữ số (`[OTP_HIDDEN]`) trước khi gửi lên Cloud AI khi bật bảo mật.
- **Không hardcode bí mật:** Không bao giờ đưa API Key, mật khẩu keystore hoặc email cá nhân/công việc vào source code hay `memory-bank/`.
- **Giữ nguyên tin nhắn ẩn Zalo:** TUYỆT ĐỐI KHÔNG lọc bỏ `"You have new messages"` / `"Bạn có tin nhắn mới"` của Zalo vì đó là thông báo tin nhắn ẩn người dùng cần theo dõi.
