# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.8.2` (`versionCode = 17`) — đã hoàn thiện & kiểm thử `65/65 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ (`12.11 MB`).
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.8.2`
- **Vừa hoàn thành (`v1.8.2` — Vòng tròn đỏ kèm số trên Tab Cài đặt & Tự phát hiện cập nhật nhanh 15 phút):**
  1. **Badge số đỏ (`1`, `2`, `3`) trên icon Tab `Cài đặt` (`AppNav.kt`, `MainViewModel.kt`):** Tự động đếm 3 nhóm cần chú ý qua `SettingsAttentionSummary`: *Có bản cập nhật ứng dụng mới*, *Quyền hệ thống thiếu hoặc dịch vụ đọc thông báo mất kết nối* (có chống chớp 3 giây khi mới mở app), *Nguồn AI chưa cấu hình*.
  2. **Chấm tròn đỏ trên từng mục tương ứng trong Menu Cài đặt (`SettingsScreen.kt`):** Hiển thị chấm đỏ `10dp` nổi trên góc icon của **Cập nhật ứng dụng**, **Quyền hệ thống** (đổi badge đỏ `"Mất kết nối"` khi đủ 3/3 quyền nhưng bị ngắt listener) và **Nguồn AI & API Key**, kèm dòng tóm tắt ngắn gọn dưới tiêu đề *"Cài đặt"*.
  3. **Tự kiểm tra cập nhật mỗi 15 phút khi mở lại app (`AppUpdateManager.kt`, `MainActivity.kt`):** Giảm `AUTO_CHECK_COOLDOWN_MS` từ `6 giờ` → `15 phút` và gọi `checkForUpdateIfStale()` trong `onResume()` để vừa có bản mới trên GitHub là chấm đỏ tự hiện lên ngay không cần bấm check tay.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
