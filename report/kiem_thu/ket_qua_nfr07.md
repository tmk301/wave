# Kết quả đo NFR-07 (tương thích thiết bị) – Wave v1.2.0

- Ngày chạy: 12/12/2026, 00:45 – 01:10
- Bản cài: `app-debug.apk` v1.2.0 (versionCode 4), build lúc 21:55 ngày 11/12/2026 từ nhánh `fix/v1.2.0-bugs` (commit gần nhất `c8cc3fa`, 21:58). Không build lại được lúc chạy vì Gradle báo `Unable to establish loopback connection` khi nối với daemon; mã app không đổi kể từ commit trên.
- `minSdk = 26`, `targetSdk = 36` (wave/app/build.gradle.kts), nên máy ảo 1 dùng đúng API 26.
- Cài app bằng `adb install -r -g`, máy ảo mới tạo nên không còn dữ liệu cũ. Ngôn ngữ hệ thống của cả hai máy ảo là tiếng Anh nên app hiện tiếng Anh (app theo ngôn ngữ hệ thống).
- Điều khiển bằng `adb` (`input`, `uiautomator dump`, `screencap`). Nhạc mẫu: tệp `wave_nfr07_mau.mp3` (sóng sin 440 Hz, 90 giây, 128 kbps) tạo bằng ffmpeg rồi `adb push` vào `/sdcard/Music`.
- Ảnh bằng chứng: `report/kiem_thu/nfr07/` (tiền tố `a26_` cho điện thoại API 26, `tab_` cho máy tính bảng).

## Thiết bị

| Máy ảo (AVD) | Android (API) | Độ phân giải, mật độ | Image |
|---|---|---|---|
| `Wave_API26_Phone` (điện thoại 5,2'') | 8.0.0 (26) | 1080×1920, 420 dpi | `system-images;android-26;google_apis;x86_64` r16 |
| `Wave_Tablet_10in` (máy tính bảng kiểu Pixel Tablet, ~10'') | 17 (37) | 1600×2560 dọc / 2560×1600 ngang, 320 dpi | `system-images;android-37.0;google_apis_playstore;x86_64` |

## Kết quả từng bước

| # | Bước | Điện thoại API 26 | Máy tính bảng API 37 |
|---|---|---|---|
| 1 | Mở app, `am start -W` nguội 3 lần (TotalTime) | **Đạt** – 2364 / 1761 / 1675 ms; mở lại khi đang ở chế độ máy bay: 1265 ms (`a26_01`, `a26_02`) | **Đạt** – ngay sau khi máy ảo vừa khởi động: 7617 / 8640 / 6687 ms; đo lại sau khi dùng app: 3513 / 3541 / 3493 ms (`tab_01`, `tab_02`) |
| 2 | Chuyển đủ 5 tab (Trang chủ, Nhạc, Phim, Tin tức, Cá nhân) | **Đạt** – không lỗi, bố cục đúng (`a26_02`–`a26_06`) | **Đạt** (`tab_02`–`tab_06`) |
| 3 | Phát một bài nhạc trên máy (Nhạc › Library › Files) | **Đạt có ghi chú** – phát được, MediaSession báo PLAYING (`a26_07`). Lần đầu mở Files báo "No audio files found" dù MediaStore đã có tệp; tắt app mở lại thì bài hiện ra | **Đạt** – bài hiện ngay, PLAYING (`tab_07`) |
| 4 | Mở tab Phim, phát 1 phim (Big Buck Bunny, "Watch now") | **Đạt** – phim chạy (hai ảnh chụp cách 4 giây khác nhau), nhạc tự tạm dừng (`a26_08`) | **Đạt** – như điện thoại (`tab_08`) |
| 5 | Mở tab Tin tức, mở 1 bài, xem tóm tắt | **Đạt** – khung "Key takeaways · AI generated" hiện tóm tắt (`a26_09`) | **Đạt** (`tab_09`) |
| 6 | Bật chế độ máy bay, mở mục Đã lưu (Saved) và đọc bài | **Đạt** – xác nhận mất mạng (`Active default network: none`); tắt app rồi mở lại, hiện "You are offline", mục Saved có bài đã lưu, đọc được cả tóm tắt AI (`a26_10`, `a26_11`) | **Đạt** – như điện thoại (`tab_10`, `tab_11`) |
| 7 | Xoay ngang (`user_rotation 1`, `accelerometer_rotation 0`), chụp bố cục | Không làm (chỉ yêu cầu cho máy tính bảng) | **Đạt** – màn hình 2560×1600; nội dung ở bên trái, khung "Now Playing" ở bên phải; không có chữ bị cắt, thanh tab vẫn dùng được (`tab_12`–`tab_15`) |
| 8 | Chuyển giao diện tối trong Cá nhân | **Đạt** – Appearance › Dark, cả app đổi màu ngay (`a26_12`, `a26_13`) | **Đạt** – làm khi đang xoay ngang (`tab_16`, `tab_17`) |
| – | Crash / ANR của app trong cả lần chạy | 0 crash, 0 ANR (`logcat -b crash`) | 0 crash, 0 ANR |

**Kết luận NFR-07: Đạt** trên Android 8.0 (API 26, phiên bản tối thiểu) và máy tính bảng 10 inch (API 37) ở cả hai hướng màn hình. Mọi chức năng chính đều chạy được.

## Ghi chú, lỗi nhỏ

1. **Danh sách Files không tự làm mới (API 26):** tệp nhạc thêm vào máy khi app đang mở không hiện ra, kể cả khi kéo để làm mới. Phải tắt app rồi mở lại. Đây là lỗi nhỏ, không chặn chức năng.
2. **Thời gian mở app trên máy tính bảng lâu hơn** (khoảng 3,5 giây, hoặc 6,7–8,6 giây ngay sau khi máy ảo vừa khởi động). Lúc đo, máy chạy cùng lúc 3 máy ảo và đây là bản debug, nên con số này chỉ để tham khảo, không dùng để đánh giá NFR-01.
3. Trên điện thoại API 26, `gfxinfo` ghi 11,5 % khung hình bị giật; trên máy tính bảng là 50 % (chỉ đếm 50 khung, ngay sau khi mở app). Máy ảo vẽ bằng GPU giả lập nên không dùng các con số này cho NFR-02.
4. Trên API 26, lệnh `adb shell svc wifi disable` và broadcast `AIRPLANE_MODE` bị hệ thống từ chối (SecurityException trong tiến trình `svc`, không phải lỗi của app). Vì vậy chế độ máy bay được bật bằng màn hình Cài đặt; trên API 37 dùng `cmd connectivity airplane-mode enable`.
5. Mật độ 320 dpi trên màn 1600×2560 tương ứng màn khoảng 9,4–10 inch; bố cục khi xoay ngang là bố cục hai khung của app, không phải giao diện điện thoại kéo giãn.
