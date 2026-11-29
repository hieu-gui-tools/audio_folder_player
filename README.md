# AudioFolder Player

Ứng dụng nghe audio offline dành cho Android (MP3 & M4A) viết bằng **Kotlin**, **Jetpack Compose (Material 3)**, **AndroidX Media3 (ExoPlayer + MediaSessionService)**, **Room Database**, **DataStore**, và **Storage Access Framework (SAF)**.

Ứng dụng hoạt động hoàn toàn **offline**, không quảng cáo, không theo dõi người dùng, và có thể build file APK trực tiếp bằng **GitHub Actions** mà không cần cài Android Studio trên máy tính.

---

## Tính năng chính

- **Quét đệ quy toàn bộ cây thư mục không giới hạn độ sâu:** Tự động nhận diện các file `.mp3` và `.m4a` (không phân biệt chữ hoa/thường).
- **Mỗi thư mục là một playlist độc lập:** Chỉ những thư mục có chứa trực tiếp ít nhất 1 file audio mới tạo playlist; không gộp file từ thư mục con vào thư mục cha; phân biệt các thư mục trùng tên qua đường dẫn tương đối và định danh SHA-256 ổn định dựa trên URI + Document ID.
- **Sắp xếp tự nhiên:** Ví dụ `Lesson2.mp3` đứng trước `Lesson10.mp3`.
- **Ghi nhớ tiến trình phát riêng cho từng playlist:** Lưu bài đang nghe, vị trí mili-giây, chế độ lặp (`Repeat Off` / `Repeat One` / `Repeat All`), và lần phát gần nhất vào **Room Database** (tự động lưu mỗi 4 giây khi đang phát, khi Pause, tua, chuyển bài, chuyển playlist, vào nền, hoặc dừng service).
- **Chuyển playlist thông minh:** Lưu ngay tiến trình playlist cũ trước khi chuyển sang playlist mới; khôi phục playlist đích ở trạng thái **Pause** đúng bài hát, đúng vị trí và đúng chế độ lặp đã lưu.
- **Reset tiến trình an toàn:** Reset riêng từng playlist hoặc Reset toàn bộ trong Settings (có hộp thoại xác nhận, không bao giờ xóa file âm thanh của người dùng).
- **Phát nền chuẩn AndroidX Media3:** Hỗ trợ phát khi khóa màn hình, Media Notification, điều khiển từ màn hình khóa/tai nghe Bluetooth, xử lý audio focus khi có cuộc gọi và tạm dừng khi rút tai nghe.
- **Giao diện Jetpack Compose Material 3:** Hỗ trợ Light Mode, Dark Mode, và System Theme với 5 màn hình: Welcome/Folder Selection, Playlist Library, Playlist Detail, Now Playing, Settings cùng Mini Player cố định.

---

## Cấu trúc dự án

```text
AudioFolderPlayer/
├── .github/workflows/android-build.yml   # GitHub Actions tự động test & build APK
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── java/com/audiofolder/player/
│   │   │   ├── data/                     # Models, DataStore preferences
│   │   │   ├── database/                 # Room entities, DAOs, converters, migrations
│   │   │   ├── media/                    # PlaybackController, ForwardingPlayer, MetadataKeys
│   │   │   ├── repository/               # Playlist, Audio, Playback repositories & ScanCoordinator
│   │   │   ├── scanner/                  # SAF DocumentTreeSource, AudioScanner, MetadataExtractor
│   │   │   ├── service/                  # Media3 MediaSessionService (PlaybackService)
│   │   │   ├── ui/                       # Compose Theme, Components & 5 Screens
│   │   │   ├── viewmodel/                # ViewModels & Factory
│   │   │   ├── AppContainer.kt
│   │   │   ├── AudioFolderApplication.kt
│   │   │   └── MainActivity.kt
│   │   └── res/                          # Adaptive Icon & Android resources
│   ├── src/test/                         # JVM Unit Tests
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/                          # Gradle 8.9 wrapper (kèm gradle-wrapper.jar chính thức)
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
└── gradlew.bat
```

---

## Hướng dẫn đưa mã nguồn lên GitHub

1. Tạo một repository mới trên GitHub (ví dụ `AudioFolderPlayer`).
2. Mở terminal tại thư mục gốc của project (`d:\MyProjects\audio_folder_player`) và chạy:

```bash
git init
git add .
git commit -m "Initial commit: AudioFolder Player Android app"
git branch -M main
git remote add origin https://github.com/<TEN_TAI_KHOAN>/AudioFolderPlayer.git
git push -u origin main
```

---

## Hướng dẫn build APK tự động bằng GitHub Actions

Ngay sau khi push lên nhánh `main` (hoặc bất cứ khi nào muốn build thủ công):

1. Truy cập repository của bạn trên GitHub.
2. Chọn tab **Actions**.
3. Ở cột bên trái, chọn workflow **Build Android APK**.
4. Nhấn nút **Run workflow** -> chọn nhánh `main` -> nhấn **Run workflow** (có thể giữ nguyên tùy chọn build Debug APK mặc định).
5. Chờ workflow chạy xong các bước:
   - Setup JDK 17 & Gradle 8.9
   - Chạy unit tests (`./gradlew testDebugUnitTest`)
   - Build Debug APK (`./gradlew assembleDebug`)
   - Upload artifact `AudioFolderPlayer-Debug-APK`

---

## Hướng dẫn tải APK về và cài đặt trên điện thoại Android

1. Khi workflow **Build Android APK** hiện dấu tích xanh (hoàn tất), bấm vào lần chạy workflow đó.
2. Cuộn xuống mục **Artifacts** ở cuối trang.
3. Nhấn tải **AudioFolderPlayer-Debug-APK** (file `.zip` chứa `app-debug.apk`).
4. Giải nén file `.zip` để lấy `app-debug.apk` và chép vào điện thoại Android (hoặc tải trực tiếp trên trình duyệt điện thoại).
5. Mở file `app-debug.apk` trên điện thoại:
   - Nếu Android hỏi cấp quyền cài đặt từ nguồn không xác định ("Install unknown apps"), chọn **Allow / Cho phép** cho trình duyệt hoặc trình quản lý tệp.
   - Nhấn **Install / Cài đặt**.
6. Mở **AudioFolder Player**, nhấn **Select Audio Folder**, chọn thư mục gốc chứa các thư mục MP3/M4A của bạn và nhấn **Use this folder / Allow**.

---

## Cấu hình ký Release APK (Tùy chọn, bảo mật qua GitHub Secrets)

Repository **không** chứa keystore hay mật khẩu. Để build bản Release có chữ ký số:

1. Tạo file keystore (`.jks`) trên máy bằng `keytool` và mã hóa Base64:
   - Linux/macOS: `base64 -w 0 release.jks`
   - PowerShell Windows: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks"))`
2. Vào **Settings -> Secrets and variables -> Actions -> New repository secret** trên GitHub và thêm 4 secrets:
   - `SIGNING_KEYSTORE_BASE64`: Chuỗi Base64 của file `.jks`
   - `SIGNING_KEYSTORE_PASSWORD`: Mật khẩu keystore
   - `SIGNING_KEY_ALIAS`: Tên alias trong keystore
   - `SIGNING_KEY_PASSWORD`: Mật khẩu của alias
3. Khi chạy **Run workflow**, bật tùy chọn **Also build signed Release APK** (`build_release: true`). Artifact **AudioFolderPlayer-Release-APK** sẽ được tạo tự động.

---

## Danh sách Unit Tests

Các unit test nằm trong `app/src/test/java/com/audiofolder/player/`:

- `RecursiveAudioScannerTest`:
  - Quét thư mục lồng sâu 5 cấp.
  - Tách biệt playlist cha/con (file trong thư mục con không gộp vào cha).
  - Xác nhận cây thư mục mẫu 6 playlist + bỏ qua thư mục rỗng và file không phải MP3/M4A.
  - Thư mục trùng tên ở khác nhánh tạo thành 2 playlist độc lập.
- `PlaybackStateManagerTest`:
  - Lưu và khôi phục tiến trình độc lập cho từng playlist (A -> B -> A -> B).
  - Lưu riêng chế độ lặp `OFF` / `ONE` / `ALL` cho từng playlist.
  - Reset playlist A không ảnh hưởng playlist B, và Reset All xóa toàn bộ tiến trình.
  - Rescan giữ nguyên tiến trình của các file vẫn tồn tại kể cả khi thứ tự sort thay đổi.
  - Xử lý an toàn khi file đã lưu bị xóa (fallback về bài còn tồn tại mà không crash, giữ nguyên repeat mode).
- `NaturalSortComparatorTest`: Kiểm tra sắp xếp tự nhiên (`Track2` trước `Track10`, xử lý số dài và chữ hoa/thường).
- `TimeFormatterTest`: Kiểm tra định dạng thời gian `MM:SS`, `H:MM:SS`, và tổng thời lượng.
