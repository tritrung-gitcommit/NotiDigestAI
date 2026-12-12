# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.6.1` (`versionCode = 11`) — đã hoàn thiện & kiểm thử `45/45 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ.
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.6.1`
- **Vừa hoàn thành (`v1.6.1`):**
  1. Sửa triệt để khoảng trống đen giữa ô nhập Chat và bàn phím bằng `.consumeWindowInsets(innerPadding)` trong `AppNav.kt` + tinh gọn padding thanh nhập trong `ChatScreen.kt`.
  2. Chuẩn hóa kích thước đồng đều cho toàn bộ khung trong mục **Cài đặt** (`SettingsMenuRow` `minHeight 84dp/74dp`, khóa 1 dòng tiêu đề/badge), lưới 2 cột trong **Cài đặt Giao diện** (`IntrinsicSize.Max` + `fillMaxHeight()` + badge đồng đều cho 6 mẫu) và **Chỉnh sửa luật Highlight** (`RuleEditorMenuRow` `minHeight 78dp`).
  3. Xuất bản **GitHub Release `v1.6.1`** để người dùng đang cài `v1.6.0` có thể test trực tiếp tính năng **tự động cập nhật OTA trong app**.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
