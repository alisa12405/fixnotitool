# Đặc tả Thiết kế Hệ thống — FixXimi Tool (v2.0)

- **Tên ứng dụng:** FixXimi Tool
- **Application ID / Package:** `com.hangn05.fixximitool`
- **Ngôn ngữ & Công cụ nền tảng:** Kotlin `2.2.10`, Android Gradle Plugin `9.5.3`, Gradle Wrapper `9.6.0`, Java `11`
- **Phạm vi SDK:** `minSdk 34` (Android 14), `targetSdk 36`, `compileSdk 36`
- **Giao diện:** Jetpack Compose + Material 3 (Dynamic Color + Dark Mode)
- **Kiến trúc đặc quyền:** **100% Non-Root (`UID 2000`)** — **Tích hợp sẵn Embedded Wireless ADB / Shizuku-compatible Core ngay trong APK** (không cần cài thêm ứng dụng Shizuku rời)
- **Kênh phân phối:** Sideload APK / GitHub Release (chưa public lên Google Play Store)
- **Mục tiêu ưu tiên tối đa:** Thông báo đẩy (FCM) phản hồi tức thì (*"Noti nổ đanh đách"*), **Chế độ An toàn Ngân hàng / VNeID (Stealth Mode)** tắt sạch Debug sau khi fix, **App Cầu Nối sống 24/7**, và **Tự duy trì qua Reboot**.
- **Trạng thái tài liệu:** **v2.0 — Đã chốt thiết kế, sẵn sàng triển khai Phase 1.**

---

## 1. Tổng quan, Quyết định đã chốt & Bối cảnh bài toán

### 1.1. Mục tiêu ứng dụng
**FixXimi Tool** là ứng dụng độc lập (All-in-One Standalone APK) giúp người dùng điện thoại Xiaomi / Redmi / POCO chạy **HyperOS ROM nội địa Trung Quốc (CN ROM)** khắc phục triệt để tình trạng trễ/mất thông báo đẩy của **Google Play Services (GMS / FCM)** và các ứng dụng quan trọng (Zalo, Messenger, Telegram, WhatsApp, Gmail, app ngân hàng...) mà **không cần Unlock Bootloader, không cần Root, và không cần cài app Shizuku bên ngoài**.

### 1.2. Phân tích cơ chế lỗi thông báo trên HyperOS China ROM
Trên HyperOS CN ROM, chuỗi thông báo đẩy FCM đi qua: `FCM Server -> com.google.android.gms (.persistent socket) -> Broadcast c2dm.RECEIVE -> App đích -> NotificationManager`. Chuỗi này bị phá vỡ tại **4 điểm nghẽn chính**:

```mermaid
flowchart LR
    FCM["FCM Server"] -->|"Persistent Socket"| GMS["Google Play Services (com.google.android.gms)"]
    GMS -->|"Broadcast c2dm.RECEIVE"| APP["App đích (Zalo, Messenger, Gmail...)"]
    APP -->|"notify()"| NM["NotificationManager / UI"]

    B1["1. Greezer & gms_limiter\nĐóng băng UID sau khi tắt màn hình"] -.->|"Cắt socket / ERR_IO_FIN"| GMS
    B2["2. PowerKeeper ghi đè\nXóa GMS khỏi MILLET_NO_RESTRICT_APP"] -.->|"Gỡ miễn trừ"| GMS
    B3["3. AOSP Doze & AppOps\nDeviceIdle, Standby Bucket, RUN_ANY_IN_BACKGROUND"] -.->|"Hạn chế mạng & wakelock"| GMS
    B3 -.->|"Hạn chế chạy nền"| APP
    B4["4. Rào cản HyperOS UI\nAutostart (10008), Battery Saver, Recents Cleaner, Lockscreen Noti"] -.->|"Chặn đánh thức / Kill process"| APP
```

1. **Greezer (`GreezeManagerService`) & `gms_limiter`:** Đóng băng UID của `com.google.android.gms` và ứng dụng nền chỉ sau ~10–30 giây tắt màn hình, làm đứt socket FCM (`ERR_IO_FIN`) hoặc chặn broadcast đánh thức app.
2. **PowerKeeper (`com.miui.powerkeeper`) ghi đè `MILLET_NO_RESTRICT_APP`:** Định kỳ tái tạo bảng whitelist và xóa `com.google.android.gms` khỏi danh sách không hạn chế.
3. **Cơ chế tiết kiệm pin chuẩn AOSP:** Doze Mode (`deviceidle`), App Standby Buckets (`rare` / `restricted`), AppOps (`WAKE_LOCK`, `RUN_ANY_IN_BACKGROUND`, `RUN_IN_BACKGROUND`, `START_FOREGROUND`).
4. **Rào cản đặc thù HyperOS CN ROM:** Autostart mặc định tắt (`10008`), MIUI Battery Saver, Recents Cleaner (vuốt xóa đa nhiệm giết luôn tiến trình), và quyền thông báo màn hình khóa / thông báo nổi bị ẩn mặc định.

### 1.3. Bốn trụ cột thiết kế cốt lõi (Architectural Pillars)
1. **All-in-One Embedded Wireless ADB (Không cần cài Shizuku rời):**
   - Tích hợp sẵn cơ chế ghép đôi Wireless Debugging (`mDNS + SPAKE2 + TLS`) và Local Loopback ADB Client (`127.0.0.1`) ngay trong APK `com.hangn05.fixximitool`.
   - **Lợi ích kép:** Người dùng không phải tải và cấu hình thêm app ngoài; đồng thời **tránh bị các app Ngân hàng / VNeID quét phát hiện package `moe.shizuku.privileged.api`**.
2. **App Cầu Nối Luôn Sống (Always-On Bridge Anchor):**
   - Bản thân `FixXimi Tool` là "mỏ neo" giữ cho Google Services không bị đóng băng trở lại. App tự đưa chính mình vào `MILLET_NO_RESTRICT_APP`, `deviceidle whitelist`, `active` bucket, và hướng dẫn người dùng cấp đủ **Autostart + Tắt tiết kiệm pin (No restrictions) + Khóa đa nhiệm** để chạy `GuardForegroundService` 24/7.
3. **Chế độ An toàn Ngân hàng & VNeID (Stealth Mode):**
   - Sau khi fix xong và tự cấp quyền hệ thống vĩnh viễn (`WRITE_SECURE_SETTINGS`, `DUMP`), người dùng có nút **1-chạm tắt sạch hoàn toàn**: `adb_wifi_enabled = 0`, `adb_enabled = 0`, và `development_settings_enabled = 0` (ẩn cả *Tùy chọn nhà phát triển*).
   - Các app ngân hàng Việt Nam và VNeID kiểm tra cờ USB Debugging / Developer Options sẽ thấy trạng thái sạch hoàn toàn.
4. **Bền vững qua Reboot trên máy Non-Root (2-Tier Recovery):**
   - Quyền `WRITE_SECURE_SETTINGS`, `DUMP`, chứng chỉ TLS ghép đôi và các whitelist đã ghi được Android lưu bền vững qua Reboot.
   - Khi khởi động lại máy hoặc khi `PowerKeeper` xóa GMS khỏi `MILLET_NO_RESTRICT_APP`, App Cầu Nối tự hồi phục theo **2 tầng**: *Fast Path* (0ms không bật cờ debug) và *Ephemeral Stealth Burst* (tự bật tạm Wireless ADB trong ~3–5 giây lúc an toàn để đồng bộ lại toàn bộ rule rồi tự tắt sạch Developer Options ngay lập tức).

### 1.4. Nguyên tắc an toàn cứng (Hard Safety Rules)
1. **TUYỆT ĐỐI KHÔNG** `pm disable` hoặc `pm uninstall` đối với `com.miui.powerkeeper`, `com.miui.securitycenter` hoặc các gói hệ thống lõi (tránh lỗi độ sáng, tần số quét, thống kê pin, hoặc bootloop).
2. **LUÔN CHỤP `SystemSnapshot`** trước lần áp dụng đầu tiên để hỗ trợ **Rollback 1 chạm** về nguyên trạng.
3. **KHÔNG GHI ĐÈ MÙ `MILLET_NO_RESTRICT_APP`:** Luôn Read → Parse → Safe Merge → Write → Read-after-Write Verify.

---

## 2. Yêu cầu chức năng (Functional Requirements)

### F1. Kiểm tra môi trường & Ghép đôi Embedded Wireless ADB
- **Nhận diện thiết bị & GMS:** Đọc `ro.product.manufacturer`, `ro.product.model`, `ro.mi.os.version.name`, `ro.miui.region`, kiểm tra trạng thái cài đặt & bật của `com.google.android.gms` và `com.google.android.gsf` (nếu chưa bật *Google Basic Services*, cung cấp nút mở nhanh).
- **Ghép đôi 1 lần trực tiếp trong FixXimi Tool (Onboarding Wizard):**
  1. Hướng dẫn người dùng bật **Developer options** (chạm 7 lần vào *OS version*).
  2. Bật **USB debugging** và **USB debugging (Security settings)** *(nhấn mạnh: trên Xiaomi CN ROM bắt buộc lắp SIM đang hoạt động và đăng nhập Mi Account để bật mục này)*.
  3. Bật **Wireless debugging** và chọn *Pair device with pairing code*.
  4. FixXimi Tool dùng `NsdManager` lắng nghe dịch vụ `_adb-tls-pairing._tcp`, tự động đẩy **Notification có ô nhập trực tiếp (`RemoteInput`)** để người dùng gõ mã ghép đôi 6 chữ số ngay trên màn hình cài đặt mà không cần chuyển app.
  5. Hoàn tất bắt tay **SPAKE2 + TLS** và lưu cặp khóa RSA / chứng chỉ X.509 vào bộ nhớ riêng tư của ứng dụng (`context.filesDir`, không sao lưu lên cloud).

### F2. Tự cấp quyền & Bảo vệ App Cầu Nối (Bootstrap & Bridge Self-Protection)
Ngay sau khi kết nối thành công với Local ADB (`UID 2000`) lần đầu, hệ thống tự động chạy **Bootstrap**:
1. **Tự cấp quyền vĩnh viễn cho `com.hangn05.fixximitool`:**
   - `pm grant com.hangn05.fixximitool android.permission.WRITE_SECURE_SETTINGS`
   - `pm grant com.hangn05.fixximitool android.permission.DUMP`
2. **Tự đưa `com.hangn05.fixximitool` vào vùng bất tử:**
   - Thêm vào `MILLET_NO_RESTRICT_APP`, `dumpsys deviceidle whitelist +com.hangn05.fixximitool`, `am set-standby-bucket com.hangn05.fixximitool active`, cấp `WAKE_LOCK`, `RUN_ANY_IN_BACKGROUND`, `RUN_IN_BACKGROUND`, `START_FOREGROUND` allow, và probe `10008`.
3. **Checklist bắt buộc cho App Cầu Nối (kèm Deep-link 1-chạm & kiểm tra tự động):**
   - **Tắt tiết kiệm pin (Battery Saver = No restrictions):** Gọi `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` và mở trang *MIUI Battery Saver* của FixXimi Tool, kiểm chứng bằng `PowerManager.isIgnoringBatteryOptimizations()`.
   - **Cấp quyền Tự khởi chạy (Autostart = ON):** Mở thẳng màn hình *Autostart / Permissions* của HyperOS và hướng dẫn gạt ON cho FixXimi Tool (xác nhận thủ công hoặc đọc probe `10008`).
   - **Khóa App Cầu Nối trong Đa nhiệm (Lock in Recents):** Hướng dẫn ghim biểu tượng ổ khóa để trình dọn RAM không kill `GuardForegroundService`.

### F3. Core GMS / FCM Fix & Per-App Notification Guard ("Noti nổ đanh đách")
- **Phạm vi bảo vệ mặc định:** `com.google.android.gms`, `com.google.android.gsf`, `com.hangn05.fixximitool`, và danh sách app người dùng chọn.
- **Quản lý ứng dụng thông minh:** Liệt kê user apps (`PackageManager`), nhóm gợi ý ưu tiên (Zalo, Messenger, Telegram, WhatsApp, Gmail, Discord, Teams, app ngân hàng...) và bộ lọc theo trạng thái bảo vệ / app có sử dụng FCM.
- **Áp dụng đồng bộ các FixRule:**
  1. `MILLET_NO_RESTRICT_APP` (Safe Merge + Read-after-Write verify).
  2. `dumpsys deviceidle whitelist +<pkg>` (miễn trừ Doze).
  3. `am set-standby-bucket <pkg> active` (giữ mức độ ưu tiên cao nhất).
  4. `cmd appops set <pkg>` cho `WAKE_LOCK`, `RUN_ANY_IN_BACKGROUND`, `RUN_IN_BACKGROUND`, `START_FOREGROUND` = `allow`.
  5. Probe an toàn Autostart AppOp `10008` (nếu ROM từ chối trên bản mới, đánh dấu `ManualAutostartRequired` + cung cấp nút mở thẳng cài đặt Autostart cho app đó, không làm hỏng luồng chính).
- **Snapshot & Rollback:** Lưu `SystemSnapshot` trước khi sửa để hỗ trợ nút **Khôi phục mặc định (Rollback)** bất cứ lúc nào.

### F4. Chế độ An toàn Ngân hàng & VNeID (Stealth Mode)
- **Nút hành động chuyên dụng trên Dashboard:** **"Tắt Gỡ lỗi USB & Tùy chọn nhà phát triển (An toàn Ngân hàng / VNeID)"**.
- **Pre-flight Safety Gate (Kiểm tra an toàn trước khi tắt):** Chỉ cho phép kích hoạt Stealth Mode khi đã xác minh đủ 3 điều kiện:
  1. `FixXimi Tool` đã nắm giữ `WRITE_SECURE_SETTINGS`.
  2. Chứng chỉ TLS ghép đôi đã được lưu hợp lệ.
  3. Toàn bộ rule cho GMS & App Cầu Nối vừa được áp dụng và verify thành công.
- **Cơ chế tắt sạch không tự ngắt giữa chừng:** Ghi trực tiếp qua `ContentResolver` (bằng quyền `WRITE_SECURE_SETTINGS` trong process app, không lệ thuộc vào socket ADB đang sắp đóng) theo thứ tự:
  1. `Settings.Global.putInt(resolver, "adb_wifi_enabled", 0)`
  2. `Settings.Global.putInt(resolver, "adb_enabled", 0)`
  3. `Settings.Global.putInt(resolver, "development_settings_enabled", 0)`
- **Read-back Verify & Thông báo kết quả:** Đọc lại cả 3 khóa để xác nhận đều bằng `0`, chuyển huy hiệu Dashboard sang xanh **"An toàn Ngân hàng & VNeID — Developer Options: ĐÃ TẮT"**, đồng thời nhắc người dùng vuốt đóng (Force close) app ngân hàng/VNeID đang mở sẵn trước đó để xóa cache cũ.
- **Banking Foreground Guard:** Người dùng có thể đánh dấu các app nhạy cảm (Ngân hàng, VNeID). Hệ thống sử dụng `UsageStatsManager` / kiểm tra an toàn (hoặc chỉ chạy Burst khi màn hình đang tắt / ngay sau Boot) để **tuyệt đối không bao giờ** bật tạm Wireless ADB trong lúc app ngân hàng hoặc VNeID đang mở trên màn hình.

### F5. Chế độ Cầu Nối 24/7 & Tự Phục hồi sau Reboot (Always-On Bridge & Reboot Persistence)
Để đảm bảo *"noti nổ đanh đách"* cả khi tắt màn hình lâu lẫn sau khi khởi động lại máy:
1. **High-Reliability Bridge Service (Bật mặc định):**
   - Chạy **`GuardForegroundService`** (`foregroundServiceType="specialUse"`) liên tục 24/7 với 1 notification trạng thái tối giản, không giữ wake-lock tiêu hao pin.
   - Duy trì **`MilletContentObserver`** lắng nghe `Settings.System.getUriFor("MILLET_NO_RESTRICT_APP")` với cơ chế debounce 3 giây và backoff khi PowerKeeper ghi đè.
   - Kết hợp **`WatchdogWorker` (`WorkManager`)** chạy định kỳ mỗi 15 phút để audit toàn diện Doze, Bucket, AppOps và sức khỏe GMS.
2. **Kiến trúc Tự Phục hồi 2 Tầng (hoạt động cả khi đã tắt Developer Options & sau khi Reboot):**
   - **Tầng 0 (Bền vững qua Reboot):** `WRITE_SECURE_SETTINGS`, `DUMP`, chứng chỉ TLS, `deviceidle whitelist`, `appops`, `MILLET_NO_RESTRICT_APP` được hệ thống lưu lại qua reboot.
   - **Tầng 1 — Fast Path (0ms, không chạm Developer Options):**
     - Khi `BootReceiver` (`BOOT_COMPLETED`) khởi chạy `GuardForegroundService`, hoặc khi `MilletContentObserver` phát hiện GMS bị xóa khỏi `MILLET_NO_RESTRICT_APP`, cầu nối thử ghi khôi phục `MILLET_NO_RESTRICT_APP` trực tiếp qua `ContentResolver` (dùng quyền `WRITE_SETTINGS` / `WRITE_SECURE_SETTINGS`).
     - Nếu bản ROM cho phép ghi trực tiếp → quá trình hoàn tất trong `< 50ms`, **hoàn toàn không bật lại Developer Options**.
   - **Tầng 2 — Ephemeral Stealth Burst Recovery (Tự bật tạm Wireless ADB ~3–5 giây rồi tắt sạch):**
     - Kích hoạt khi: (a) Tầng 1 bị Android 14–16 `SettingsProvider` chặn ghi khóa OEM `MILLET_NO_RESTRICT_APP`, hoặc (b) sau Reboot cần làm mới đầy đủ `dumpsys deviceidle`, `am set-standby-bucket`, `appops`.
     - Quy trình tự động hoàn toàn:
       1. Kiểm tra có kết nối Wi-Fi qua `ConnectivityManager.NetworkCallback` (vì Android `AdbService` yêu cầu có Wi-Fi để bật `adb_wifi_enabled`) và kiểm tra `Banking Foreground Guard` an toàn.
       2. Dùng `WRITE_SECURE_SETTINGS` bật tạm `development_settings_enabled = 1` và `adb_wifi_enabled = 1` (**giữ `adb_enabled = 0`**).
       3. Kết nối `127.0.0.1` qua `AdbMdnsDiscovery` (`_adb-tls-connect._tcp`) + chứng chỉ TLS đã lưu.
       4. Chạy lại toàn bộ `FixRule` cho `FixXimi Tool`, `GMS/GSF` và các app đã chọn + Read-after-Write Verify.
       5. Trong khối **`finally` bắt buộc luôn thực thi (dù thành công hay lỗi/timeout)**: ghi lại `adb_wifi_enabled = 0`, `adb_enabled = 0`, `development_settings_enabled = 0` và kiểm chứng cả 3 cờ đều = `0`.
3. **Xử lý Edge Cases minh bạch trên HyperOS Non-Root:**
   - **Reboot khi máy chỉ dùng 4G/5G (chưa kết nối Wi-Fi):** Tầng 0 & Tầng 1 chạy ngay sau boot; ngay khoảnh khắc điện thoại kết nối Wi-Fi đầu tiên, `WifiRecoveryCoordinator` tự động thực hiện Stealth Burst trong 3–5 giây và ẩn lại ngay.
   - **Nếu bản HyperOS CN ROM reset cờ `USB debugging (Security settings)` khi tắt Developer Options:** App bắt chính xác `SecurityException`, vẫn hoàn thành các rule không bị khóa (Doze, Bucket, AppOps cơ bản), ghi log rõ ràng và thông báo hướng dẫn người dùng chỉ khi thật sự cần thiết.
   - **Khuyến cáo về Xiaomi Security Optimizer:** Nhắc người dùng không nhấn nút "Tối ưu hóa / Optimize" trong app *Security (Bảo mật)* mặc định của Xiaomi vì công cụ này tự động tắt Developer Options và reset quyền chạy nền.

### F6. Trợ lý thiết lập thủ công bắt buộc trên HyperOS UI (Guided Manual Checklist)
Chia thành 2 nhóm rõ ràng kèm nút mở thẳng trang cài đặt hệ thống (có fallback an toàn):
- **Nhóm A — Bắt buộc cho App Cầu Nối (`FixXimi Tool`):**
  1. Bật **Autostart (Tự khởi chạy)**.
  2. Đặt **Battery saver → No restrictions (Không hạn chế)**.
  3. **Khóa trong Đa nhiệm (Padlock)**.
- **Nhóm B — Bắt buộc cho Google & App nhận tin nhắn:**
  1. Bật **Google Basic Services** trong Settings.
  2. Bật **Autostart** cho Zalo, Messenger, Telegram, Gmail... (và GMS nếu hiển thị).
  3. Đặt **Battery saver → No restrictions** cho các app chat quan trọng.
  4. **Khóa app chat trong Đa nhiệm (Padlock)**.
  5. Đặt **Notification style → Android** và bật quyền **Lock screen / Floating notifications**.

### F7. Chẩn đoán & Kiểm thử (Diagnostics & Health Check)
- **Mở nhanh FCM Diagnostics:** Nút mở trình quay số `*#*#426#*#*` (`ACTION_DIAL`) để kiểm tra trạng thái socket `CONNECTED` & heartbeat của FCM.
- **Bảng trạng thái hệ thống (Read-only):** Hiển thị trạng thái 3 cờ Debug (`development_settings_enabled`, `adb_enabled`, `adb_wifi_enabled`), giá trị `MILLET_NO_RESTRICT_APP`, danh sách `deviceidle whitelist`, `standby-bucket`, tình trạng sống/freeze của `com.google.android.gms` (`dumpsys greezer` best-effort).
- **Watchdog & Stealth Burst Log Viewer:** Theo dõi chính xác thời điểm hệ thống tự sửa drift hoặc chạy Stealth Burst sau reboot, hỗ trợ **Xuất báo cáo chẩn đoán** (Text/JSON đã ẩn thông tin nhạy cảm).

### F8. Tiện ích HyperOS mở rộng (Reserved UI — Sắp ra mắt)
Chừa sẵn giao diện và điều hướng cho 2 tính năng phát triển ở giai đoạn tiếp theo (chưa thực thi thay đổi hệ thống ở bản hiện tại):
1. **Cài Theme Việt hóa:** Giao diện placeholder cho phép chọn gói theme Việt hóa (`.mtz`) và áp dụng lên HyperOS CN ROM (hiển thị badge *Sắp ra mắt* + giải thích lộ trình).
2. **Fix lỗi app bị tiếng Ả Rập (Thời tiết & Thư viện):** Giao diện placeholder cho tính năng khắc phục lỗi hiển thị tiếng Ả Rập trên các app hệ thống HyperOS (`com.miui.weather2` và `com.miui.gallery`) sau khi dùng tool Việt hóa Rust, bằng cách gỡ bản CN bị lỗi và cài đặt bản Global tương thích.

---

## 3. Kiến trúc hệ thống (System Architecture)

Ứng dụng tuân thủ **Clean Architecture + MVVM + Unidirectional Data Flow (UDF)**, thay thế hoàn toàn sự phụ thuộc vào app Shizuku rời bằng module **Embedded Wireless ADB Engine** tích hợp nội bộ.

### 3.1. Sơ đồ kiến trúc phân tầng

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose + Material 3)"]
        Screens["Screens (Onboarding, Dashboard, Apps, Diagnostics, Settings)"]
        VM["ViewModels (StateFlow UiState, SharedFlow UiEffect)"]
        Screens <--> VM
    end

    subgraph Domain["Domain Layer (Pure Kotlin)"]
        UC["UseCases (BootstrapBridge, ApplyFix, EnterStealthMode, RecoverDrift, BootRecovery, Rollback)"]
        Engine["FixRule Engine (Strategy Pattern)"]
        Prober["CapabilityProber & BankingForegroundGuard"]
        VM --> UC
        UC --> Engine
        UC --> Prober
    end

    subgraph Bridge["Always-On Bridge & Persistence Layer"]
        FGS["GuardForegroundService (specialUse 24/7)"]
        Obs["MilletContentObserver (Instant Drift Detection)"]
        WM["WatchdogWorker (WorkManager 15m)"]
        Boot["BootReceiver + WifiRecoveryCoordinator"]
        Repo["DataStore (Config, Snapshot) + Room (AuditLog)"]
        FGS --> Obs
        FGS --> Boot
        WM --> UC
        Obs --> UC
        Boot --> UC
        UC --> Repo
    end

    subgraph AdbCore["Embedded Wireless ADB Core (Trong APK - UID 2000)"]
        MDNS["AdbMdnsDiscovery (NsdManager)"]
        Pair["AdbPairingManager (SPAKE2 + TLS + RemoteInput)"]
        KeyStore["AdbKeyStore (RSA/X.509 Private Files)"]
        Shell["LocalAdbShellEngine (127.0.0.1 TLS Socket + Allowlist + Timeout 5s)"]
        Stealth["StealthBurstExecutor (try/finally Auto-Off DevOptions)"]
        UC --> Stealth
        Stealth --> Shell
        Stealth --> MDNS
        Pair --> KeyStore
        Shell --> KeyStore
    end

    Shell -->|"Local ADB Shell (UID 2000)"| OS["Android & HyperOS Framework"]
    Stealth -->|"WRITE_SECURE_SETTINGS (ContentResolver)"| OS
```

### 3.2. Sơ đồ tuần tự: Fix → Stealth Mode → Reboot Stealth Burst Recovery

```mermaid
sequenceDiagram
    participant U as Người dùng
    participant UI as Dashboard / Onboarding
    participant SE as StealthBurstExecutor
    participant ADB as LocalAdbShellEngine (127.0.0.1)
    participant OS as HyperOS Framework
    participant BR as BootReceiver + GuardService

    Note over U,OS: Giai đoạn 1: Ghép đôi 1 lần & Fix ban đầu
    U->>UI: Nhập mã ghép đôi 6 số (Notification RemoteInput)
    UI->>ADB: Pair SPAKE2/TLS & lưu chứng chỉ vào AdbKeyStore
    UI->>ADB: Bootstrap (pm grant WRITE_SECURE_SETTINGS, DUMP) + ApplyFix (Self, GMS, Apps)
    ADB->>OS: Ghi MILLET, Doze, Bucket, AppOps & Verify
    OS-->>UI: Tất cả Rule = Protected

    Note over U,OS: Giai đoạn 2: Kích hoạt Chế độ An toàn Ngân hàng / VNeID
    U->>UI: Nhấn "Tắt Gỡ lỗi USB & Tùy chọn nhà phát triển"
    UI->>SE: enterStealthMode()
    SE->>OS: Settings.Global = 0 (adb_wifi, adb, development_settings)
    OS-->>UI: Verify cả 3 cờ = 0 (An toàn Ngân hàng / VNeID)

    Note over U,OS: Giai đoạn 3: Reboot máy & Tự phục hồi không lộ Debug
    OS->>BR: ACTION_BOOT_COMPLETED
    BR->>BR: GuardForegroundService khởi động (Autostart + No restrictions)
    BR->>SE: Kiểm tra Tầng 1 (Fast Path) -> Nếu cần Tầng 2 chờ Wi-Fi
    SE->>OS: Bật tạm development_settings=1 & adb_wifi=1 (giữ adb_enabled=0)
    SE->>ADB: Kết nối TLS 127.0.0.1 (không cần pair lại)
    ADB->>OS: Re-apply & Verify cho Bridge, GMS & Apps (3-5s)
    SE->>OS: finally { tắt sạch adb_wifi=0, adb=0, development_settings=0 }
    OS-->>BR: Verify cả 3 cờ = 0 -> Tiếp tục canh giữ 24/7
```

---

## 4. Đặc tả Rule & Engine thực thi lệnh (Execution Engine)

### 4.1. Bảng đặc tả các `FixRule`

| Rule ID | Đối tượng áp dụng | Cơ chế thực thi / Lệnh | Rollback | Ghi chú đặc thù |
| :--- | :--- | :--- | :--- | :--- |
| `RULE_SELF_BOOTSTRAP` | `com.hangn05.fixximitool` | `pm grant com.hangn05.fixximitool android.permission.WRITE_SECURE_SETTINGS`<br>`pm grant com.hangn05.fixximitool android.permission.DUMP` | Không thu hồi (hoặc tùy chọn `pm revoke` khi gỡ cài đặt) | Chạy tự động ngay lần đầu kết nối Local ADB |
| `RULE_MILLET_WHITELIST` | `FixXimi Tool`, `GMS`, `GSF`, `User Apps` | Read-Modify-Write vào `Settings.System.MILLET_NO_RESTRICT_APP` (Tầng 1 thử `ContentResolver`, Tầng 2 chạy `settings put system`) | Ghi lại chuỗi gốc từ `SystemSnapshot` | Bắt buộc Read-after-Write Verify |
| `RULE_DOZE_WHITELIST` | `FixXimi Tool`, `GMS`, `GSF`, `User Apps` | `dumpsys deviceidle whitelist +<pkg>` | `dumpsys deviceidle whitelist -<pkg>` *(chỉ gói mới thêm)* | Miễn trừ mạng/wakelock khi vào Doze |
| `RULE_STANDBY_BUCKET` | `FixXimi Tool`, `GMS`, `GSF`, `User Apps` | `am set-standby-bucket <pkg> active` | `am set-standby-bucket <pkg> <old_bucket>` | Ngăn hệ thống hạ xuống `rare`/`restricted` |
| `RULE_APPOPS_BACKGROUND` | `FixXimi Tool`, `GMS`, `GSF`, `User Apps` | `cmd appops set <pkg> WAKE_LOCK allow`<br>`RUN_ANY_IN_BACKGROUND allow`<br>`RUN_IN_BACKGROUND allow`<br>`START_FOREGROUND allow` | Khôi phục từng mode từ `SystemSnapshot` | Cần *USB debugging (Security settings)* |
| `RULE_MIUI_AUTOSTART_PROBE` | `FixXimi Tool`, `User Apps` | Best-effort `cmd appops set <pkg> 10008 allow` | Khôi phục mode cũ nếu sửa thành công | Nếu ROM từ chối → đánh dấu `ManualAutostartRequired` + deep-link UI |
| `RULE_STEALTH_HIDE_DEBUG` | `Settings.Global` | `Settings.Global.putInt` qua `WRITE_SECURE_SETTINGS`: `adb_wifi_enabled=0`, `adb_enabled=0`, `development_settings_enabled=0` | Người dùng tự bật lại trong Developer Options nếu muốn | Luôn verify cả 3 giá trị = `0` sau khi chạy |

### 4.2. Thuật toán Safe Merge cho `MILLET_NO_RESTRICT_APP`
1. Đọc chuỗi thô `raw = getSystemSetting("MILLET_NO_RESTRICT_APP")`.
2. Nếu `raw` là `null`, rỗng, hoặc `"null"`, khởi tạo `LinkedHashSet<String>()`.
3. Tách theo dấu phẩy `,`, `trim()`, giữ lại các package hợp lệ khớp `PACKAGE_REGEX`.
4. Hợp nhất tập package bắt buộc (`com.hangn05.fixximitool`, `com.google.android.gms`, `com.google.android.gsf` nếu có) + các app người dùng đã bật bảo vệ.
5. Nối bằng dấu phẩy `,`, ghi xuống hệ thống và đọc lại ngay để kiểm chứng 100% package mục tiêu đã tồn tại trong chuỗi mới.

### 4.3. Cam kết `try ... finally` trong `StealthBurstExecutor`
Mọi thao tác Tầng 2 (bật tạm `development_settings_enabled` + `adb_wifi_enabled`) **bắt buộc** bọc trong khối:
```kotlin
var stealthTriggered = false
try {
    if (shouldUseStealthBurst()) {
        enableTemporaryWirelessAdb() // development_settings_enabled = 1, adb_wifi_enabled = 1 (adb_enabled vẫn = 0)
        stealthTriggered = true
        connectLocalAdbAndApplyRules()
    }
} finally {
    if (stealthTriggered || isAnyDebugFlagEnabled()) {
        forceDisableAllDebugFlags() // adb_wifi_enabled = 0, adb_enabled = 0, development_settings_enabled = 0
        verifyDebugFlagsAreZero()
    }
}
```
Cơ chế này đảm bảo ngay cả khi mDNS timeout hoặc lệnh shell lỗi, điện thoại **không bao giờ** bị bỏ quên trong trạng thái đang bật Developer Options.

---

## 5. Thiết kế Dữ liệu & Trạng thái (Data Model & State Machines)

### 5.1. Các Domain Model cốt lõi

```kotlin
enum class EmbeddedAdbStatus {
    UNPAIRED,                // Chưa ghép đôi Wireless ADB
    PAIRING,                 // Đang chờ mã 6 số
    CONNECTED_READY,         // Đang giữ kết nối Local ADB (UID 2000)
    STEALTH_IDLE,            // Đã fix & đã tắt sạch Dev Options (An toàn Ngân hàng)
    STEALTH_BURSTING,        // Đang tự phục hồi tạm thời (3-5s)
    ERROR_SECURITY_SETTINGS  // Thiếu USB debugging (Security settings)
}

data class StealthStatus(
    val devOptionsEnabled: Boolean,
    val adbEnabled: Boolean,
    val adbWifiEnabled: Boolean,
    val hasWriteSecureSettings: Boolean,
    val hasDumpPermission: Boolean,
    val isTlsKeyStored: Boolean
) {
    val isBankingSafe: Boolean
        get() = !devOptionsEnabled && !adbEnabled && !adbWifiEnabled
}

data class BridgeHealthState(
    val isSelfMilletProtected: Boolean,
    val isSelfDozeWhitelisted: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val isAutostartConfirmed: Boolean,
    val isRecentsLockConfirmed: Boolean,
    val isForegroundServiceRunning: Boolean
)

data class DeviceEnvironment(
    val manufacturer: String,
    val model: String,
    val hyperOsVersion: String?,
    val miuiRegion: String?,
    val isChinaRom: Boolean,
    val isGmsInstalled: Boolean,
    val isGmsEnabled: Boolean,
    val isGsfInstalled: Boolean
)

data class ProtectedApp(
    val packageName: String,
    val appName: String,
    val isBridgeSelf: Boolean,
    val isCoreGoogleService: Boolean,
    val isEnabledForGuard: Boolean,
    val milletProtected: Boolean,
    val dozeWhitelisted: Boolean,
    val standbyBucket: String?,
    val appOpsAllowed: Boolean,
    val manualAutostartConfirmed: Boolean,
    val hasPostNotificationsPermission: Boolean,
    val lastAuditedAtMillis: Long?
)

data class SystemSnapshot(
    val capturedAtMillis: Long,
    val rawMilletValue: String?,
    val dozeWhitelistedPackages: Set<String>,
    val packageStates: Map<String, Map<String, String>>
)

data class GuardConfig(
    val foregroundBridgeEnabled: Boolean = true,  // Mặc định BẬT để noti nổ tức thì 24/7
    val autoWatchdogEnabled: Boolean = true,
    val checkIntervalMinutes: Int = 15,
    val autoStealthBurstOnReboot: Boolean = true,
    val bankingForegroundGuardEnabled: Boolean = true,
    val sensitivePackages: Set<String> = emptySet() // VNeID, app ngân hàng...
)
```

### 5.2. Sơ đồ máy trạng thái vòng đời (Bridge & Stealth State Machine)

```mermaid
stateDiagram-v2
    [*] --> Unpaired : "Cài đặt mới / Chưa có khóa TLS"
    Unpaired --> ConnectedReady : "Ghép đôi SPAKE2/TLS thành công"
    ConnectedReady --> Bootstrapped : "Tự cấp WRITE_SECURE_SETTINGS & DUMP"
    Bootstrapped --> ProtectedAdbOn : "Fix xong Bridge + GMS + Apps"
    ProtectedAdbOn --> StealthBankingSafe : "Nhấn nút Tắt Dev Options & USB Debug"
    StealthBankingSafe --> FastPathRecover : "ContentObserver phát hiện Drift"
    FastPathRecover --> StealthBankingSafe : "Ghi trực tiếp thành công (0ms)"
    FastPathRecover --> WaitingWifiForBurst : "Fast Path bị chặn hoặc vừa Reboot"
    WaitingWifiForBurst --> StealthBurstRecovering : "Có Wi-Fi & Banking Guard an toàn"
    StealthBurstRecovering --> StealthBankingSafe : "Burst 3-5s xong + finally tắt sạch Debug"
```

---

## 6. Thiết kế Giao diện & Trải nghiệm người dùng (UI/UX & Navigation)

Ứng dụng triển khai **100% bằng Jetpack Compose + Material 3**, gồm **Onboarding Wizard** (chỉ hiện lần đầu hoặc khi chưa ghép đôi) và **5 tab chính** ở Bottom Navigation:

1. **Tab 1 — Tổng quan (Dashboard):**
   - **Thẻ An toàn Ngân hàng / VNeID (Stealth Card):**
     - Khi Developer Options đang bật: Hiện cảnh báo vàng kèm nút CTA nổi bật **"Tắt Gỡ lỗi USB & Tùy chọn nhà phát triển"**.
     - Khi đã tắt sạch: Hiện huy hiệu xanh **"AN TOÀN NGÂN HÀNG / VNeID • Developer Options: ĐÃ TẮT"**.
   - **Thẻ Trạng thái Thông báo & GMS:** Hiển thị trạng thái `GMS/GSF` (`Millet`, `Doze`, `Active`, `AppOps`) + nút **"Fix & Kiểm tra ngay"**.
   - **Thẻ App Cầu Nối (FixXimi Tool Anchor):** Hiển thị 3 đèn trạng thái bắt buộc của chính FixXimi Tool (`Autostart`, `Không giới hạn pin`, `Foreground Service 24/7`) + lối tắt cấu hình nếu còn thiếu.
   - **Thẻ Khôi phục & Hỗ trợ:** *Checklist HyperOS UI*, *Khôi phục mặc định (Rollback)*.
2. **Tab 2 — Ứng dụng (Apps):**
   - Tìm kiếm + lọc (`Tất cả`, `Chat & Ngân hàng`, `Đang bảo vệ`, `Cần thao tác tay`).
   - Switch bật/tắt bảo vệ từng app, hiển thị badge trạng thái thực tế và nút mở nhanh App Info / Autostart / Notification Settings.
   - Cho phép đánh dấu nhóm **App nhạy cảm (`Banking Foreground Guard`)** như VNeID, VCB, Techcombank... để tránh Stealth Burst chạy khi app đang mở.
3. **Tab 3 — Tiện ích (Utilities — Reserved UI):**
   - Chừa sẵn giao diện **Cài Theme Việt hóa** (`.mtz`) và **Fix lỗi app bị tiếng Ả Rập (Thời tiết & Thư viện — gỡ bản CN & cài bản Global)** ở trạng thái *Sắp ra mắt*.
4. **Tab 4 — Chẩn đoán (Diagnostics):**
   - Hiển thị giá trị thực của 3 cờ Debug (`development_settings_enabled`, `adb_enabled`, `adb_wifi_enabled`), `MILLET_NO_RESTRICT_APP`, `deviceidle whitelist`, trạng thái sống của `com.google.android.gms`.
   - Nút mở **FCM Diagnostics (`*#*#426#*#*`)**.
   - Nhật ký Watchdog / Fast Path / Stealth Burst + Export báo cáo.
5. **Tab 5 — Cài đặt (Settings):**
   - Bật/tắt `GuardForegroundService` 24/7 (mặc định BẬT), tần suất `WorkManager` (15/30/60 phút), bật/tắt tự phục hồi sau Reboot, quản lý chứng chỉ ghép đôi (Reset pairing nếu cần), và Rollback về `SystemSnapshot`.

### Wireframe màn hình Dashboard

```text
+--------------------------------------------------+
|  FixXimi Tool      [Stealth: An toàn Ngân hàng]  |
+--------------------------------------------------+
|  +--------------------------------------------+  |
|  | [SHIELD OK]  NOTI ĐÃ ĐƯỢC BẢO VỆ 24/7      |  |
|  |  HyperOS CN • GMS & App Cầu Nối ổn định    |  |
|  |  [ Kiểm tra lại ]    [ Rollback gốc ]      |  |
|  +--------------------------------------------+  |
|                                                  |
|  +--------------------------------------------+  |
|  | [BANK SAFE]  ĐÃ TẮT DEBUG & DEV OPTIONS    |  |
|  |  adb=0 • adb_wifi=0 • dev_settings=0       |  |
|  |  Tự động phục hồi sau Reboot: SẴN SÀNG     |  |
|  +--------------------------------------------+  |
|                                                  |
|  +--------------------------------------------+  |
|  | App Cầu Nối (FixXimi Tool Bridge)           |  |
|  | [Service: ON] [Pin: No Restrict] [Autostart]|  |
|  +--------------------------------------------+  |
|                                                  |
|  +--------------------------------------------+  |
|  | Google Play Services (GMS) & 8 App đã chọn |  |
|  | [Millet: OK] [Doze: OK] [Active] [AppOps]  |  |
|  +--------------------------------------------+  |
+--------------------------------------------------+
| [Tổng quan] [App] [Tiện ích] [Chẩn đoán] [Cài đặt]|
+--------------------------------------------------+
```

---

## 7. Bảo mật, An toàn hệ thống & Khai báo `AndroidManifest.xml`

### 7.1. Bảo mật Embedded ADB & Lưu trữ Khóa
- **Chống Command Injection:** `LocalAdbShellEngine` không cung cấp API chạy chuỗi shell tự do từ UI. Mọi tham số `packageName` đều bắt buộc khớp `Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")`; các lệnh hợp lệ chỉ được tạo từ danh sách enum/allowlist cố định, kèm timeout 5 giây.
- **Bảo vệ Chứng chỉ TLS:** Cặp khóa RSA và chứng chỉ X.509 dùng để kết nối `127.0.0.1` được lưu trong `context.filesDir` (`MODE_PRIVATE`), đồng thời **bắt buộc loại trừ** khỏi `res/xml/backup_rules.xml` và `res/xml/data_extraction_rules.xml` để không bao giờ bị đồng bộ ra ngoài máy.
- **Không gửi dữ liệu ra Internet:** Quyền `INTERNET` chỉ phục vụ kết nối socket nội bộ `127.0.0.1` tới `adbd` trên chính thiết bị. Ứng dụng không có máy chủ backend, không tracking/analytics.

### 7.2. Khai báo dự kiến trong `AndroidManifest.xml`
- **Quyền sử dụng:**
  - `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`, `android.permission.ACCESS_WIFI_STATE` *(mDNS `_adb-tls-*` và kết nối `127.0.0.1`)*.
  - `android.permission.WRITE_SECURE_SETTINGS` & `android.permission.DUMP` *(khai báo trong manifest để lệnh `pm grant` ở bước Bootstrap hoạt động hợp lệ trên Android 14+)*.
  - `android.permission.WRITE_SETTINGS` *(hỗ trợ Fast Path kiểm tra ghi trực tiếp)*.
  - `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` *(xin tắt tối ưu pin cho App Cầu Nối)*.
  - `android.permission.POST_NOTIFICATIONS` *(hiển thị notification nhập mã pairing và notification của `GuardForegroundService`)*.
  - `android.permission.RECEIVE_BOOT_COMPLETED` *(chạy `BootReceiver` tự động phục hồi sau reboot)*.
  - `android.permission.QUERY_ALL_PACKAGES` *(liệt kê đầy đủ user apps & kiểm tra GMS/GSF cho Sideload APK)*.
  - `android.permission.FOREGROUND_SERVICE` & `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` *(chạy `GuardForegroundService` 24/7 trên Android 14–16)*.
  - `android.permission.PACKAGE_USAGE_STATS` *(tùy chọn, dùng cho `BankingForegroundGuard` nhận biết app ngân hàng/VNeID đang mở trên màn hình trước khi Stealth Burst)*.
- **Thành phần nền:**
  - `BootReceiver` (`exported="true"`): lắng nghe `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED` (nếu cần), và `MY_PACKAGE_REPLACED`.
  - `GuardForegroundService` (`exported="false"`, `foregroundServiceType="specialUse"`).

---

## 8. Tech Stack, Cấu trúc Thư mục & Lộ trình Triển khai

### 8.1. Tech Stack & Dependencies đề xuất
Khớp với cấu hình repo hiện tại (`Kotlin 2.2.10`, `AGP 9.5.3`, `Gradle 9.6.0`, `minSdk 34`, `targetSdk 36`, `compileSdk 36`, `Java 11`):

| Nhóm | Thư viện / Cấu hình | Mục đích |
| :--- | :--- | :--- |
| **Embedded Wireless ADB** | Module `adb-core` / thư viện mã nguồn mở ADB-over-TLS (`libadb-android` hoặc triển khai Kotlin/JNI SPAKE2 + Conscrypt TLS theo chuẩn AOSP `adb`) | Ghép đôi mDNS/SPAKE2 và mở phiên `shell:` nội bộ `127.0.0.1` không cần app Shizuku rời |
| **UI (Compose)** | Plugin `org.jetbrains.kotlin.plugin.compose` (khớp Kotlin `2.2.10`)<br>`buildFeatures { compose = true; buildConfig = true }`<br>Compose BOM + `material3` + `navigation-compose` + `material-icons-extended` | Giao diện Material 3, Onboarding Wizard & 4 màn hình chính |
| **Async & State** | `kotlinx-coroutines-android`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` | Quản lý `StateFlow`, `SharedFlow` và luồng Stealth Burst |
| **Persistence** | `androidx.datastore:datastore-preferences`, `androidx.room:room-runtime` + `room-ktx` | Lưu `GuardConfig`, `SystemSnapshot`, danh sách app & `AuditLogEntry` |
| **Background** | `androidx.work:work-runtime-ktx` | `WatchdogWorker` kiểm tra định kỳ song song với `GuardForegroundService` |
| **Testing** | `junit`, `kotlinx-coroutines-test`, `androidx.test.ext:junit` | Unit test cho parser, regex validator, Stealth Burst state & Rollback |

*(Lưu ý: Không cần `dev.rikka.shizuku:api`, không cần `dev.rikka.shizuku:provider`, và không cần bật `aidl = true` vì không gọi qua Shizuku `UserService` ngoài).*

### 8.2. Cấu trúc thư mục dự kiến (`com.hangn05.fixximitool`)

```text
app/src/main/java/com/hangn05/fixximitool/
├── FixXimiApp.kt
├── MainActivity.kt
├── di/                              # AppContainer (DI thủ công gọn nhẹ hoặc Hilt)
├── domain/
│   ├── model/                       # EmbeddedAdbStatus, StealthStatus, BridgeHealthState, ProtectedApp, SystemSnapshot...
│   ├── rule/                        # FixRule + SelfBootstrapRule, MilletRule, DozeRule, StandbyBucketRule, AppOpsRule, AutostartProbeRule
│   ├── util/                        # MilletListParser, PackageNameValidator
│   └── usecase/                     # BootstrapBridgeUseCase, ApplyFixUseCase, EnterStealthModeUseCase, RecoverDriftUseCase, BootRecoveryUseCase, RollbackUseCase
├── data/
│   ├── adb/                         # Embedded Wireless ADB Core
│   │   ├── AdbMdnsDiscovery.kt      # NsdManager tìm _adb-tls-pairing._tcp & _adb-tls-connect._tcp
│   │   ├── AdbKeyStore.kt           # Quản lý khóa RSA/X.509 nội bộ
│   │   ├── AdbPairingManager.kt     # Bắt tay SPAKE2 + TLS qua Notification RemoteInput
│   │   ├── LocalAdbShellEngine.kt   # Kết nối 127.0.0.1 TLS & thực thi lệnh an toàn (Allowlist + 5s timeout)
│   │   └── StealthBurstExecutor.kt  # Quản lý try/finally bật tạm & tắt sạch Dev Options
│   ├── hyperos/                     # HyperOsIntentHelper (deep-link Autostart, Battery, Recents, Basic Services, FCM Diag)
│   ├── local/                       # DataStoreManager, Room Database & AuditLogDao
│   └── repository/                  # GuardRepositoryImpl, AppInventoryRepositoryImpl
├── worker/
│   ├── GuardForegroundService.kt    # Cầu nối chạy 24/7 giữ ContentObserver
│   ├── MilletContentObserver.kt     # Bắt sự kiện PowerKeeper sửa MILLET_NO_RESTRICT_APP
│   ├── WatchdogWorker.kt            # Audit định kỳ 15 phút qua WorkManager
│   ├── WifiRecoveryCoordinator.kt   # Lắng nghe Wi-Fi để chạy Tầng 2 sau Reboot
│   └── BootReceiver.kt              # Nhận BOOT_COMPLETED
└── ui/
    ├── theme/
    ├── navigation/
    ├── onboarding/                  # Wizard + Pairing Notification trigger
    ├── dashboard/                   # Stealth Card, Bridge Health, Core GMS Fix
    ├── apps/                        # Per-App Guard + Banking Guard tags
    ├── diagnostics/                 # Raw flags, GMS Health, Log viewer, Export
    └── settings/                    # Watchdog config, Reset pairing, Rollback
```

### 8.3. Lộ trình triển khai (4 Phases)
- **Phase 1 — Embedded Wireless ADB Core & Bootstrap:**
  - Tích hợp module `data/adb` (`AdbMdnsDiscovery`, `AdbKeyStore`, `AdbPairingManager`, `LocalAdbShellEngine`).
  - Xác minh thực tế trên máy Xiaomi/Redmi HyperOS CN ROM: ghép đôi 6 số trực tiếp trong app, tự `pm grant WRITE_SECURE_SETTINGS` & `DUMP`, và kiểm chứng khả năng ghi `MILLET_NO_RESTRICT_APP` (cả qua `LocalAdbShellEngine` và thử nghiệm Fast Path `ContentResolver`).
- **Phase 2 — Core GMS Fix, App Cầu Nối & Stealth Mode:**
  - Triển khai `FixRule` Engine + `SystemSnapshot` + `Rollback`.
  - Triển khai Checklist 3 bước bảo vệ App Cầu Nối (Autostart, No restrictions, Recents Lock).
  - Triển khai nút **Stealth Mode** (tắt `adb_wifi_enabled`, `adb_enabled`, `development_settings_enabled` về `0` và verify).
- **Phase 3 — Always-On Bridge 24/7 & Reboot Persistence:**
  - Triển khai `GuardForegroundService`, `MilletContentObserver`, `WatchdogWorker`, `BootReceiver`, `WifiRecoveryCoordinator`, và `StealthBurstExecutor` (`try/finally` + `BankingForegroundGuard`).
- **Phase 4 — Per-App Guard, Diagnostics & Tinh chỉnh UX:**
  - Hoàn thiện màn hình Apps, Guided Manual Checklist cho GMS/App chat, màn hình Diagnostics (`*#*#426#*#*`), Export log và kiểm thử thực địa.

### 8.4. Kế hoạch kiểm thử bắt buộc (Verification Matrix)
1. **Unit Tests (JVM):**
   - `MilletListParserTest`: Safe Merge với giá trị `null`, rỗng, giữ nguyên app cũ, luôn giữ `com.hangn05.fixximitool` + `com.google.android.gms`.
   - `PackageNameValidatorTest`: Chặn tuyệt đối các chuỗi chứa `;`, `&&`, `|`, khoảng trắng, ký tự điều khiển.
   - `StealthBurstExecutorTest`: Mô phỏng exception giữa chừng ở bước nối ADB → xác minh khối `finally` luôn gọi tắt sạch 3 cờ debug về `0`.
2. **Thực nghiệm trên thiết bị Xiaomi/Redmi CN ROM chạy HyperOS:**
   - **Test 1 (All-in-One Pairing):** Máy sạch chưa cài Shizuku vẫn ghép đôi thành công ngay trong FixXimi Tool.
   - **Test 2 (Stealth Mode với Ngân hàng / VNeID):** Bấm nút tắt Debug & Developer Options → xác minh `development_settings_enabled == 0`, `adb_enabled == 0`, `adb_wifi_enabled == 0`; mở **VNeID** và ít nhất 2 app ngân hàng VN xác nhận hoạt động bình thường không bị chặn.
   - **Test 3 (Mô phỏng PowerKeeper phá):** Dùng PC `adb` (hoặc kịch bản test) xóa `com.google.android.gms` khỏi `MILLET_NO_RESTRICT_APP` → kiểm tra Watchdog phát hiện và phục hồi thành công.
   - **Test 4 (Reboot Persistence):** Khởi động lại máy (cả trường hợp có Wi-Fi sẵn và trường hợp boot lên chỉ có 4G rồi mới bật Wi-Fi) → xác minh `GuardForegroundService` tự sống lại, hoàn tất khôi phục rule và tự tắt sạch Developer Options sau 3–5 giây.
   - **Test 5 (Real Push Latency):** Tắt màn hình 15–30 phút và gửi tin nhắn Zalo / Messenger / Gmail → xác nhận thông báo nổ tức thì.

---

## 9. Tổng kết Quyết định đã chốt & Lưu ý Ràng buộc Thực tế

### 9.1. Bảng các quyết định đã chốt theo yêu cầu
| Hạng mục | Quyết định đã chốt |
| :--- | :--- |
| **1. UI Framework** | **Jetpack Compose + Material 3** |
| **2. Chiến lược Watchdog** | **High-Reliability Bridge 24/7 mặc định** (`GuardForegroundService` + `ContentObserver` + `WorkManager` 15 phút) |
| **3. Kênh phân phối** | **Sideload APK / GitHub Release** (chưa đưa lên Google Play) |
| **4. Quyền & Shizuku** | **100% Non-Root (`UID 2000`)**, **tích hợp sẵn Embedded Wireless ADB trong APK** (không cần tải app Shizuku rời) |
| **5. Tương thích Ngân hàng / VNeID** | **Stealth Mode 1-chạm** tắt sạch `adb_wifi_enabled`, `adb_enabled`, `development_settings_enabled` về `0` |
| **6. Bền vững qua Reboot** | App Cầu Nối tự chạy sau Boot + Tự phục hồi 2 tầng (**Fast Path** + **Ephemeral Stealth Burst 3–5s**) |

### 9.2. Ba ràng buộc vật lý trên Android / HyperOS cần kiểm chứng sớm ở Phase 1
1. **Fast Path trên Android 14–16:** Một số bản ROM chặn ghi key OEM không công khai (`MILLET_NO_RESTRICT_APP`) trực tiếp từ `ContentResolver` dù đã có `WRITE_SECURE_SETTINGS` (ném `IllegalArgumentException` / `SecurityException`). Nếu bị chặn ở Tầng 1, hệ thống sẽ tự động rơi về **Tầng 2 (Ephemeral Stealth Burst)** một cách trong suốt.
2. **Điều kiện Wi-Fi của Android Wireless Debugging:** Do cơ chế gốc của `AdbService` trong Android, `adb_wifi_enabled = 1` chỉ hoạt động khi thiết bị đang kết nối Wi-Fi. Nếu điện thoại khởi động lại ở nơi chỉ có 4G/5G, Tầng 0 & Tầng 1 bảo vệ trước, và Tầng 2 tự động kích hoạt ngay khi máy bắt Wi-Fi đầu tiên.
3. **Hành vi của `USB debugging (Security settings)` trên Xiaomi CN ROM:** Trên một số bản HyperOS mới, việc đặt `development_settings_enabled = 0` có thể đồng thời reset công tắc nội bộ *USB debugging (Security settings)*. Cần kiểm chứng hành vi thực tế này ngay trên thiết bị test ở Phase 1 để quyết định giữ nguyên cơ chế tắt toàn bộ hay bổ sung tùy chọn chỉ tắt `adb_enabled` + `adb_wifi_enabled` nếu gặp app ngân hàng không chặn `development_settings_enabled` (hoặc hướng dẫn bật lại khi thật sự cần).
