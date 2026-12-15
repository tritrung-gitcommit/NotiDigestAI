# Architectural Decisions & Lessons Learned — NotiDigest AI

Ghi nhận các quyết định kỹ thuật đã thống nhất với người dùng để tránh đảo ngược hoặc lặp lại lỗi cũ:

1. **Giữ nguyên thông báo tin nhắn ẩn của Zalo (`v1.4.0`):**
   - KHÔNG lọc bỏ thông báo có nội dung `"You have new messages"` hoặc `"Bạn có tin nhắn mới"` — đây là cơ chế thông báo của cuộc trò chuyện bị ẩn trên Zalo và người dùng cần hiển thị bình thường.
2. **Sửa lặp tin Zalo bằng cách tách từng phần tử `MessagingStyle` (`v1.4.0`):**
   - Zalo gửi `MessagingStyle` cộng dồn `[msg1]` → `[msg1, msg2]` → `[msg1, msg2, msg3]`.
   - `NotificationParser.parseAll` tách riêng từng tin theo timestamp & hash riêng, bỏ tiền tố lặp tên ở chat 1-1 (giữ tiền tố tên thành viên trong chat nhóm), kết hợp `extractIncrementalNewLines` cho các app cộng dồn `BigText` và `cleanupCumulativeDuplicates()` dọn bản ghi cộng dồn cũ khi khởi động app.
3. **Bộ lọc app động & Tóm tắt AI tự động theo từng app (`v1.4.0`):**
   - Tab `Thông báo` luôn giữ `Tất cả` và `Highlight`, còn lại tự sinh chip từ các app thực tế có thông báo trong khoảng ngày (kèm avatar thật 18dp & số lượng).
   - Chọn chip app bất kỳ tự hiển thị `AppAiSummaryCard` lưu cache Room (`app:{storageKey}:{packageName}`), debounce `350ms`, không gọi lại AI nếu chưa có tin mới.
4. **Cấu hình AI đa nguồn cập nhật chuẩn 2026 (`v1.2.x`):**
   - Model `gemini-2.5-flash` / `2.5-pro` đã ngừng hỗ trợ từ cuối 2026; mặc định dùng `gemini-3.5-flash-lite` có tự migrate cấu hình cũ + nút tải danh sách model live từ API (`GET /models`).
   - API Key mã hóa riêng từng hãng bằng `AndroidKeyStore`, đổi qua lại không mất key.
5. **UX Cài đặt gọn & Trang toàn màn hình (`v1.2.x`):**
   - Chuyển `RuleEditor` và `ExcludedApps` từ `ModalBottomSheet` sang trang con toàn màn hình để loại bỏ hoàn toàn lỗi vuốt xuống bị đóng mất màn hình đang sửa.
   - Nạp 100% app thật trên điện thoại kèm avatar `LruCache`, bỏ danh sách app gợi ý cứng gây nhiễu.
6. **Hệ thống Giao diện 6 mẫu + Tách nền chuẩn WCAG (`v1.5.0`):**
   - Lỗi cũ: `background = #0B1120` vs `surface = #111827` (chênh sáng ~6/255) khiến thẻ bị chìm.
   - Chuẩn bắt buộc mới (được kiểm tra tự động trong `UiThemeConfigTest`): mọi bộ màu Sáng/Tối đều phải đạt `avgChannelDelta(background, cardBackground) ≥ 12/255`, viền tách rõ `≥ 22/255`, độ tương phản chữ tiêu đề `≥ 7.0:1` và chữ nội dung `≥ 6.0:1`.
   - Mọi thẻ trong app dùng thống nhất `NotiSurfaceCard` để tự động nhận thay đổi Preset / Sáng-Tối / 4 Kiểu thẻ / Tương phản / Mật độ theo thời gian thực.
7. **Tự động cập nhật APK từ GitHub Releases (`v1.6.0`):**
   - Dùng GitHub API công khai `/repos/tritrung-gitcommit/NotiDigestAI/releases/latest` (không cần server trung gian), kiểm tra khi mở app (cooldown 6h) + nền mỗi 24h (`WorkManager`), tải APK vào `cacheDir/apk_updates/` có tiến trình `%`, cài đặt qua `FileProvider` chuẩn Android 8–15.
   - Ký tất cả bản phát hành bằng cùng keystore cục bộ để cập nhật đè mượt mà, giữ nguyên 100% dữ liệu & quyền.
8. **Chống trùng đa luồng & Thang 5 mức ưu tiên (`v1.6.2`):**
   - Mọi sự kiện `onNotificationPosted` PHẢI đi qua `Mutex` tuần tự để chặn race condition khi Zalo/HyperOS phát 2 sự kiện cách nhau vài mili-giây; đồng thời chuẩn hóa loại bỏ tiền tố lặp `"$senderOrTitle: "` trên mọi đường parse trước khi tính `contentHash`.
   - Luật Highlight hỗ trợ thang 5 mức (`5 = Rất cao` → `1 = Rất thấp`, tất cả `> 0` để giữ nguyên schema Room DB v1) kèm cờ tự động migrate 1 lần (`priority_scale_v2_migrated`) cho thiết bị cũ, và bảng màu tự chọn HSV + Hex 100% Jetpack Compose native.
9. **Lưu bền API Key, Tự dự phòng đa nguồn AI & Chuẩn hóa Ollama (`v1.6.3`):**
   - `SecureKeyCipher` phải đồng bộ `keyLock`, tự khôi phục `AndroidKeyStore` khi HyperOS vô hiệu hóa alias và có fallback AES-256-GCM (`v2:`) để tuyệt đối không làm mất API Key thành chuỗi rỗng.
   - `GeminiProvider` tự retry 1.5s + thử model Flash dự phòng khi `503 High Demand`, và `DigestRepository` tự failover sang hãng Cloud AI khác đã nhập Key sẵn (VD: Groq) khi gặp `503`/`429`.
   - `OpenAiCompatibleProvider` tự chuẩn hóa URL (`/openai/v1` cho Groq, `/v1` cho Ollama), lọc bỏ model non-chat (`orpheus`/`compound`/`embed`), hỗ trợ Ollama `/api/tags` và cấp riêng `readTimeout = 120s`.
10. **Bộ Luật Cá Nhân tự gom theo 5 mức ưu tiên & Trí nhớ học từ đánh giá (`v1.8.0`):**
   - Bảng Room `user_feedback` nâng cấp qua `MIGRATION_1_2` không phá hủy dữ liệu cũ; mọi dữ liệu đánh giá trước khi đưa vào Prompt AI đều phải đi qua `maskSensitiveOtp`.
   - Khi người dùng nhấn giữ mẫu tin ở Tab Tóm tắt hoặc Tab Thông báo để đánh giá & đẩy sang Tab Hỏi AI mà không đặt tên nhóm riêng, AI mặc định gom vào **Bộ Luật Cá Nhân** (`Cá nhân · Rất cao`, `Cá nhân · Cao`, `Cá nhân · Trung bình`, `Cá nhân · Thấp`, `Cá nhân · Rất thấp`, tối đa 5 luật gọn gàng).
   - `DigestRepository.applyProposedRule` tự gộp chống trùng vào luật trùng tên, tự chuyển mức VIP sender khi nâng/hạ mức giữa các bucket `Cá nhân · *`, và lưu `RuleApplySnapshot` để **Hoàn tác** khôi phục chính xác 100%.
11. **Tự phục hồi `NotificationListenerService` trên Xiaomi / HyperOS sau khi cập nhật APK (`v1.8.1`):**
   - Xiaomi HyperOS thường giữ trạng thái unbind sau `MY_PACKAGE_REPLACED` dù quyền vẫn tích xanh (khác Samsung One UI tự rebind).
   - Luôn giữ `ACTION_MY_PACKAGE_REPLACED` trong `BootRescheduleReceiver`, kết hợp tự phục hồi 2 tầng trong `NotificationListenerRebinder` (`requestRebind` → sau `2.5s` nếu vẫn mất kết nối thì toggle component `DONT_KILL_APP` + `requestRebind`, có cooldown 15s chống loop), đồng bộ `activeNotifications` trong `onListenerConnected()`, và giữ nút **"Kích hoạt lại dịch vụ ngay"** + lối tắt **Autostart Xiaomi** trong *Quyền hệ thống*.
