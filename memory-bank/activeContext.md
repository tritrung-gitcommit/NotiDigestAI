# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.8.1` (`versionCode = 16`) — đã hoàn thiện & kiểm thử `64/64 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ (`12.11 MB`).
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.8.1`
- **Vừa hoàn thành (`v1.8.1` — Sửa lỗi Xiaomi / HyperOS mất kết nối dịch vụ đọc thông báo sau cập nhật APK):**
  1. **Bộ tự phục hồi kết nối 2 tầng (`NotificationListenerRebinder.kt`):** Tự gọi `requestRebind(...)` và nếu sau 2.5s vẫn chưa kết nối thì tự chạy `toggleComponent + requestRebind` (có cooldown chống lặp 15s) để ép HyperOS bind lại `AppNotificationListener`.
  2. **Tự kích hoạt lại sau cập nhật APK & khởi động (`AndroidManifest.xml`, `BootRescheduleReceiver.kt`, `NotiDigestApp.kt`, `MainActivity.kt`, `AppNotificationListener.kt`):** Đăng ký `ACTION_MY_PACKAGE_REPLACED`, tự rebind khi `onListenerDisconnected` / `onCreate` / `onResume`, đồng bộ nhanh `activeNotifications` đang hiện trên thanh trạng thái ngay khi kết nối lại.
  3. **UX 1 chạm cho Xiaomi / HyperOS (`AppNav.kt`, `SettingsScreen.kt`, `MainViewModel.kt`):** Banner cảnh báo toàn cục + nút **"Kích hoạt lại dịch vụ ngay"** 1 chạm trong *Cài đặt → Quyền hệ thống* + lối tắt mở thẳng **Tự khởi chạy (Autostart)** riêng cho thiết bị Xiaomi/Redmi/POCO.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
