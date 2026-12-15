# Changelog — NotiDigest AI

## `v1.8.2` (`versionCode = 17`) — 2026-12-15 *(Đã phát hành GitHub Release `v1.8.2`)*
- **Vòng tròn đỏ kèm số (`1`, `2`, `3`) trên icon Tab `Cài đặt` (`AppNav.kt`, `MainViewModel.kt`):**
  - Thêm `SettingsAttentionSummary` đếm 3 mục cần chú ý (*Cập nhật ứng dụng mới*, *Quyền hệ thống thiếu hoặc dịch vụ đọc thông báo mất kết nối*, *Nguồn AI chưa cài*) và hiển thị qua `BadgedBox` Material 3 màu đỏ trên icon bánh răng ở thanh điều hướng đáy (chống chớp 3 giây đầu khi mở app).
- **Chấm tròn đỏ trên từng mục cần xử lý trong Menu Cài đặt (`SettingsScreen.kt`):**
  - Gắn chấm tròn đỏ `10dp` có viền tách nền ngay góc trên phải icon của đúng mục cần xử lý (**Cập nhật ứng dụng**, **Quyền hệ thống**, **Nguồn AI & API Key**), đồng thời báo rõ `"Mất kết nối"` màu đỏ khi đủ 3/3 quyền nhưng dịch vụ đọc thông báo bị ngắt, và hiển thị dòng tóm tắt gọn dưới tiêu đề *"Cài đặt"*.
- **Tự động kiểm tra bản mới nhạy hơn (`AppUpdateManager.kt`, `MainActivity.kt`):**
  - Giảm `AUTO_CHECK_COOLDOWN_MS` từ `6 giờ` → `15 phút` và gọi `checkForUpdateIfStale()` trong `onResume()` để chấm đỏ tự bật ngay khi có bản mới trên GitHub mà không phải vào kiểm tra thủ công.
- **Kiểm thử & phát hành:** **65/65 unit test PASS** (+1 test mới trong `AppUpdateTest`), 0 warning, phát hành GitHub Release `v1.8.2`.

## `v1.8.1` (`versionCode = 16`) — 2026-12-15 *(Đã phát hành GitHub Release `v1.8.1`)*
- **Khắc phục triệt để lỗi Xiaomi / HyperOS mất kết nối dịch vụ đọc thông báo sau khi cập nhật APK:**
  - Tạo [NotificationListenerRebinder.kt](file:///c:/Users/Admin/Desktop/NotiDigestAI/app/src/main/java/com/notidigest/ai/service/NotificationListenerRebinder.kt): tự phục hồi kết nối 2 tầng (`NotificationListenerService.requestRebind` → sau `2.5s` tự kích hoạt `PackageManager` toggle component + `requestRebind` có cooldown 15s chống lặp), đồng thời cung cấp lối tắt mở thẳng trang **Tự khởi chạy (Autostart)** của Xiaomi/HyperOS.
  - Bổ sung `ACTION_MY_PACKAGE_REPLACED` trong `AndroidManifest.xml` và `BootRescheduleReceiver.kt` để tự rebind dịch vụ & đồng bộ lịch ngay khi vừa cài đè bản cập nhật OTA.
  - Nâng cấp `AppNotificationListener.kt`: đồng bộ nhanh `activeNotifications` đang nằm trên thanh trạng thái khi vừa kết nối lại (chống trùng tự động), tự gọi `requestSoftRebind` khi `onListenerDisconnected()`.
  - Nâng cấp UI (`AppNav.kt`, `SettingsScreen.kt`, `MainViewModel.kt`, `MainActivity.kt`): tự gọi `ensureNotificationListenerBound()` khi mở app / `onResume()`, thêm Banner cảnh báo toàn cục 1 chạm + nút **"Kích hoạt lại dịch vụ ngay"** và mục mở **Tự khởi chạy (Xiaomi / HyperOS)** trong *Cài đặt → Quyền hệ thống*.
- **Kiểm thử & phát hành:** **64/64 unit test PASS** (+2 test `NotificationListenerRebinderTest`), 0 warning, phát hành GitHub Release `v1.8.1`.

## `v1.8.0` (`versionCode = 15`) — 2026-12-14 *(Đã phát hành GitHub Release `v1.8.0`)*
- **Nhấn giữ (đè chọn) mẫu tin để Đánh giá & Dạy AI học (`FeedbackTrainingSheet.kt`, `AppSurfaceCard.kt`, `DigestScreen.kt`, `FeedScreen.kt`):**
  - Bổ sung `onLongClick` kèm phản hồi rung nhẹ trên `NotiSurfaceCard` và từng mục trong bản tin AI (*Nổi bật*, *Việc cần làm*, *Tóm tắt theo App*, *Highlight Offline*) lẫn ô tin trong Tab Thông báo (kèm nút đánh giá trong `NotificationGroupDetailSheet`).
  - Chọn 6 mức quan trọng (`Rất cao → Rất thấp` + `Không quan trọng / Bỏ qua`) + ô nhập comment cá nhân + 4 chip điền nhanh 1 chạm + 2 chế độ: **Đẩy vào Hỏi AI & Tạo luật** hoặc **Chỉ lưu để AI học**.
- **Bộ Luật Cá Nhân tự gom theo 5 mức ưu tiên (`HighlightEngine.kt`, `DigestRepository.kt`, `ChatScreen.kt`, `SettingsScreen.kt`):**
  - Tự động gom đề xuất AI theo chuẩn `Cá nhân · Rất cao` → `Cá nhân · Rất thấp` (tối đa 5 luật gọn gàng, vẫn tôn trọng tên nhóm riêng khi người dùng chỉ định).
  - Tự gộp chống trùng vào luật cùng tên, tự chuyển mức người gửi VIP giữa các bucket `Cá nhân · *` khi đánh giá lại, lưu `RuleApplySnapshot` để **Hoàn tác** chuẩn xác 100%, hiển thị mức ưu tiên & trạng thái gộp trên `RuleProposalCard`.
- **Trí nhớ học cá nhân bền vững (`Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `PromptBuilder.kt`, `SettingsScreen.kt`):**
  - Thêm bảng Room `user_feedback` (`version = 2` kèm `MIGRATION_1_2` giữ nguyên 100% dữ liệu cũ khi cập nhật OTA).
  - Tự tiêm tối đa 20 đánh giá gần nhất (đã che OTP) vào Prompt **Tóm tắt ngày**, **Tóm tắt theo App** và **Hỏi AI**; bổ sung phần quản lý **Bộ Luật Cá Nhân** & **Đánh giá đã dạy AI** trong *Cài đặt → Luật Highlight Offline*.
- **Kiểm thử & phát hành:** **62/62 unit test PASS** (+5 test `UserFeedbackLearningTest`), 0 warning, phát hành GitHub Release `v1.8.0`.

## `v1.7.0` (`versionCode = 14`) — 2026-12-13 *(Đã phát hành GitHub Release `v1.7.0`)*
- **Gộp tin nhắn cùng khung phút thành 1 ô chat (`NotificationGrouper.kt`, `FeedScreen.kt`):** Gộp hiển thị các tin cùng app + cùng người gửi/nhóm + cùng phút (`HH:mm`) theo thứ tự cũ → mới kèm badge số tin (`4 tin`), kế thừa Highlight ưu tiên cao nhất và xem đủ mốc giây trong `NotificationGroupDetailSheet`.
- **Tối giản Menu Cài đặt (`SettingsScreen.kt`):** Bỏ chú thích dài phía dưới mỗi mục, chuẩn hóa 8 mục menu 1 dòng gọn đẹp (`62dp`/`56dp`) gồm tên mục dễ hiểu + badge trạng thái.
- **Lịch tự động tóm tắt đa mốc giờ (`ScheduleConfig.kt`, `SettingsStore.kt`, `DigestScheduler.kt`, `SettingsScreen.kt`):** Hỗ trợ nút **`+ Thêm mốc giờ`** tối đa 8 mốc/ngày, tự sắp xếp, bật/tắt/sửa/xóa từng mốc và giữ nguyên dữ liệu lịch cũ.
- **Kiểm thử & phát hành:** **57/57 unit test PASS** (+4 test mới), 0 warning, phát hành GitHub Release `v1.7.0`.

## `v1.6.3` (`versionCode = 13`) — 2026-12-13 *(Đã phát hành GitHub Release `v1.6.3`)*
- **Sửa lỗi mất API Key sau khi Test AI (`SecureKeyCipher.kt`, `SettingsStore.kt`, `MainViewModel.kt`):**
  - Đồng bộ hóa truy cập `AndroidKeyStore` (`keyLock`), tự tạo lại alias khi bị vô hiệu hóa trên HyperOS và thêm fallback mã hóa cục bộ AES-256-GCM (`v2:`) để không bao giờ âm thầm trả về `""`.
  - Xác minh đọc ngược cấu hình đã lưu ngay trong `testAiConnection` và hiển thị rõ nguồn AI đang dùng chính trong `SettingsScreen.kt`.
- **Chống `503 High Demand` Gemini & Tự dự phòng đa nguồn (`GeminiProvider.kt`, `DigestRepository.kt`):**
  - Tự retry 1.5s, tự thử các model Flash dự phòng cùng hãng Gemini, và tự failover sang hãng Cloud AI khác đã nhập Key sẵn (VD: Groq) khi gặp `503`/`429`.
- **Chuẩn hóa Groq & Ollama (`LlmModels.kt`, `OpenAiCompatibleProvider.kt`, `LlmFactory.kt`, `SettingsScreen.kt`):**
  - Lọc sạch model không hỗ trợ Chat (`orpheus`, `compound`, `playai`, `embed`...) và xếp ưu tiên model chat chuẩn lên đầu; hiện chi tiết `serverMsg` lỗi `404`; retry bỏ `response_format` trên cả `400`/`422`.
  - Tự chuẩn hóa Base URL (`normalizeBaseUrl`), fallback `/api/tags` cho Ollama, nâng `readTimeout = 120s` cho Ollama, thêm hướng dẫn mở LAN 3 bước và nút điền nhanh URL.
- **Sửa kẹp ưu tiên `1..5` (`MainViewModel.kt`):** Thay `priority.coerceIn(1, 2)` còn sót thành `coerceIn(1, 5)`.
- **Kiểm thử & phát hành:** **53/53 unit test PASS** (+3 test mới), 0 warning, phát hành GitHub Release `v1.6.3`.

## `v1.6.2` (`versionCode = 12`) — 2026-12-13 *(Đã phát hành GitHub Release `v1.6.2`)*
- **Chống trùng thông báo cùng khung giờ triệt để (`AppNotificationListener.kt`, `NotificationParser.kt`, `MainViewModel.kt`, `MainActivity.kt`):**
  - Thêm `Mutex` xử lý tuần tự trong `onNotificationPosted` diệt triệt để race condition khi Zalo/HyperOS bắn 2 sự kiện cách nhau vài mili-giây.
  - Bổ sung `stripRedundantTitlePrefix` loại tiền tố lặp `"$senderOrTitle: "` trên cả `MessagingStyle` lẫn `BigText`/`PlainText` (vẫn giữ nguyên tin nhắn ẩn Zalo `"You have new messages"`).
  - Mở rộng cửa sổ dedup tuyệt đối lên 2 phút, nâng cấp `findRedundantCumulativeDuplicateIds` dọn cả bản trùng cùng phút/lệch tiền tố và tự dọn nhẹ khi `onResume`.
- **Bảng màu tự chọn & 5 mức độ ưu tiên cho Luật Highlight (`RuleEditorSheet.kt`, `HighlightEngine.kt`, `DigestRepository.kt`, `SettingsScreen.kt`):**
  - Thêm bảng pha màu tự chọn HSV 2D (`Saturation × Value`) + thanh Hue cầu vồng + nhập mã `#RRGGBB` + 14 màu gợi ý nhanh + thẻ Xem trước trực tiếp.
  - Mở rộng mức độ ưu tiên thành 5 mức (*Rất cao · Cao · Trung bình · Thấp · Rất thấp*) kèm tự động nâng cấp 1 lần cho luật cũ (`2→5`, `1→3`).
- **Kiểm thử & phát hành:** **50/50 unit test PASS** (+5 test mới), 0 warning, phát hành GitHub Release `v1.6.2` cập nhật OTA 1 chạm.

## `v1.6.1` (`versionCode = 11`) — 2026-12-13 *(Đã phát hành GitHub Release `v1.6.1`)*
- **Sửa khoảng trống khung Chat & bàn phím (`AppNav.kt`, `ChatScreen.kt`):** Bổ sung `.consumeWindowInsets(innerPadding)` trên container chính của `Scaffold` để loại bỏ tình trạng cộng dồn chiều cao `NavigationBar` với `imePadding()` khi bật bàn phím trên Android 15 edge-to-edge.
- **Đồng bộ kích thước các khung trong Cài đặt (`SettingsScreen.kt`, `AppearanceSettingsScreen.kt`, `UiThemeConfig.kt`, `RuleEditorSheet.kt`):**
  - Chuẩn hóa chiều cao tối thiểu (`84dp` Thoáng / `74dp` Gọn) và khóa tiêu đề + badge 1 dòng cho cả 8 thẻ trong `SettingsMenuHub`.
  - Chuẩn hóa lưới 2 cột trong Cài đặt Giao diện (`IntrinsicSize.Max` + `fillMaxHeight()` + `heightIn` đồng đều, bổ sung nhãn ngắn cho đủ 6 mẫu).
  - Đồng bộ `RuleEditorMenuRow` sang `NotiSurfaceCard` (`minHeight 78dp`).
- **Kiểm thử & phát hành:** **45/45 unit test PASS**, 0 warning, phát hành GitHub Release `v1.6.1` hỗ trợ cập nhật OTA trực tiếp từ `v1.6.0`.

## `v1.6.0` (`versionCode = 10`) — 2026-12-13 *(Đã phát hành GitHub Release `v1.6.0`)*
- **Memory Bank dự án:** Tạo bộ 6 tài liệu trong `memory-bank/`, thêm sơ đồ tư duy tổng hợp `memory-bank/mindmap.md` (định dạng Markmap) và cập nhật quy tắc đọc/ghi bắt buộc trong `AGENTS.md`.
- **Tự động cập nhật từ GitHub Releases (OTA):**
  - Thêm `AppUpdateModels.kt` (`VersionComparator`, `GitHubReleaseParser`), `AppUpdateManager.kt` (tải APK có `%` + kiểm tra ZIP header + `FileProvider`), `AppUpdateScheduler.kt` & `AppUpdateCheckWorker.kt` (kiểm tra nền mỗi 24h + thông báo hệ thống).
  - Thêm Banner cập nhật nổi trong `AppNav.kt`, hộp thoại `AppUpdateDialog.kt`, mục `Cập nhật ứng dụng` trong `SettingsScreen.kt` và tự tiếp tục cài đặt sau khi cấp quyền `REQUEST_INSTALL_PACKAGES`.
- **Kiểm thử & phát hành:** **45/45 unit test PASS** (+4 test `AppUpdateTest`), 0 warning, chữ ký Release V2+V3 hợp lệ, đã chép `NotiDigestAI-v1.6.0.apk` vào POCO F5 Pro và phát hành GitHub Release `v1.6.0`.

## `v1.5.0` (`versionCode = 9`) — 2026-12-12
- **Studio Giao diện & Chủ đề UI/UX (`AppearanceSettingsScreen.kt`, `UiThemeConfig.kt`, `Theme.kt`, `AppSurfaceCard.kt`):**
  - Sửa triệt để lỗi thẻ bị chìm vào nền trên cả 4 tab; áp dụng thẻ thống nhất `NotiSurfaceCard` có viền tách nền rõ ràng và chữ đạt chuẩn WCAG AA (`≥ 6.0:1`).
  - Thêm 6 mẫu UI/UX (*Material 3 Expressive*, *Material You Android 12+*, *AMOLED Đen Tuyền*, *Gemini Aura*, *Emerald Focus*, *Warm Editorial*), chế độ *Hệ thống / Tối / Sáng*, 4 kiểu thẻ (*Viền sắc nét / Nổi khối 3D / Thanh nhấn trái / Tonal*), độ tương phản & mật độ, kèm khung Xem trước trực tiếp.
  - Thêm avatar thật của ứng dụng trên thẻ thông báo (`FeedScreen` & `DigestScreen`).
  - Kiểm thử: **41/41 unit test PASS** (+3 test `UiThemeConfigTest` xác minh tương phản toán học).

## `v1.4.0` (`versionCode = 8`) — 2026-12-12
- **Sửa lặp tin Zalo (`NotificationParser.kt`, `AppNotificationListener.kt`, `DigestRepository.kt`):** Tách từng tin trong `MessagingStyle.messages`, loại lặp tên chat 1-1, dọn bản ghi cộng dồn cũ trong Room DB; giữ nguyên thông báo tin nhắn ẩn Zalo.
- **Lọc App động & AI tóm tắt tự động theo từng App (`MainViewModel.kt`, `FeedScreen.kt`, `PromptBuilder.kt`):** Tự sinh chip lọc từ các app thực tế có thông báo kèm avatar 18dp; chọn app tự hiện thẻ `AppAiSummaryCard` lưu cache Room `0ms`.
- Kiểm thử: **38/38 unit test PASS**.

## `v1.3.0` (`versionCode = 7`) — 2026-12-11 *(Đã phát hành GitHub Release `v1.3.0`)*
- Hoàn thiện Giai đoạn 4: Lịch tự động tóm tắt `WorkManager` (1–2 mốc/ngày, `BootRescheduleReceiver`, nút chạy thử ngay) & Chọn khoảng ngày linh hoạt (*Hôm nay / Hôm qua / Chọn ngày*).
- Xuất bản kho mã nguồn sạch & GitHub Release `v1.3.0` (`33/33 unit test PASS`).

## `v1.0.0` → `v1.2.x` — 2026-12-10 → 2026-12-11
- Giai đoạn 1: Khung dự án Kotlin + Compose M3 + Room 4 bảng + `AppNotificationListener` + `HighlightEngine` offline + `DemoNotificationSeeder` + `OnboardingScreen` 3 bước + ký số Release V2+V3.
- Giai đoạn 2: Quản lý luật Highlight tùy chỉnh, trang toàn màn hình nạp 100% app thật kèm avatar `LruCache`, danh sách app bỏ qua.
- Giai đoạn 3: Hệ thống AI đa nguồn 5 hãng (`Gemini`, `Groq`, `OpenAI`, `OpenRouter`, `Ollama`), tách key mã hóa `AndroidKeyStore`, cập nhật model 2026 + tải model live `GET /models`, che OTP, tóm tắt JSON 4 phần, Chat tạo luật 1 chạm (`Áp dụng / Hoàn tác`).
