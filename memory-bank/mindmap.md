---
title: NotiDigest AI — Memory Bank Mindmap (v1.8.2)
markmap:
  colorFreezeLevel: 2
  initialExpandLevel: 2
  maxWidth: 340
  duration: 350
---

# ✨ NotiDigest AI (`v1.8.2` · Build 17)

## 🎯 1. Tổng Quan & Nguyên Tắc Cốt Lõi
- **Định danh ứng dụng**
  - Package: `com.notidigest.ai`
  - Nền tảng: Android Native (`Kotlin` · `Jetpack Compose M3` · `Room` · `WorkManager` · `OkHttp`)
  - SDK: `minSdk = 26` (Android 8.0) → `targetSdk = 35` (Android 15)
  - GitHub: `https://github.com/tritrung-gitcommit/NotiDigestAI`
- **Offline-first & Riêng tư tuyệt đối**
  - 100% lịch sử thông báo lưu cục bộ trong **Room SQLite**
  - Phân loại **Highlight Offline (0đ)** chạy hoàn toàn trên máy
  - API Key mã hóa riêng từng hãng bằng **AndroidKeyStore (AES-256-GCM)**
  - Tự động che mã OTP 4–8 chữ số (`[OTP_HIDDEN]`) trước khi gửi Cloud AI
  - Không hardcode bí mật / không máy chủ trung gian
- **Nguyên tắc Zalo bắt buộc**
  - Tách từng tin `MessagingStyle.messages` chống lặp cộng dồn
  - **GIỮ NGUYÊN** tin nhắn ẩn `"You have new messages"` / `"Bạn có tin nhắn mới"`

## 🏗️ 2. Kiến Trúc & Bản Đồ Mã Nguồn
- **🔔 Đọc Thông Báo (`service/`)**
  - `AppNotificationListener.kt` — `NotificationListenerService` (`exported=true`), khóa `Mutex` tuần tự, lọc `isOngoing` & group summary rỗng, chống trùng 2 phút / 30 phút, đồng bộ `activeNotifications` khi rebind
  - `NotificationListenerRebinder.kt` — Tự phục hồi kết nối 2 tầng (`requestRebind` + toggle component chống lặp 15s) đặc trị lỗi kẹt unbind trên Xiaomi/HyperOS + lối tắt Autostart
  - `NotificationParser.kt` — `parseAll` tách `MessagingStyle`, `stripRedundantTitlePrefix` bỏ lặp tên nhóm/người gửi, `extractIncrementalNewLines`, `findRedundantCumulativeDuplicateIds`
- **💾 Dữ Liệu Cục Bộ (`data/db/`, `data/prefs/`, `data/apps/`)**
  - `Entities.kt` & `Daos.kt` & `AppDatabase.kt` — 5 bảng Room (`v2`, `MIGRATION_1_2`): `notifications`, `highlight_rules`, `daily_summaries`, `chat_messages`, `user_feedback` (trí nhớ đánh giá dạy AI)
  - `SettingsStore.kt` & `SecureKeyCipher.kt` — DataStore Preferences + mã hóa AES-256-GCM
  - `InstalledAppsProvider.kt` — 100% app thật trên máy + `LruCache` avatar
  - `DemoNotificationSeeder.kt` — Tạo / xóa 10 thông báo mẫu tiếng Việt
- **🔥 Highlight & Nghiệp Vụ (`domain/`, `data/repository/`)**
  - `HighlightEngine.kt` — Chấm điểm offline thang 5 mức (`Rất cao → Rất thấp`), **Bộ Luật Cá Nhân** tự gom (`Cá nhân · <Mức>`) & bảng màu tự chọn HSV/Hex
  - `NotificationGrouper.kt` — Gộp tin cùng app + cùng người gửi + cùng phút (`HH:mm`) vào 1 ô chat duy nhất
  - `DateRangeSelection.kt` — *Hôm nay · Hôm qua · Từ ngày–Đến ngày*
  - `DigestRepository.kt` — Điều phối Room, AI, Highlight, dọn trùng cũ, cache tóm tắt app
- **🤖 AI Đa Nguồn (`data/ai/`)**
  - `LlmProvider.kt` & `LlmFactory.kt` — Interface chuẩn + `readTimeout = 120s` riêng cho Ollama
  - `GeminiProvider.kt` — Google Gemini (`gemini-3.5-flash-lite` mặc định + tự retry 503 & fallback model Flash + `GET /models`)
  - `OpenAiCompatibleProvider.kt` — Groq · OpenAI · OpenRouter · Ollama (`/v1` + `/api/tags` + lọc model non-chat + chuẩn hóa URL)
  - `PromptBuilder.kt` — Che OTP, tóm tắt JSON 4 phần, `AppAiSummary`, tiêm bộ nhớ `user_feedback`, Chat tạo/gộp luật 1 chạm (`Áp dụng / Hoàn tác`)
  - Tự động dự phòng đa nguồn trong `DigestRepository` khi hãng chính gặp `503 High Demand` / `429`
- **⏰ Tác Vụ Nền (`worker/`)**
  - `DigestScheduler.kt` & `DailyDigestWorker.kt` — Lịch tự tóm tắt đa mốc giờ (tối đa 8 mốc/ngày, có nút `+ Thêm mốc giờ`)
  - `BootRescheduleReceiver.kt` — Tự đặt lại lịch & tự rebind dịch vụ đọc thông báo sau `BOOT_COMPLETED` và `MY_PACKAGE_REPLACED`
  - `AppUpdateScheduler.kt` & `AppUpdateCheckWorker.kt` — Tự kiểm tra GitHub Release mỗi 24h
- **🚀 Tự Động Cập Nhật OTA (`data/update/`)**
  - `AppUpdateModels.kt` — `VersionComparator` (SemVer), `GitHubReleaseParser`
  - `AppUpdateManager.kt` — Check `/releases/latest`, tải `.apk` có `%`, kiểm tra ZIP header `PK`, cài đè qua `FileProvider`
- **🎨 Giao Diện 4 Tab & Studio UI/UX (`ui/`)**
  - `MainActivity.kt` & `AppNav.kt` — Điều hướng 4 tab, Badge số đỏ trên Tab Cài đặt (`BadgedBox`), Banner cập nhật nổi & cảnh báo mất kết nối 1 chạm, deep-link thông báo
  - `Theme.kt`, `UiThemeConfig.kt`, `AppSurfaceCard.kt` — 6 mẫu UI/UX + 4 kiểu thẻ + `NotiSurfaceCard` chuẩn WCAG
  - `DigestScreen.kt` — Tab 1: Tóm tắt AI 4 phần + Highlight + Chọn ngày + Nhấn giữ đánh giá dạy AI
  - `ChatScreen.kt` — Tab 2: Hỏi AI + Thẻ đề xuất luật 1 chạm (hiển thị mức ưu tiên & trạng thái tự gộp)
  - `FeedScreen.kt` — Tab 3: Dòng thông báo gộp cùng phút + Chip lọc App động + `AppAiSummaryCard` + Nhấn giữ đánh giá dạy AI
  - `FeedbackTrainingSheet.kt` — Bảng chọn 6 mức quan trọng + Comment cá nhân → lưu trí nhớ AI & đẩy sang Tab Hỏi AI
  - `SettingsScreen.kt` — Tab 4: Menu gọn mở trang con toàn màn hình
    - `AppearanceSettingsScreen.kt` — Studio 6 mẫu UI/UX có Xem trước trực tiếp
    - `AppUpdateDialog.kt` — Hộp thoại Changelog + tiến trình tải & cài đặt
    - `RuleEditorSheet.kt` & `ExcludedAppsSheet.kt` — Trang toàn màn hình chọn app thật

## 🧠 3. Quyết Định Kỹ Thuật & Bài Học Đã Chốt
- **POCO F5 Pro / HyperOS cài APK**
  - Bắt buộc xuất bản **Release APK ký số cố định** (`CN=NotiDigest AI`, V2+V3)
  - Tránh lỗi `"The app wasn't installed"` của bản Debug và cho phép OTA cài đè giữ nguyên 100% dữ liệu
- **Đọc tin Zalo thực tế**
  - Không dùng gộp chuỗi `MessagingStyle` (gây lặp tin 3 lần) → tách từng message theo timestamp & hash
  - Không lọc placeholder `"You have new messages"` vì đó là tin nhắn ẩn Zalo
- **AI & Model 2026**
  - Bỏ mặc định `gemini-2.5-flash` (đã ngừng hỗ trợ), dùng `gemini-3.5-flash-lite` + tự migrate + nút tải model live
- **UX & Độ tương phản UI**
  - Dùng trang con toàn màn hình thay `ModalBottomSheet` trong RuleEditor (hết lỗi vuốt trôi)
  - Kiểm chứng toán học mọi bảng màu bằng `UiThemeConfigTest`: `delta(nền, thẻ) ≥ 12/255`, `WCAG tiêu đề ≥ 7.0:1`, `WCAG nội dung ≥ 6.0:1`

## 🛠️ 4. Môi Trường Build & Phát Hành (Windows)
- **Công cụ cục bộ**
  - JDK 17: `Eclipse Adoptium 17.0.21`
  - Android SDK 35: `platform-tools`, `platforms/android-35`, `build-tools/35.0.0`
  - Gradle Wrapper `8.11.1` · `gh` CLI (`tritrung-gitcommit`) · `Node.js / npx` (Markmap)
- **Kiểm tra & Đóng gói chuẩn**
  - Lệnh: `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon`
  - Kiểm thử hiện tại: **65/65 unit test PASS** · `0 warning` · `apksigner verify PASS`
- **Triển khai & Bảo mật**
  - Chép APK vào POCO F5 Pro qua Windows MTP (`Shell.Application`)
  - Git dùng email ẩn danh `tritrung-gitcommit@users.noreply.github.com`
  - Giữ ngoài Git (`.gitignore`): `keystore/`, `keystore.properties`, `local.properties`, `*.apk`, `memory-bank/mindmap.html`

## 🚀 5. Lịch Sử Phiên Bản & Trạng Thái Hiện Tại
- **`v1.0.0` → `v1.2.x`** — Nền tảng Room + `NotificationListener` + Highlight 0đ + App thật có Avatar + AI 5 hãng + Chat tạo luật 1 chạm
- **`v1.3.0`** — Lịch tự động `WorkManager` + Chọn khoảng ngày + Phát hành GitHub lần đầu (`33/33 test`)
- **`v1.4.0`** — Sửa lặp tin Zalo + Giữ tin ẩn + Chip lọc App động + Auto AI tóm tắt từng app (`38/38 test`)
- **`v1.5.0`** — Studio Giao diện 6 mẫu Google/hiện đại + 4 kiểu thẻ + Tách nền chuẩn WCAG (`41/41 test`)
- **`v1.6.0`** — Memory Bank + In-App Auto-Updater từ GitHub Releases (`45/45 test`, commit `c69a44c`)
- **`v1.6.1`** — Sửa khoảng trống khung Chat & bàn phím (`consumeWindowInsets`) + Đồng bộ kích thước toàn bộ khung trong Cài đặt (`45/45 test`)
- **`v1.6.2`** — Chống trùng thông báo `Mutex` + Bỏ tiền tố lặp Zalo + Bảng màu tự chọn HSV/Hex + Thang 5 mức ưu tiên (`50/50 test`)
- **`v1.6.3`** — Sửa mất Key `SecureKeyCipher` + Tự retry/failover `503 High Demand` + Chuẩn hóa Groq/Ollama `/api/tags` 120s (`53/53 test`)
- **`v1.7.0`** — Gộp tin cùng phút thành 1 ô chat + Menu Cài đặt 1 dòng gọn + Thêm nhiều mốc giờ tóm tắt (`57/57 test`)
- **`v1.8.0`** — Nhấn giữ đánh giá mẫu tin + AI học từ đánh giá & comment + Tự gom vào Bộ Luật Cá Nhân theo 5 mức ưu tiên (`62/62 test`)
- **`v1.8.1`** — Sửa triệt để lỗi Xiaomi/HyperOS mất kết nối dịch vụ đọc thông báo sau cập nhật APK (`MY_PACKAGE_REPLACED`, rebind 2 tầng, nút kích hoạt lại 1 chạm & Autostart Xiaomi · `64/64 test`)
- **`v1.8.2` (Mới nhất · Đã Release GitHub)** — Vòng tròn đỏ kèm số (`1`–`3`) trên icon Tab Cài đặt + Chấm đỏ trên từng mục cần xử lý + Tự kiểm tra bản mới mỗi 15 phút khi mở lại app (`65/65 test`)
- **Trạng thái hiện tại**
  - Đã phát hành **GitHub Release `v1.8.2`** — cập nhật OTA 1 chạm trực tiếp trong ứng dụng!
