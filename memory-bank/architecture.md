# Architecture & File Map — NotiDigest AI

## Kiến trúc tổng thể
Ứng dụng theo mô hình **Single-Activity Jetpack Compose + MVVM + Offline-first Repository**:

`NotificationListenerService` / `WorkManager` / `UI` → `DigestRepository` → `Room DB (5 bảng · v2)` + `SettingsStore (DataStore)` + `LlmProvider` + `AppUpdateManager`

## Bản đồ mã nguồn (File Map)

### Điểm khởi chạy & Điều hướng
- `app/src/main/java/com/notidigest/ai/NotiDigestApp.kt` — Khởi tạo singleton `AppDatabase`, `SettingsStore`, `HighlightEngine`, `InstalledAppsProvider`, `DigestRepository`, kênh thông báo & đồng bộ `WorkManager` (`DigestScheduler` + `AppUpdateScheduler`).
- `app/src/main/java/com/notidigest/ai/MainActivity.kt` — `ComponentActivity` duy nhất; bọc `NotiDigestTheme(uiState.uiThemeConfig)`, quản lý quyền Android, xử lý deep-link (`EXTRA_OPEN_DIGEST`, `EXTRA_OPEN_APP_UPDATE`) và tự tiếp tục cài APK sau khi user cấp quyền `REQUEST_INSTALL_PACKAGES`.
- `app/src/main/java/com/notidigest/ai/ui/navigation/AppNav.kt` — 4 tab chính (`Tóm tắt`, `Hỏi AI`, `Thông báo`, `Cài đặt`), Banner cập nhật ứng dụng nổi trên đầu, hộp thoại `AppUpdateDialog`.

### Tầng Dữ liệu Cục bộ (`data/db`, `data/prefs`, `data/apps`, `data/demo`)
- `data/db/Entities.kt` — 5 bảng Room: `notifications`, `highlight_rules`, `daily_summaries` (lưu cả tóm tắt theo khoảng ngày lẫn cache tóm tắt theo từng app `app:{storageKey}:{packageName}`), `chat_messages`, `user_feedback` (đánh giá mức quan trọng & comment cá nhân cho AI học).
- `data/db/Daos.kt` — Truy vấn Flow/Suspend theo khoảng ngày, theo app, chống trùng, dọn bản ghi cộng dồn cũ & quản lý `UserFeedbackDao`.
- `data/db/AppDatabase.kt` — Singleton Room DB (`version = 2` kèm `MIGRATION_1_2` an toàn không mất dữ liệu) + tự seed luật mặc định `"Công việc"`.
- `data/prefs/SettingsStore.kt` — DataStore Preferences: onboarding, app bỏ qua, che OTP, cấu hình riêng từng hãng AI, lịch `WorkManager`, cấu hình giao diện `UiThemeConfig`, cấu hình tự cập nhật OTA.
- `data/prefs/SecureKeyCipher.kt` — Mã hóa/giải mã API Key cục bộ bằng `AndroidKeyStore` AES-256-GCM.
- `data/apps/InstalledAppsProvider.kt` — Quét 100% ứng dụng thật cài trên điện thoại + bộ nhớ đệm `LruCache` cho icon `ImageBitmap`.
- `data/demo/DemoNotificationSeeder.kt` — Tạo/xóa 10 thông báo mẫu tiếng Việt phục vụ kiểm thử nhanh.

### Tầng AI Đa Nguồn (`data/ai`)
- `data/ai/LlmModels.kt` — `AiProviderType` (5 hãng + model mặc định 2026 + auto-migration model cũ), `AiConfig`, `AllAiProfiles`, `StructuredDailyDigest`, `AppAiSummary`, `ProposedRuleAction`, `ChatScope`.
- `data/ai/LlmProvider.kt` — Interface chuẩn cho mọi hãng AI (`generateCompletion`, `listAvailableModels`).
- `data/ai/GeminiProvider.kt` — Gọi Google Gemini API + tải danh sách model live (`GET /models`).
- `data/ai/OpenAiCompatibleProvider.kt` — Gọi Groq / OpenAI / OpenRouter / Ollama Local Wi-Fi.
- `data/ai/LlmFactory.kt` — Điều phối khởi tạo provider theo `AiConfig`.
- `data/ai/PromptBuilder.kt` — Che OTP (`maskOtp`), tạo prompt tóm tắt ngày 4 phần, tóm tắt theo từng app, chat kèm bóc tách thẻ đề xuất luật Highlight 1 chạm, tiêm bộ nhớ đánh giá cá nhân (`formatUserFeedbackForPrompt`) & tạo tin nhắn dạy AI (`buildFeedbackTrainingChatMessage`).

### Tầng Tự Động Cập Nhật OTA (`data/update`, `worker`)
- `data/update/AppUpdateModels.kt` — `AppUpdateInfo`, `UpdateDownloadState`, `VersionComparator` (SemVer), `GitHubReleaseParser`.
- `data/update/AppUpdateManager.kt` — Kiểm tra GitHub Releases API `/releases/latest`, tải `.apk` có tiến trình `%` vào `cacheDir/apk_updates/`, xác thực magic bytes ZIP, mở trình cài đặt qua `FileProvider`.
- `worker/AppUpdateScheduler.kt` & `worker/AppUpdateCheckWorker.kt` — Kiểm tra nền định kỳ mỗi 24h khi có mạng & đẩy thông báo hệ thống khi có bản mới.

### Tầng Đọc Thông Báo, Nghiệp Vụ & Hẹn Giờ (`service`, `domain`, `worker`)
- `service/NotificationParser.kt` — Tách từng dòng `MessagingStyle.messages` (sửa lỗi lặp tin cộng dồn Zalo), bỏ tiền tố tên lặp ở chat 1-1, trích dòng mới khi cộng dồn, giữ nguyên tin ẩn Zalo, tạo hash SHA-256.
- `service/AppNotificationListener.kt` — `NotificationListenerService` (`android:exported="true"`), khóa `Mutex` tuần tự, lọc `isOngoing` & group summary rỗng, chống trùng 2 phút / 30 phút cho history stack, đồng bộ `activeNotifications` khi kết nối lại và tự `requestRebind` khi bị ngắt.
- `service/NotificationListenerRebinder.kt` — Tự phục hồi kết nối `NotificationListenerService` 2 tầng (`requestRebind` + toggle component có cooldown 15s) đặc trị lỗi kẹt unbind trên Xiaomi / HyperOS và lối tắt mở thẳng trang **Tự khởi chạy (Autostart)**.
- `domain/HighlightEngine.kt` — Bộ chấm điểm luật Highlight offline thang 5 mức theo app, VIP sender, từ khóa + quy ước tên **Bộ Luật Cá Nhân** (`Cá nhân · <Mức>`) & gộp/gỡ token chống trùng tiếng Việt.
- `domain/NotificationGrouper.kt` — Gộp các tin nhắn cùng app + cùng cuộc trò chuyện + cùng khung phút (`HH:mm`) thành 1 ô chat trên Tab Thông báo.
- `domain/DateRangeSelection.kt` — Khoảng ngày linh hoạt (*Hôm nay / Hôm qua / Từ ngày–Đến ngày*).
- `worker/ScheduleConfig.kt`, `DigestScheduler.kt`, `DailyDigestWorker.kt`, `BootRescheduleReceiver.kt` — Lịch tự tóm tắt đa mốc giờ (tối đa 8 mốc/ngày) bằng `WorkManager`, tự khôi phục lịch & tự rebind dịch vụ đọc thông báo sau `BOOT_COMPLETED` và `MY_PACKAGE_REPLACED`.
- `data/repository/DigestRepository.kt` — Trung tâm điều phối toàn bộ luồng dữ liệu, AI, Highlight, dọn trùng cũ, cache tóm tắt theo app.

### Tầng Giao Diện (`ui/theme`, `ui/viewmodel`, `ui/screens`)
- `ui/theme/UiThemeConfig.kt` — 6 mẫu giao diện (`MATERIAL_EXPRESSIVE`, `MATERIAL_YOU`, `AMOLED_BLACK`, `GEMINI_AURA`, `EMERALD_FOCUS`, `WARM_EDITORIAL`), `ThemeMode`, `CardStyle` (4 kiểu), `ContrastLevel`, `LayoutDensity`, bảng màu `ThemePalettes` chuẩn WCAG.
- `ui/theme/Theme.kt` — `NotiDigestTheme`, `LocalUiThemeConfig`, `LocalExtendedColors`, hỗ trợ `dynamicDarkColorScheme`/`dynamicLightColorScheme` Android 12+ & đồng bộ Status/Nav Bar.
- `ui/theme/AppSurfaceCard.kt` — Thẻ nền tảng `NotiSurfaceCard` tách nền sắc nét thống nhất toàn app, hỗ trợ `onLongClick` rung nhẹ.
- `ui/viewmodel/MainViewModel.kt` — StateFlow hợp nhất toàn app (`MainUiState`), lọc app động, debounce tự tóm tắt AI theo app (`350ms`), kiểm tra & tải cập nhật OTA, luồng đánh giá mẫu tin & dạy AI (`submitUserFeedback`).
- `ui/screens/DigestScreen.kt` — Tab 1: Tóm tắt AI 4 phần + Highlight offline + chọn khoảng ngày + nhấn giữ từng mục để đánh giá & dạy AI.
- `ui/screens/ChatScreen.kt` — Tab 2: Hỏi AI + Thẻ xác nhận tạo/gộp luật 1 chạm kèm mức ưu tiên (`Áp dụng` / `Hoàn tác`).
- `ui/screens/FeedScreen.kt` — Tab 3: Dòng thông báo gộp cùng phút + chip lọc app động có avatar thật + thẻ `AppAiSummaryCard` + nhấn giữ ô tin / nút đánh giá dạy AI trong trang chi tiết.
- `ui/screens/FeedbackTrainingSheet.kt` — Bảng chọn 6 mức quan trọng + comment cá nhân + chip gợi ý để lưu trí nhớ AI và đẩy sang Tab Hỏi AI.
- `ui/screens/SettingsScreen.kt` — Tab 4: Menu gọn mở các trang con toàn màn hình (Giao diện, Cập nhật ứng dụng, Quyền hệ thống, AI đa nguồn, Lịch tự động, Luật Highlight, Riêng tư, Demo Seeder).
- `ui/screens/AppearanceSettingsScreen.kt` — Studio tùy biến giao diện có khung Xem trước trực tiếp.
- `ui/screens/AppUpdateDialog.kt` — Hộp thoại cập nhật APK + thanh tiến trình tải + banner cập nhật.
- `ui/screens/RuleEditorSheet.kt` (`RuleEditorScreen`) & `ExcludedAppsSheet.kt` (`ExcludedAppsScreen`) — Trang toàn màn hình chọn app thật có avatar.
- `ui/screens/DateRangePickerModal.kt` & `OnboardingScreen.kt` — Chọn khoảng ngày & hướng dẫn cấp quyền 3 bước.
