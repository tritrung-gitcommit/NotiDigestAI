# Active Context — NotiDigest AI

- **Phiên bản mới nhất:** `v1.6.3` (`versionCode = 13`) — đã hoàn thiện & kiểm thử `53/53 unit test PASS`, `0 warning`, chữ ký Release V2+V3 hợp lệ.
- **Bản công khai trên GitHub:** `https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.6.3`
- **Vừa hoàn thành (`v1.6.3`):**
  1. **Sửa triệt để lỗi mất API Key sau khi Test Groq thành công (`SecureKeyCipher.kt`, `SettingsStore.kt`, `MainViewModel.kt`):** Đồng bộ hóa khóa `AndroidKeyStore`, tự khôi phục alias khi ROM HyperOS vô hiệu hóa, bổ sung mã hóa dự phòng AES-256-GCM (`v2:`) để không bao giờ âm thầm trả về `""`, và xác minh đọc ngược DataStore ngay trong `testAiConnection`.
  2. **Chống nghẽn Gemini `503 High Demand` & Tự dự phòng đa nguồn (`GeminiProvider.kt`, `DigestRepository.kt`):** Tự chờ 1.5s retry, tự thử model Flash dự phòng cùng hãng Gemini, và tự động chuyển dự phòng sang hãng Cloud AI khác đã nhập Key sẵn (VD: Groq) nếu vẫn `503`/`429`.
  3. **Chuẩn hóa Groq & Ollama (`LlmModels.kt`, `OpenAiCompatibleProvider.kt`, `LlmFactory.kt`, `SettingsScreen.kt`):** Lọc model non-chat (`orpheus`, `compound`, `playai`, `embed`...) & ưu tiên `llama-3.3-70b-versatile` lên đầu, hiển thị chi tiết `serverMsg` lỗi `404`, tự chuẩn hóa URL (`/openai/v1`, `/v1`, `http://`), hỗ trợ Ollama `/api/tags`, timeout `120s`, thẻ hướng dẫn 3 bước mở LAN và sửa kẹp ưu tiên `1..5` khi lưu luật Highlight.
- **Lưu ý phiên kế tiếp:**
  - Luôn đọc `memory-bank/activeContext.md` + `architecture.md` đầu phiên và đồng bộ `activeContext.md`, `changelog.md`, `mindmap.md` sau mỗi lần sửa code.
