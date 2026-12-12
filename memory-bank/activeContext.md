# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.6.2` (`versionCode = 12`) — đã hoàn thiện & kiểm thử `50/50 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ.
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.6.2`
- **Vừa hoàn thành (`v1.6.2`):**
  1. **Chống trùng thông báo cùng khung giờ triệt để:** Dùng `Mutex` khóa tuần tự trong `AppNotificationListener.onNotificationPosted` (diệt race condition đa luồng khi Zalo bắn 2 sự kiện cách nhau vài mili-giây), mở rộng cửa sổ dedup 2 phút, thêm `stripRedundantTitlePrefix` loại tiền tố lặp tên nhóm/người gửi trên mọi đường parse (vẫn giữ nguyên tin nhắn ẩn Zalo), và tự dọn trùng cũ khi `onResume`.
  2. **Màu thẻ nổi bật có Bảng màu tự chọn (`CustomColorPickerSubPage`):** Live Preview thẻ Highlight + 14 màu chọn nhanh + bảng pha màu 2D `Saturation × Value` chạm/kéo + thanh cầu vồng `Hue` + ô nhập mã `#RRGGBB`.
  3. **Thang 5 mức độ ưu tiên (`HighlightPriority`):** *Rất cao (5) · Cao (4) · Trung bình (3) · Thấp (2) · Rất thấp (1)* kèm tự động nâng cấp 1 lần cho các luật cũ (`2→5`, `1→3`).
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
