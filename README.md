# ✨ NotiDigest AI (Android APK)

**Ứng dụng Android đọc toàn bộ thông báo trong ngày (kèm mốc giờ chính xác), phân loại Highlight Offline-first, Tóm tắt AI đa nguồn (tự động theo lịch hoặc theo khoảng ngày tùy chọn) và Trò chuyện trực tiếp với AI trên điện thoại.**

> **[⬇️ TẢI FILE APK MỚI NHẤT (v1.8.0) TẠI ĐÂY](https://github.com/tritrung-gitcommit/NotiDigestAI/releases/latest)**

---

## Tính năng nổi bật

- **🔔 Đọc thông báo nền ổn định & đa ngôn ngữ:** Hỗ trợ đầy đủ Zalo, Telegram, Messenger, Knox Teams, Gmail, Slack, Ngân hàng và mọi ứng dụng cài trên điện thoại (UTF-8 đa ngôn ngữ: Việt, Anh, Nhật, Hàn...). Tự tách từng tin trong `MessagingStyle` chống lặp tin cộng dồn Zalo, giữ nguyên thông báo tin nhắn ẩn, lọc rác `isOngoing` và chống trùng lặp thông minh.
- **📱 Bộ lọc App động & Tự động tóm tắt AI theo từng App:** Tab Thông báo tự nhận diện mọi app đang có thông báo kèm **Avatar thật + số lượng**; chạm vào bất kỳ app nào sẽ hiển thị đầy đủ tin và tự động tóm tắt AI riêng cho app đó (lưu cache cục bộ `0ms` không gọi lại AI khi chưa có tin mới).
- **🎨 Studio Giao diện & 6 mẫu UI/UX chuẩn Google mới nhất:** Tùy biến trực tiếp trong Cài đặt kèm khung xem trước sống động: **Material 3 Expressive**, **Material You (động theo hình nền Android 12+)**, **AMOLED Đen Tuyền**, **Gemini Aura**, **Emerald Focus**, **Warm Editorial** · hỗ trợ Sáng/Tối/Hệ thống, 4 kiểu thẻ tách nền sắc nét chuẩn WCAG, độ tương phản & mật độ hiển thị.
- **🚀 Tự động cập nhật APK từ GitHub Releases:** Tự kiểm tra bản phát hành mới hằng ngày (`WorkManager`) và khi mở app → đẩy thông báo & Banner cập nhật → tự tải `.apk` có thanh tiến trình `%` → mở trình cài đặt cập nhật đè 1 chạm (giữ nguyên toàn bộ dữ liệu, API Key & quyền).
- **🔒 Riêng tư tuyệt đối & Offline-first:** 100% lịch sử thông báo lưu cục bộ bằng **Room (SQLite)** ngay trên điện thoại — không có máy chủ trung gian. API Key được mã hóa bằng **Android Keystore (AES-256-GCM)** và có công tắc **tự động che mã OTP (4–8 chữ số → `[OTP_HIDDEN]`)** trước khi gửi lên Cloud AI.
- **🔥 Luật Highlight tùy chỉnh (0đ, chạy ngay trên máy):** Tạo/sửa/bật-tắt không giới hạn nhóm Highlight theo **Ứng dụng cài thực tế trên máy (có Avatar icon)**, **Người gửi VIP**, **Từ khóa**, **Bảng màu tự chọn HSV & mã Hex** (có xem trước trực tiếp) và **Thang 5 mức độ ưu tiên** (*Rất cao · Cao · Trung bình · Thấp · Rất thấp*) — tự động quét lại toàn bộ thông báo tức thì.
- **🤖 Đa nguồn AI (`LlmProvider`) & Tải Model live:** Hỗ trợ 5 nguồn AI tách riêng từng API Key:
  - **Google Gemini** (`gemini-3.5-flash-lite`, `gemini-3.6-flash`, `gemini-3.8-flash`, `gemini-4-neon`)
  - **Groq** (`llama-3.3-70b-versatile`, `llama-3.1-8b-instant` — siêu nhanh & có gói miễn phí)
  - **OpenAI** (`gpt-4.1-mini`, `gpt-4o-mini`, `gpt-5-mini`)
  - **OpenRouter** (nhiều hãng AI, có model `:free`)
  - **Ollama / LM Studio** chạy cục bộ trong mạng Wi-Fi gia đình
  - Tích hợp nút **🔄 Tải danh sách Model khả dụng từ API (`GET /models`)** để không bao giờ bị lỗi model cũ.
- **✨ Tóm tắt AI có cấu trúc & Chọn khoảng ngày linh hoạt:** Hỗ trợ chọn nhanh **`Hôm nay`** · **`Hôm qua`** · **`📅 Chọn ngày`** (*3 ngày qua*, *7 ngày qua*, hoặc tự chọn *Từ ngày – Đến ngày*), tổng hợp thành 4 khối dễ đọc (*Nổi bật & Công việc · Việc cần làm · Theo từng App · Điểm tin theo khung giờ*).
- **💬 Hỏi đáp AI, Đánh giá dạy AI học & Bộ Luật Cá Nhân 1 chạm:** Hỏi trực tiếp về thông báo theo phạm vi (`Hôm nay` · `3 ngày` · `Chỉ Highlight`) hoặc **nhấn giữ bất kỳ mẫu tin nào** ở Tab Tóm tắt / Thông báo để chấm mức độ quan trọng (`Rất cao` → `Rất thấp` / `Bỏ qua`) kèm ghi chú cá nhân → AI tự học gu ưu tiên cho các lần tóm tắt sau và đề xuất tự gom vào **Bộ Luật Cá Nhân theo 5 mức ưu tiên** chỉ với 1 chạm (`Áp dụng` / `Hoàn tác`).
- **⏰ Lịch tự động tóm tắt (`WorkManager`):** Hỗ trợ thêm/sửa/xóa nhiều mốc giờ tùy chọn trong ngày (tối đa 8 mốc/ngày, mặc định `12:00` · `18:30`), tự khôi phục sau khi khởi động lại máy và đẩy thông báo gọn khi bản tin sẵn sàng.
- **🧪 Công cụ test nhanh (`DemoNotificationSeeder`):** Tạo & xóa nhanh 10 thông báo mẫu tiếng Việt để trải nghiệm toàn bộ ứng dụng ngay lập tức.

---

## Hướng dẫn cài đặt APK trên điện thoại Android (Android 8.0 – 15)

### Bước 1: Tải và cài file `.apk`
1. Vào trang [**Releases mới nhất**](https://github.com/tritrung-gitcommit/NotiDigestAI/releases/latest) và tải file **`NotiDigestAI-v1.8.0.apk`**.
   *(Từ bản `v1.6.0` trở đi, khi có phiên bản mới trên GitHub, app sẽ tự báo và hỗ trợ tải & cập nhật trực tiếp ngay trong ứng dụng.)*
2. Mở file bằng **ứng dụng Quản lý tệp (File Manager) gốc của điện thoại** (trên Xiaomi/POCO dùng app *Quản lý tệp* màu vàng cài sẵn) → bấm **Cài đặt**.
   - Nếu máy hỏi quyền cài ứng dụng không xác định, hãy bấm **Cho phép**.
   - Nếu **Google Play Protect** hiện cảnh báo (do ứng dụng cài trực tiếp ngoài CH Play), chọn **Chi tiết khác → Vẫn cài đặt** (hoặc tạm tắt *Quét ứng dụng bằng Play Protect* trong CH Play trong lúc cài rồi bật lại sau).

### Bước 2: Cấp quyền theo Onboarding 3 bước ngay trong app
1. **Android 13 / 14 / 15+ (cài APK ngoài):** Mở *Thông tin ứng dụng* → bấm **⋮ (góc trên phải)** hoặc mục *Cài đặt bị hạn chế* → bật **Cho phép cài đặt bị hạn chế (Allow restricted settings)**.
2. Bật **Quyền truy cập thông báo (Notification Access)** cho **NotiDigest AI** và cấp **Quyền gửi thông báo**.
3. Đặt pin ở chế độ **Không hạn chế (Unrestricted)** *(trên Xiaomi/HyperOS/Oppo nên bật thêm **Tự khởi chạy / Autostart** để dịch vụ đọc thông báo nền hoạt động bền bỉ khi tắt màn hình)*.

### Bước 3: Cấu hình API Key AI miễn phí (30 giây)
1. Vào **Cài đặt → Cấu hình Đa Nguồn AI**.
2. Chọn **Google Gemini** (lấy Key miễn phí tại [Google AI Studio](https://aistudio.google.com/apikey)) hoặc **Groq** (lấy Key miễn phí tại [Groq Console](https://console.groq.com/keys)).
3. Dán API Key → bấm **Tải danh sách Model khả dụng từ API** → chọn model → bấm **Test kết nối AI**.
4. Vào **Cài đặt → Công cụ kiểm thử** bấm **Tạo 10 thông báo mẫu tiếng Việt** để trải nghiệm ngay!

---

## Tự build từ mã nguồn (Dành cho lập trình viên)

### Yêu cầu môi trường
- **JDK 17** (`JAVA_HOME`)
- **Android SDK 35** (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`)

### Lệnh chạy test & build APK
```bash
# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug

# Linux / macOS
./gradlew testDebugUnitTest assembleDebug
```

File APK debug được xuất tại: `app/build/outputs/apk/debug/app-debug.apk`.

Để ký số build `assembleRelease`, tạo file `keystore.properties` ở thư mục gốc (đã được loại trừ khỏi Git trong `.gitignore`):
```properties
storeFile=keystore/your-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Sau đó chạy `.\gradlew.bat assembleRelease` (hoặc `./gradlew assembleRelease`).

---

## Giấy phép

Phát hành theo giấy phép [MIT License](LICENSE).
