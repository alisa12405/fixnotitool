Thư mục tích hợp sẵn Theme .mtz cho FixXimi Tool
=================================================

Hướng dẫn nhúng file .mtz vào APK:
1. Sao chép file theme HyperOS Global / Việt hóa (.mtz) của bạn vào thư mục:
   app/src/main/assets/themes/
   (Ví dụ: app/src/main/assets/themes/hyperos_global_vi.mtz)
2. Build lại APK (Build APK / Run trên Android Studio hoặc .\gradlew.bat assembleDebug).
3. Mở app -> tab "Tiện ích" -> Card "Cài Theme Việt hóa (.mtz)":
   App sẽ tự động quét mọi file .mtz trong thư mục này, đọc description.xml và hiển thị nút
   đẩy thẳng vào /sdcard/MIUI/theme/ chỉ với 1 chạm.
