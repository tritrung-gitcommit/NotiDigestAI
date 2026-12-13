# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.7.0` (`versionCode = 14`) — đã hoàn thiện & kiểm thử `57/57 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ.
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.7.0`
- **Vừa hoàn thành (`v1.7.0`):**
  1. **Gộp tin nhắn cùng khung phút thành 1 ô chat (`NotificationGrouper.kt`, `FeedScreen.kt`):** Tự gom các tin cùng app + cùng cuộc trò chuyện + cùng phút (`HH:mm`) theo đúng thứ tự cũ → mới kèm badge số tin (`4 tin`), giữ nguyên dữ liệu gốc trong Room DB và xem đủ mốc giây (`HH:mm:ss`) khi chạm chi tiết.
  2. **Tối giản Menu Cài đặt 1 dòng gọn đẹp (`SettingsScreen.kt`):** Bỏ chú thích dài phía dưới từng mục; cả 8 mục đồng đều chiều cao (`62dp`/`56dp`) gồm `[Icon · Tên mục dễ hiểu · Badge · >]`.
  3. **Lịch tự động tóm tắt đa mốc giờ (`ScheduleConfig.kt`, `SettingsStore.kt`, `DigestScheduler.kt`, `SettingsScreen.kt`):** Thêm nút **`+ Thêm mốc giờ`** (tối đa 8 mốc/ngày), tự sắp xếp, bật/tắt/sửa/xóa từng mốc, tự tương thích lịch 2 mốc cũ.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
