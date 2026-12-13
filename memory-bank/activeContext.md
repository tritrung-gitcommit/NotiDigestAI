# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.8.0` (`versionCode = 15`) — đã hoàn thiện & kiểm thử `62/62 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ (`12.11 MB`).
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.8.0`
- **Vừa hoàn thành (`v1.8.0`):**
  1. **Nhấn giữ (đè chọn) mẫu tin để Đánh giá & Dạy AI học (`FeedbackTrainingSheet.kt`, `AppSurfaceCard.kt`, `DigestScreen.kt`, `FeedScreen.kt`):**
     - Hỗ trợ nhấn giữ rung nhẹ trên mọi mục trong **Tab Tóm tắt** (*Nổi bật*, *Việc cần làm*, *Tóm tắt theo App*, *Highlight Offline*) và mọi ô tin trong **Tab Thông báo** (kèm nút đánh giá ngay trong trang chi tiết tin).
     - Chọn 6 mức quan trọng (`5 = Rất cao` → `1 = Rất thấp` + `0 = Không quan trọng / Bỏ qua`) + nhập comment cá nhân + 4 chip gợi ý 1 chạm.
  2. **Bộ Luật Cá Nhân tự gom theo mức ưu tiên (`HighlightEngine.kt`, `DigestRepository.kt`, `ChatScreen.kt`, `SettingsScreen.kt`):**
     - Khi bấm **Đẩy vào Hỏi AI & Tạo luật**, lưu đánh giá vào Room DB (`user_feedback`, `Migration 1→2` an toàn không mất dữ liệu) → tự mở **Tab Hỏi AI** → AI phân tích & trả về **Thẻ đề xuất luật 1 chạm** mặc định gom vào bộ `Cá nhân · <Mức>` (`Cá nhân · Rất cao` → `Cá nhân · Rất thấp`, tối đa 5 luật gọn gàng; vẫn tôn trọng tên nhóm riêng nếu user yêu cầu).
     - Tự gộp chống trùng, tự chuyển mức nếu cùng người gửi đổi mức ưu tiên, hỗ trợ **Hoàn tác** khôi phục chính xác 100% (`RuleApplySnapshot`).
  3. **Trí nhớ học của AI (`PromptBuilder.kt`, `SettingsScreen.kt`):**
     - Tự động tiêm tối đa 20 đánh giá gần nhất (đã che OTP) vào các Prompt **Tóm tắt ngày**, **Tóm tắt theo App** và **Hỏi AI** để AI học gu ưu tiên lâu dài.
     - Thêm mục quản lý **Bộ Luật Cá Nhân** và **Đánh giá đã dạy AI** trong *Cài đặt → Luật Highlight Offline*.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
