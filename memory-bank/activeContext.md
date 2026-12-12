# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.6.0` (`versionCode = 10`) — đã hoàn thiện & kiểm thử `45/45 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ.
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.6.0` (đã gồm trọn bộ tính năng `v1.4.0` + `v1.5.0` + `v1.6.0` + `memory-bank/`).
- **Vừa hoàn thành:**
  1. Xây dựng bộ **Memory Bank** (`memory-bank/` gồm 6 tài liệu + sơ đồ tổng hợp `memory-bank/mindmap.md` mở bằng Markmap) và chuẩn hóa quy tắc bắt buộc đọc/cập nhật trong `AGENTS.md`.
  2. Tích hợp **In-App Auto-Updater từ GitHub Releases** (`AppUpdateManager`, `AppUpdateCheckWorker`, `AppUpdateDialog`, Banner cập nhật nổi, mục `Cập nhật ứng dụng` trong Cài đặt, `FileProvider`).
  3. Chép `NotiDigestAI-v1.6.0.apk` vào `Download` trên POCO F5 Pro & xuất bản GitHub Release `v1.6.0`.
- **Lưu ý phiên kế tiếp:**
  - Mọi phiên bản mới phát hành lên GitHub Releases (`v1.6.1+` / `v1.7.0+`, ký cùng `keystore/notidigest-release.jks`) sẽ tự động hiện thông báo cập nhật ngay trên máy người dùng đang cài `v1.6.0`.
  - Nhớ đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và cập nhật `activeContext.md` + `changelog.md` sau mỗi lần sửa code.
