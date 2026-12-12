# Tech Context & Build Environment — NotiDigest AI

## Môi trường máy phát triển (Windows PowerShell 5.1)
- **Workspace:** `c:\Users\Admin\Desktop\NotiDigestAI`
- **Java JDK 17:** `C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot` (đã cấu hình trong `.vscode/settings.json`).
- **Android SDK 35:** `C:\Users\Admin\AppData\Local\Android\Sdk` (`platform-tools`, `platforms/android-35`, `build-tools/35.0.0`, đã khai báo trong `local.properties` ngoài Git).
- **Gradle Wrapper:** Gradle `8.11.1` (`gradlew.bat`).
- **GitHub CLI:** `gh` (`C:\Program Files\GitHub CLI\gh.exe`), đã đăng nhập tài khoản `tritrung-gitcommit`.

## Lệnh build & kiểm thử chuẩn
Lưu ý: trên môi trường sandbox Windows, lệnh Gradle, `gh`, và chép MTP sang điện thoại cần chạy ngoài sandbox (`BypassSandbox: true`).

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
$env:ANDROID_HOME='C:\Users\Admin\AppData\Local\Android\Sdk'
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --no-daemon
```

## Ký số Release & Cài đặt lên POCO F5 Pro (HyperOS)
- **Keystore cục bộ (đã gitignore):** `keystore/notidigest-release.jks` + `keystore.properties` (`CN=NotiDigest AI`, ký chuẩn V2 + V3).
- **Lý do bắt buộc xuất bản Release đã ký:** Bản Debug (`debuggable=true`) dễ bị HyperOS/Play Protect báo `"The app wasn't installed"`. Dùng chung 1 keystore cố định cho mọi bản Release giúp người dùng (và trình OTA tự cập nhật) **cài đè trực tiếp không mất dữ liệu hay quyền**.
- **Kiểm tra chữ ký:**
  ```powershell
  & 'C:\Users\Admin\AppData\Local\Android\Sdk\build-tools\35.0.0\apksigner.bat' verify --verbose "app\build\outputs\apk\release\NotiDigestAI-vX.Y.Z.apk"
  ```
- **Chép APK vào POCO F5 Pro qua Windows MTP:** dùng COM `Shell.Application` (`NameSpace(17)` → `*POCO*` → `*Internal*` → `Download` → `CopyHere($srcFile, 20)`), sau đó xác minh lại kích thước cột `[2] Size` và `[3] Modified`.

## Quy tắc Git & Bảo mật
- **Danh tính Git cục bộ của repo:** `tritrung-gitcommit <tritrung-gitcommit@users.noreply.github.com>` (không lộ email cá nhân/công việc).
- **Tuyệt đối không commit vào Git:** `keystore/`, `keystore.properties`, `local.properties`, `.vscode/`, `*.jks`, `*.apk` (file `.apk` chỉ đính kèm lên GitHub Releases).
- **Lệnh kiểm tra GitHub Release (`gh` 2.106+):** dùng `--json url,tagName,isDraft,assets` (không dùng field `isLatest`).
