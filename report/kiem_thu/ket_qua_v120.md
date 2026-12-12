# Kết quả kiểm thử Wave v1.2.0

- **Ngày chạy:** 11/12/2026, từ 19:55 đến 20:55 (giờ Việt Nam, Asia/Saigon, UTC+7)
- **Người chạy:** Claude, chạy trên máy tính của nhóm, điều khiển máy ảo qua `adb` (`uiautomator dump`, `input`, `screencap`, `dumpsys`)
- **Mã nguồn:** `wave/` commit `e056d1a` (11/12/2026 19:15, "release Wave v1.2.0 …"), `versionName 1.2.0`, `versionCode 4`. Không sửa tệp nào của mã nguồn (`git status` chỉ có `gradle/gradle-daemon-jvm.properties` chưa theo dõi, đã có từ trước).
- **Máy chủ:** `https://wave-api.truongminhkhue301.workers.dev` (giá trị mặc định trong `app/build.gradle.kts`)
- **JDK:** JBR của Android Studio `D:\Program Files\Android\jbr` (OpenJDK 25.0.4.1), Gradle 9.5.0, `--no-daemon`, tắt tự dò JDK (`-Dorg.gradle.java.installations.auto-detect=false`).
- **Ghi chú môi trường:** chạy Gradle trong công cụ của Claude vẫn báo `Unable to establish loopback connection` như lần trước; chạy cùng lệnh trong tab Terminal thường của Windows thì build được.
- Ảnh chụp: `report/kiem_thu/v120/`. Nhật ký và số liệu thô: `report/kiem_thu/v120/logs/`.

## Thiết bị

| Thiết bị | Loại | Android (API) | Màn hình | Ghi chú |
|---|---|---|---|---|
| Pixel 8 (AVD `Pixel_8`, `sdk_gphone16k_x86_64`) | Máy ảo | 17 (API 37) | 1080×2400, 420 dpi | Múi giờ máy ảo `Asia/Bangkok` (UTC+7, cùng giờ với Việt Nam), đồng hồ máy ảo khớp máy tính (19:55:47). Giao diện tối, ngôn ngữ app Tiếng Việt. |
| Samsung Galaxy S25+ | Máy thật | 17 | 6,7" | **Không kết nối** lúc chạy (`adb devices` chỉ có `emulator-5554`), nên không đo được trên máy thật. |

Trước khi chạy: `adb uninstall com.tmk301.wave` (bản cũ v1.1.1) rồi `adb install -g app-debug.apk` (v1.2.0), nên máy ảo không còn dữ liệu cũ.

---

## 1. Kiểm thử tự động

### 1a. Kiểm thử đơn vị Android

Lệnh (chạy trong `wave/`):

```
set JAVA_HOME=D:\Program Files\Android\jbr
gradlew.bat --no-daemon -Dorg.gradle.java.installations.auto-detect=false "-Dorg.gradle.java.installations.paths=D:\Program Files\Android\jbr" :app:testDebugUnitTest
```

Kết quả (báo cáo HTML `wave/app/build/reports/tests/testDebugUnitTest/index.html`, 19:57):

| Tổng | Đạt | Lỗi | Bỏ qua | Thời gian chạy test | Thời gian cả lệnh Gradle |
|---|---|---|---|---|---|
| **501** | **501** | 0 | 0 | **2,339 s** | 56 s |

85 lớp kiểm thử. Ảnh: `report/Images/ket_qua_unit_test_v120.png` (chụp báo cáo HTML bằng Edge chạy ẩn).

| Lớp | Số ca | Đạt |
|---|---|---|
| `in.melo.data.wave.WaveCustomNewsAndWhisperTest` | 9 | 9 |
| `in.melo.utils.HardwareBitmapsTest` | 3 | 3 |
| `in.melo.data.wave.news.WaveNewsTest` | 3 | 3 |
| `in.melo.data.wave.movies.WaveMovieStoreTest` | 3 | 3 |
| `in.melo.data.wave.WaveDiscoveryEnginesTest` | 4 | 4 |
| `in.melo.data.preferences.WaveSettingsTest` | 2 | 2 |
| `in.melo.data.preferences.NavTabsTest` | 5 | 5 |
| `in.melo.utils.TranslationsTest` | 2 | 2 |

Khớp con số trong báo cáo: v1.1.1 có 489 ca, v1.2.0 thêm 12 ca (9 + 3) thành 501. **Kết quả: Đạt (501/501).**

Nhật ký: `logs/unit_test_gradle.log`, XML: `logs/unit_test_xml.zip`.

### 1b. Kiểm thử `wave-api`

Lệnh: `cd wave/wave-api && npm test` (đã có `node_modules`, không cần `npm install`). Thêm `npx tsc --noEmit`.

| Bộ | Ca | Đạt | Lỗi | Thời gian |
|---|---|---|---|---|
| `node --test src/waveApi.test.ts` | **15** (7 nhóm) | **15** | 0 | 165 ms |
| `tsc --noEmit` (kiểm tra kiểu) | – | không lỗi | 0 | – |

7 nhóm: IpRateLimiter, parseRssItems, fetchEnrichedMovies, summarize helpers & router, SSRF guard & custom feed discovery, Whisper AI endpoint, Shared SQLite Whisper lyrics store. **Kết quả: Đạt (15/15).** Nhật ký: `logs/wave_api_npm_test.txt`.

---

## 2. Build và cài đặt

| Bước | Lệnh | Kết quả |
|---|---|---|
| Build debug | `gradlew.bat --no-daemon … :app:assembleDebug` | Thành công, 32 s, APK 124 MB |
| Gỡ bản cũ | `adb uninstall com.tmk301.wave` (v1.1.1) | Success |
| Cài bản mới | `adb install -g app-debug.apk` | Success, `versionName=1.2.0` |
| Samsung S25+ | `adb devices -l` | Không thấy máy, bỏ qua |

---

## 3. Ca kiểm thử thủ công

### Bảng tổng hợp

| TC | Kết quả | Tóm tắt |
|---|---|---|
| TC-26 | **Đạt một phần** | Phụ đề Whisper hiện sau 18 s, lưu cục bộ và phát lại được khi offline (với phim đã tải). Hai điểm lệch: (1) có đoạn chỉ có câu gốc, không có câu tiếng Việt dù chọn Song ngữ; (2) khi offline app báo lỗi chung, **không** báo "Cần kết nối mạng để sử dụng Whisper AI." |
| TC-27 | **Đạt một phần** | Bật "Tự tạo lời…", lời Whisper hiện kèm nhãn "Tạo bởi Wave Whisper AI" (124 s với lệnh tạo tay, 37 s với chế độ tự tạo). Bản nhạc không lời **không** báo "Không phát hiện giọng hát…", mà hiện lời bịa ("Thank you.", "The"). Bài "Em Của Ngày Hôm Qua" bị lấy nhầm lời bài khác. |
| TC-28 | **Đạt** (có ghi chú) | Thêm tinhte.vn tìm được RSS sau 5,4 s, bài Tinh Tế hiện sau khi làm mới; `localhost` và `http://127.0.0.1` bị từ chối; tắt Dân Trí thì không còn bài Dân Trí. Ghi chú: tên hiển thị tự điền là "Trang chủ" thay vì "Tinh Tế". |
| TC-05 | **Đạt** | Offline: tin đã lưu đệm, banner "Đang offline", "Cập nhật lúc 20:32". |
| TC-13 | **Đạt** | Thu hồi quyền nhạc: app không lỗi (PID giữ nguyên), hiện thẻ xin quyền. |
| TC-19 | **Đạt** | Tóm tắt 2–3 ý, nhãn "Tạo bởi AI"; thời gian 2,1–4,2 s. |
| TC-20 | **Đạt** | Kéo làm mới: "Cập nhật lúc" đổi từ 20:32 sang 20:37. |
| TC-03 | **Không đạt (một phần)**, như v1.1.1 | Nhạc trên máy phát được khi offline; nội dung trực tuyến báo "Không thể đọc danh sách phát YouTube Music này.", vẫn chưa nói rõ là cần mạng. |
| TC-09 | **Đạt** | Build bằng `-PWAVE_API_BASE_URL=https://khong-ton-tai.invalid`, không sửa tệp. App không lỗi; tin vẫn đọc trực tiếp từ RSS; tóm tắt chuyển sang "Tóm tắt nhanh (offline)"; phim dùng danh mục có sẵn. |
| TC-11 | **Chưa chạy** | Không tìm được bài bị giới hạn vùng từ Việt Nam (lần thử ở v1.1.1 cũng vậy). |

Tổng (10 ca): Đạt 6 (TC-28, 05, 13, 19, 20, 09; TC-28 có ghi chú), Đạt một phần 2 (TC-26, TC-27), Không đạt 1 (TC-03), Chưa chạy 1 (TC-11).

### TC-26: Phụ đề Whisper AI cho phim (song ngữ, offline)

1. **Cá nhân, mặc định (20:07):** "Tự tạo lời bằng Whisper AI" **tắt**, "Phụ đề tự động" = **Tắt**, "Gợi ý cá nhân hoá" và "Tóm tắt tin bằng AI" bật. Khớp NFR-10 (phụ đề và tự tạo lời mặc định tắt). Ảnh `TC-26_00_ca_nhan_mac_dinh.png`.
2. Chạm "Phụ đề tự động": bảng "Phụ đề Whisper AI" có 4 lựa chọn (Tắt, Ngôn ngữ gốc, Tiếng Việt (AI), Song ngữ (Việt + Gốc)) và dòng "Nhận diện theo từng đoạn âm thanh 45 giây và lưu cục bộ để xem lại ngoại tuyến." Chọn **Song ngữ**. Ảnh `TC-26_01_chon_che_do_phu_de.png`, `TC-26_02_ca_nhan_song_ngu.png`.
3. **Phim "Tears of Steel", có mạng.** Chạm "Xem ngay" lúc 20:08:08. Hiện "Đang tạo phụ đề AI…" tới giây 14; **phụ đề đầu tiên hiện lúc giây 18** ("You're a jerk, Tom."). Xem khoảng 3 phút. Ảnh `TC-26_03_bat_dau_phat.png`, `TC-26_04_phu_de_dau_tien.png`, `report/Images/phu_de_whisper.png`.
4. Tệp phụ đề lưu ở `no_backup/wave/subtitles/b5d6678a80f11fa38402.json` (2.186 byte, xem `logs/TC-26_subtitle_store.json`): `movieId` `blender-tears-of-steel`, 5 đoạn 45 giây (0–225 s), 18 câu. **Đoạn 0 và đoạn 2 chỉ có câu tiếng Anh, không có `translatedText`**; đoạn 1, 3, 4 có câu tiếng Việt. Trên màn hình, 54 giây đầu chỉ hiện câu tiếng Anh, từ câu "Robot's memory synced and locked." mới hiện hai dòng "Bộ nhớ của robot đã được đồng bộ và khóa lại." / câu gốc.
5. **Bật chế độ máy bay (20:11:22) rồi tua về 00:20 trên bản phát trực tuyến:** video đứng ở 00:20 và hiện "Phát video bị gián đoạn. Kiểm tra kết nối mạng hoặc xem bản đã tải về." Phim phát trực tuyến không xem lại được khi offline vì video không có trong bộ đệm, nên không kiểm tra phụ đề được theo cách này. Ảnh `TC-26_05_offline_phat_lai_1.png`.
6. **Tải phim về rồi xem lại offline:** tắt máy bay, tải "Tears of Steel" (72,9 MB, 25 s). Bật máy bay (20:14:23), mở phim, tua về đầu. Phụ đề đã lưu **hiện đúng** khi offline: "We have main engine start, four, three, two, one.", "You're a jerk, Tom.", "Look, Celia, …", "All right, fine. I'm freaked out.", "Whatever, Tom. We're done.", rồi câu song ngữ "Bộ nhớ của robot…". Ảnh `TC-26_06_offline_ban_tai_phu_de_0/1.png`. Xen giữa các câu, và sau phần đã có phụ đề, app hiện **"Không thể nhận diện âm thanh lúc này. Vui lòng thử lại sau."** Ảnh `TC-26_07_offline_loi_chung.png`.
7. **Phim khác chưa có phụ đề, offline:** tải "Sintel" (73,8 MB) khi có mạng nhưng không mở. Bật máy bay (20:16:56), mở Sintel: hiện "Đang tạo phụ đề AI…" rồi **"Không thể nhận diện âm thanh lúc này. Vui lòng thử lại sau."**, không phải câu mong đợi "Cần kết nối mạng để sử dụng Whisper AI." Phim vẫn phát bình thường. Ảnh `TC-26_08_phim_moi_offline.png`.
   - Nguyên nhân (đọc mã, không sửa): `WaveWhisperClient.transcribeAudioChunk` trả mã `"offline"` khi mất mạng, nhưng `MoviePlayerScreen.kt` (khoảng dòng 151–152) chỉ có chuỗi cho `rate_limit` và lỗi chung, không đổi `"offline"` thành `wave_whisper_error_offline`. Phần lời bài hát (`PlayerViewModel.kt` dòng 780) thì có đổi.
8. **Kết quả: Đạt một phần.** Tạo phụ đề, lưu cục bộ, xem lại offline: đạt. Thông báo offline sai câu, và một số đoạn thiếu câu tiếng Việt ở chế độ Song ngữ.

### TC-27: Tự tạo lời bài hát bằng Whisper AI

1. Bật "Tự tạo lời bằng Whisper AI" trong Cá nhân (bước 2 của TC-26).
2. Tìm "em cua ngay hom qua son tung" (adb không gõ được dấu), phát "Em Của Ngày Hôm Qua" (YouTube Music, OPUS 48 kHz). Mở lời lúc 20:19:08: sau khoảng 5 s hiện lời **của bài khác** ("Bài Hát: Anh Yêu Em Nhiều Hơn Ngày Hôm Qua – Trình Bày: Lâm Chấn Huy"). Bài này hiện tên nghệ sĩ là "Bài hát", không có "Sơn Tùng M-TP", nên app tìm lời theo tên bài và lấy nhầm. Whisper không chạy vì app nghĩ bài đã có lời. Ảnh `TC-27_01_loi_sai_bai.png`.
3. **Tạo tay bằng Whisper** (Tuỳ chọn lời › "Tạo lời bằng Whisper AI") trên bài "Như Một Người Rưng" (OSAD và Hà An Huy), chạm lúc 20:27:02: **sau 124 s** hiện lời đồng bộ có dấu tiếng Việt và nhãn **"Tạo bởi Wave Whisper AI"**. Ảnh `TC-27_03_ket_qua.png`, `TC-27_04_badge_whisper.png`, `report/Images/loi_bai_hat_whisper.png`. Ghi chú: cuối lời có câu bịa của Whisper "Hẹn gặp lại các bạn trong những video tiếp theo." mà bộ lọc câu bịa chưa chặn.
4. **Bản không lời:** tìm "relaxing piano instrumental", phát "When She Loved Me" (Disney Peaceful Piano), mở lời lúc 20:30:21. App tự chạy Whisper vì bài chưa có lời: "Đang tải lời bài hát…" 29 s, **sau 37 s** hiện nhãn "Tạo bởi Wave Whisper AI" với lời bịa: "The", "The", "Thank you." lặp 7 lần. **Không** hiện "Không phát hiện giọng hát hoặc lời thoại rõ ràng trong bản này." Ảnh `TC-27_06_khong_loi_ket_qua.png`.
5. Phần giới hạn tần suất Whisper (24 yêu cầu/phút theo `wave-api/src/index.ts`): **không chạy**, vì phải tạo hơn 24 đoạn âm thanh thật trong 1 phút qua app.
6. **Kết quả: Đạt một phần.** Nhãn Whisper, tự tạo lời khi bài chưa có lời: đạt. Bản không lời: không đạt (lời bịa thay vì báo không có giọng hát). Ghi thêm lỗi lấy nhầm lời khi bài thiếu tên nghệ sĩ.

### TC-28: Nguồn báo tuỳ chỉnh

1. Tin tức › biểu tượng "Quản lý nguồn báo": bảng "Nguồn báo" có ô "Tên miền hoặc đường dẫn RSS", nút "Tìm nguồn", Nguồn gợi ý (Tinh Tế, GenK, CafeF, Spiderum), "Nguồn của bạn (0)", 4 nguồn mặc định. Ảnh `TC-28_00_nguon_bao_ban_dau.png`.
2. Nhập `tinhte.vn`, chạm "Tìm nguồn": **sau 5,4 s** hiện "Đã tìm thấy RSS · 5 bài mẫu", `https://tinhte.vn/rss/`. Chọn chủ đề "Công nghệ", "Thêm nguồn": "Nguồn của bạn (1)". Ảnh `TC-28_01_tim_thay_rss.png`. Ghi chú: ô "Tên hiển thị" tự điền **"Trang chủ"** (có lẽ lấy từ tiêu đề kênh RSS), nên bài Tinh Tế hiện nhãn "Trang chủ · Công nghệ".
3. Nhập `localhost`: sau 5,6 s báo **"Vui lòng nhập tên miền hoặc liên kết công khai hợp lệ."** Nhập `http://127.0.0.1`: cùng thông báo, sau 5,5 s. Ảnh `TC-28_02_tu_choi_localhost.png`, `TC-28_02_tu_choi_http___127_0_0_1.png`.
4. Tắt công tắc Dân Trí. Ảnh `report/Images/nguon_bao.png` (= `TC-28_03_tat_dan_tri.png`).
5. Đóng bảng, kéo làm mới lúc 20:32:54. Hàng chip nguồn còn VnExpress, Tuổi Trẻ, Thanh Niên, "Trang chủ" (Tinh Tế); không còn Dân Trí. Chip "Trang chủ" có bài Tinh Tế lúc 20:30 và 20:24. Ảnh `TC-28_04_bai_tinh_te.png`. Cuộn 8 trang "Tất cả báo": Thanh Niên 16, VnExpress 6, "Trang chủ" 5, Tuổi Trẻ 3 lần xuất hiện, **Dân Trí 0**.
6. Cuối buổi đã bật lại Dân Trí; nguồn Tinh Tế vẫn để trong app.
7. **Kết quả: Đạt** (ghi chú tên hiển thị "Trang chủ").

### TC-05: Tin tức khi offline (chạy lại)

`am force-stop`, bật chế độ máy bay (20:36:00), mở lại app, vào Tin tức: hiện banner **"Đang offline"**, **"Cập nhật lúc 20:32"** và danh sách tin đã lưu đệm. **Đạt.** Ảnh `TC-05_offline_tin_tuc.png`.

### TC-13: Từ chối quyền đọc tệp nhạc (chạy lại)

`adb shell pm revoke com.tmk301.wave android.permission.READ_MEDIA_AUDIO`, mở app, Nhạc › Thư viện › Tệp trên máy: hiện thẻ **"Quyền truy cập nhạc trên điện thoại này"** với nút "Cho phép". App không lỗi (PID 14571 trước và sau). Đã cấp lại bằng `pm grant` (`granted=true`). **Đạt.** Ảnh `TC-13_the_xin_quyen.png`.

### TC-19: Tóm tắt AI khi có mạng (chạy lại)

Mở bài khi có mạng, AI bật: khối "Tóm tắt nhanh", nhãn **"Tạo bởi AI"**, 2–3 ý. Đo từ lúc chạm bài tới lúc hết "Đang tóm tắt 3 ý chính…" (đã gồm độ trễ của `uiautomator dump`, khoảng 1–2 s mỗi lần đọc):

| Bài | Nguồn | Thời gian |
|---|---|---|
| "Sân bay Long Thành cùng cảng biển…" | – | 4,22 s |
| "Đi xem màn hình Samsung Spatial Signage…" | – | 2,13 s |
| "Cho con đọc sách tiếng Anh không tốn đồng nào…" | – | 2,13 s |
| "Giáng My tái hiện vẻ đẹp Hong Kong…" | VnExpress | ≤ 22,7 s (vòng đo có thể đã hết thời gian chờ, số này không chắc) |

Ghi chú: nhãn "Tạo bởi AI" hiện ngay khi mở bài, trước khi tóm tắt xong (lúc vẫn còn "Đang tóm tắt 3 ý chính…"). **Đạt.** Ảnh `TC-19_tom_tat_*.png`.

### TC-20: Kéo để làm mới tin (chạy lại)

Kéo xuống ở đầu danh sách Tin tức lúc 20:37:50, rồi bật chế độ máy bay để xem banner: "Cập nhật lúc" đổi từ **20:32** sang **20:37**. **Đạt.** Ảnh `TC-20a_keo_lam_moi.png`, `TC-20b_gio_cap_nhat.png`.

### Giờ bài Tuổi Trẻ (lỗi +7 giờ cũ)

Lúc 20:30 (đồng hồ máy ảo khớp máy tính, múi giờ `Asia/Bangkok`), tab Tin tức hiện các bài Tuổi Trẻ lúc **01:57**, **01:50**, **01:45**. RSS gốc `https://tuoitre.vn/rss/tin-moi-nhat.rss` ghi `<pubDate>12/11/2026 6:57:00 PM</pubDate>`, `6:50:00 PM`, `6:45:00 PM` (định dạng không có múi giờ). Vậy app hiện **lệch +7 giờ** (18:57 → 01:57). **Lỗi vẫn còn ở v1.2.0.** Ảnh `BUG_tuoi_tre_lech_gio.png`.

Ở bản TC-09 (máy chủ sai, app đọc RSS trực tiếp), một bài Tuổi Trẻ có `pubDate` `12/11/2026 12:00:00 PM` lại hiện "20:42" (giờ lúc mở), có thể do không đọc được ngày.

### TC-03: Nhạc khi mất mạng (xem lại, không sửa)

Tệp nhạc thử: tạo `bai_thu_offline.wav` (40 s, giọng đọc TTS của Windows), `adb push` vào `/sdcard/Music` (tệp `.mp3` của lần trước không còn trên máy ảo).

Bật chế độ máy bay: Nhạc › Thư viện › Tệp trên máy › `bai_thu_offline` **phát được** (`PlaybackState PLAYING`). Mở "20 video thịnh hành tại Việt Nam": "0 bài hát", **"Không thể đọc danh sách phát YouTube Music này."**, "Danh sách phát này đang trống." Giống v1.1.1, chưa có câu nói rõ là cần mạng. **Không đạt (một phần)**, chưa đổi. Ảnh `TC-03a_nhac_tren_may_offline.png`, `TC-03b_nhac_online_offline.png`.

### TC-09: Máy chủ trung gian sai địa chỉ

`app/build.gradle.kts` đọc `WAVE_API_BASE_URL` bằng `providers.gradleProperty(...)` hoặc `local.properties`, nên truyền được qua `-P` mà không sửa tệp. Build một bản cài **song song** với app id riêng để không đụng bản đang cài:

```
gradlew.bat --no-daemon … :app:assembleDebug "-PmeloTestApplicationId=com.tmk301.wave.tc09" "-PWAVE_API_BASE_URL=https://khong-ton-tai.invalid"
```

(Trong PowerShell phải đặt hai tham số `-P…` trong dấu nháy; không có nháy thì PowerShell tách `com.tmk301…` ở dấu chấm và build lỗi.) Build thành công trong 34 s, cài `com.tmk301.wave.tc09`.

Quan sát: app mở bình thường, không thoát (PID 18899 vẫn chạy). Tin tức vẫn có tin vì app **đọc RSS trực tiếp** khi máy chủ lỗi. Mở bài: **"Tóm tắt nhanh (offline)"** với 2 ý trích từ mô tả. Tab Phim dùng danh mục có sẵn trong APK (Big Buck Bunny hiện 09:56). **Đạt.** Ảnh `TC-09a…d_*.png`. Sau khi thử đã gỡ `com.tmk301.wave.tc09` và chép lại APK debug bình thường vào `app/build/outputs/apk/debug/app-debug.apk`. Bản `com.tmk301.wave` trên máy ảo luôn là bản thường.

Ghi thêm: thử URL `http://` không phải localhost sẽ bị chặn ngay lúc build (`require(...)` trong `build.gradle.kts`: "WAVE_API_BASE_URL must be an HTTPS URL"); chưa chạy thử trường hợp này.

### TC-11: Bài bị giới hạn vùng

**Chưa chạy.** Máy ảo dùng mạng Việt Nam; lần thử ở v1.1.1 với "Hát cho một người nằm xuống" đều phát được. Chưa tìm được bài bị chặn ở Việt Nam một cách nhanh chóng.

---

## 4. Ảnh cho báo cáo (`report/Images/`)

| Tệp | Nội dung | Ghi chú |
|---|---|---|
| `ca_nhan.png` | Cá nhân: mục "AI & QUYỀN RIÊNG TƯ" với "Tự tạo lời bằng Whisper AI" (bật), "Phụ đề tự động: Song ngữ (Việt + Gốc)" | **Ghi đè**; bản cũ v1.1.1 đã sao lưu ở `kiem_thu/v120/ca_nhan_v111.png` |
| `nguon_bao.png` | Bảng "Nguồn báo": nguồn Tinh Tế đã thêm, lỗi `http://127.0.0.1`, Dân Trí tắt | Mới |
| `phu_de_whisper.png` | Trình phát "Tears of Steel" với phụ đề song ngữ Việt + Anh | Mới |
| `loi_bai_hat_whisper.png` | Lời "Như Một Người Rưng" kèm nhãn "Tạo bởi Wave Whisper AI" | Mới. Ảnh có dòng bịa "Hẹn gặp lại các bạn…" (xem TC-27) |
| `ket_qua_unit_test_v120.png` | Báo cáo HTML kiểm thử đơn vị: 501 tests, 0 failures, 0 skipped, 2.339s, 100% | Mới |

---

## 5. Yêu cầu phi chức năng

### NFR-01: Khởi động nguội

`./gradlew :app:tasks` có `assembleRelease`, nhưng repo không có `.signing/melo-release.properties` nên APK release chưa ký. Cách làm (không sửa tệp):

1. `gradlew.bat … :app:assembleRelease "-PmeloTestApplicationId=com.tmk301.wave.rel"` (4 phút 34 giây). Kiểu build release của dự án **không bật R8/thu nhỏ mã**, nên đây là bản release không thu nhỏ.
2. `zipalign -p 4` rồi `apksigner sign` bằng khoá debug (`~/.android/debug.keystore`), cài song song với app id `com.tmk301.wave.rel`. Mở lần đầu để qua màn đồng ý và chào mừng.
3. Đo: `adb shell am force-stop <pkg>` rồi `adb shell am start -W -S -n <pkg>/in.melo.LauncherMint`, 5 lần, lấy `TotalTime` (mọi lần đều `LaunchState: COLD`).

| Bản | Lần 1 | 2 | 3 | 4 | 5 | **Trung bình** | Mục tiêu < 2 s |
|---|---|---|---|---|---|---|---|
| Release (không thu nhỏ, ký khoá debug), 20:48 | 1247 | 1472 | 1310 | 1340 | 1222 | **1318 ms** | **Đạt** (máy ảo) |
| Debug, 20:49 | 3641 | 3618 | 3798 | 3702 | 3702 | **3692 ms** | Không đạt |

So với v1.1.1 debug (3504 ms), bản debug v1.2.0 chậm hơn khoảng 190 ms. Samsung S25+ không kết nối nên **chưa đo trên máy thật**. Nhật ký: `logs/nfr01_release.txt`, `logs/nfr01_debug.txt`. Sau khi đo đã gỡ `com.tmk301.wave.rel`.

### NFR-02: Chuyển tab

Lệnh: `adb shell dumpsys gfxinfo <pkg> reset`, chạm lần lượt 5 tab (Trang chủ, Nhạc, Phim, Tin tức, Cá nhân), mỗi lần cách 1,2 s, 4 vòng (20 lần chuyển), rồi `adb shell dumpsys gfxinfo <pkg>`.

| Bản | Khung đã vẽ | Khung giật | 50% | 90% | 95% | 99% | Missed Vsync | Slow UI thread |
|---|---|---|---|---|---|---|---|---|
| Release | 980 | **492 (50,20%)** | 44 ms | **57 ms** | **65 ms** | 117 ms | 31 | 443 |
| Debug | 956 | **488 (51,05%)** | 44 ms | **61 ms** | **81 ms** | 150 ms | 35 | 452 |

Trên máy ảo, khoảng một nửa số khung bị giật và 50% số khung mất 44 ms (khoảng 23 khung/giây). **Không đạt trên máy ảo.** Máy ảo vẽ bằng GPU giả lập, và app vẽ liên tục hiệu ứng kính mờ nền, nên số này chưa đại diện cho máy thật; cần đo lại trên S25+. Chưa đo được thời gian chuyển tab tính bằng giây (cần quay màn hình 60 khung/giây). Nhật ký: `logs/nfr02_*_gfxinfo.txt`.

### NFR-03: Từ lúc chạm bài tới lúc phát (Wi-Fi của máy ảo)

Cách đo: tạm dừng nhạc, ghi giờ trên máy tính, `adb shell input tap` vào bài, rồi đọc liên tục `adb shell dumpsys media_session` tới khi `PlaybackState` là `PLAYING`. Mỗi lần đọc mất khoảng 150 ms, nên kết quả có thể dư khoảng 150 ms. Bản debug.

| Loại | Lần 1 | Lần 2 | Lần 3 | **Trung bình** | Mục tiêu < 1 s |
|---|---|---|---|---|---|
| Tệp trên máy (`bai_thu_offline.wav`) | 424 ms | 267 ms | 243 ms | **311 ms** | Đạt |
| YouTube Music ("Nấu ăn cho em", "hai triệu năm", "Đưa Nhau Đi Trốn (Chill Version)", tìm từ khoá "den vau") | 2051 ms | 2010 ms | 1969 ms | **2010 ms** | **Không đạt** |

### NFR-06: Số lần chạm và kích thước

**Số lần chạm từ Trang chủ** (đếm theo giao diện v1.2.0):

| Đích | Các bước | Số chạm |
|---|---|---|
| Phát một bài nhạc | Nhạc (1) › chạm thẻ bài trong Khám phá (2). Nếu Trang chủ có mục "Nghe gần đây" thì chạm thẳng bài: 1 chạm | 2 (1 nếu có lịch sử) |
| Xem một phim | Chạm thẻ phim ở Trang chủ (1) › "Xem ngay" (2) | 2 |
| Đọc một bài báo | Chạm thẻ tin ở Trang chủ (mục "Dành cho bạn" / "Tin nổi bật") (1) | 1 |
| Mở bài đã lưu | Tin tức (1) › **vuốt** hàng chip chủ đề sang trái tới "Đã lưu" › "Đã lưu" (2) › chạm bài (3) | 3 (cộng 1 lần vuốt) |

Tất cả ≤ 3 chạm: **Đạt**. Ghi chú: "Đã lưu" nằm cuối hàng chip chủ đề, ngoài màn hình, phải vuốt mới thấy.

**Vùng chạm < 48 dp** (`uiautomator dump` trên 5 tab, 420 dpi nên 48 dp = 126 px, đã bỏ các phần tử bị cắt ở mép màn hình):

| Màn hình | Phần tử | Kích thước |
|---|---|---|
| Nhạc | Nút "Cuộn tới gợi ý" | 56 × 32 dp |
| Tin tức | 4 chip nguồn báo (Tất cả báo, VnExpress, Tuổi Trẻ, Thanh Niên) | cao 44 dp |

**Cỡ chữ:** `uiautomator` không cho biết cỡ chữ (sp), chỉ cho biết chiều cao khung chữ. Nhãn thanh điều hướng (Trang chủ, Nhạc…), nhãn "Offline", "CC BY 3.0" cao 14 dp; dòng phụ ("2008 · 08:00", "Còn 10 phút") cao 15 dp; tên thẻ nhạc 16 dp. Với chữ một dòng, chiều cao 14–16 dp tương ứng cỡ chữ khoảng 11–12 sp, **nhỏ hơn 14 sp**. Đây là nhãn và chú thích, không phải chữ nội dung (tiêu đề, đoạn văn tin tức lớn hơn). Cần kiểm tra lại cỡ chữ trong mã giao diện. Danh sách chi tiết: `logs/nfr06_vung_cham_co_chu.txt`.

### NFR-08: CI và lint

**Workflow** `wave/.github/workflows/build.yml` ("Build"), chạy khi push lên `main`, pull request (bỏ qua thay đổi chỉ ở `docs/**`, `protocol/**`, `**.md`) và chạy tay; `ubuntu-latest`, giới hạn 45 phút:

1. Checkout, JDK 21 (Temurin), cài Android SDK platform 37 và build-tools 36.0.0, setup Gradle.
2. **Kiểm tra token giao diện:** `bash scripts/check-ui-tokens.sh`.
3. **Build, test, lint:** `./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :sharedUi:testDebugUnitTest :app:lintDebug`.
4. Tải lên báo cáo test, báo cáo lint và APK debug.

Kết quả lần chạy CI gần nhất **không xem được từ máy này**: repo `tmk301/wave` là repo riêng tư (API công khai trả 404), máy không có `gh`, và không đăng nhập tài khoản nào.

**Lint chạy trên máy** (`:app:lintDebug`, 4 phút 13 giây, 20:10):

| Mức | Số lượng |
|---|---|
| Error | **0** |
| Warning | **665** |
| Hint | 14 |
| Tổng | 679 |

Nhiều nhất: LogNotTimber 184, Typos 175, UseKtx 83, PrivateResource 30, MissingQuantity 16, GradleDependency 16, StaticFieldLeak 16, PluralsCandidate 16. Không có lỗi lint nên CI không dừng vì lint, nhưng NFR-08 ghi "không có lỗi lint": phần **lỗi** đạt, còn 665 cảnh báo. Báo cáo: `logs/lint-results-debug.html`, `.xml`.

---

## 6. Lỗi quan sát thêm (không sửa)

| # | Lỗi | Quan sát v1.2.0 | Ảnh / bằng chứng |
|---|---|---|---|
| B1 | Thời lượng Big Buck Bunny | Trang chi tiết và tab Phim vẫn ghi **08:00** (kèm "★ 6.5"). Danh mục có sẵn trong APK ghi `durationSec: 596` (09:56), và bản TC-09 (không có máy chủ) hiện đúng 09:56. Vậy số 08:00 đến từ dữ liệu máy chủ (TMDB). **Còn lỗi.** | `BUG_bbb_chi_tiet_08_00.png`, `TC-09d_phim.png` |
| B2 | Bảng tuỳ chọn không đóng sau "Thêm vào hàng đợi" | Tìm "lac troi" › "Thêm tuỳ chọn cho Lạc Trôi" › "Thêm vào hàng đợi": 2 giây sau bảng **vẫn mở**. Bảng còn ghi "Bài hát · 00:00". **Còn lỗi.** | `BUG_hang_doi_truoc.png`, `BUG_hang_doi_sau.png` |
| B3 | Giới hạn tần suất `wave-api` | 20:43:34, gửi 25 POST `/api/ai/summarize` liên tiếp (articleId khác nhau để không trúng bộ đệm) trong 28 s: yêu cầu **1–20 trả 200**, **21–25 trả 429** "Rate limit exceeded", `Retry-After: 33`. Lần này đúng giới hạn 20/phút. Ghi chú từ mã: bộ giới hạn (`new IpRateLimiter(60_000, 20)`) lưu trong bộ nhớ của từng isolate Cloudflare Worker, nên khi yêu cầu rơi vào isolate khác thì đếm lại từ đầu; điều này giải thích vì sao các lần thử ở v1.1.1 có lúc không nhận 429. | `logs/rate_limit_summarize.csv` |
| B4 | Giờ bài Tuổi Trẻ lệch +7 giờ | Xem mục trên. **Còn lỗi.** | `BUG_tuoi_tre_lech_gio.png` |
| B5 | Ký tự HTML chưa giải mã (mới phát hiện) | Bài Thanh Niên "Thủ tướng: Kh&aacute;t vọng Việt Nam…": tiêu đề và mô tả hiện nguyên `&aacute;`, `&ecirc;`, `&agrave;`… | `TC-19_tom_tat_1.png` |
| B6 | Lấy nhầm lời bài hát (mới phát hiện) | "Em Của Ngày Hôm Qua" hiện nghệ sĩ "Bài hát"; lời tìm được là của bài "Anh Yêu Em Nhiều Hơn Ngày Hôm Qua". | `TC-27_01_loi_sai_bai.png` |
| B7 | Whisper ghi câu bịa (mới phát hiện) | Bản piano không lời ra "Thank you." lặp lại; bài có lời có thêm câu "Hẹn gặp lại các bạn trong những video tiếp theo." | `TC-27_06_khong_loi_ket_qua.png`, `loi_bai_hat_whisper.png` |
| B8 | Thông báo offline của phụ đề (mới phát hiện) | Xem TC-26 bước 7. | `TC-26_08_phim_moi_offline.png` |

---

## 7. Trạng thái máy ảo sau khi chạy

- Chế độ máy bay: **tắt** (`airplane_mode_on = 0`).
- `READ_MEDIA_AUDIO`: **đã cấp lại** (`granted=true`).
- Đã cài: `com.tmk301.wave` v1.2.0 (debug). Đã gỡ `com.tmk301.wave.tc09` và `com.tmk301.wave.rel`.
- Dữ liệu trong app: đã tải "Tears of Steel" và "Sintel" (khoảng 147 MB), có phụ đề Whisper đã lưu, thêm nguồn Tinh Tế, Dân Trí **đã bật lại**, "Tự tạo lời" bật, phụ đề "Song ngữ". Có tệp `/sdcard/Music/bai_thu_offline.wav`.
- Mã nguồn `wave/`: không sửa tệp nào.

---

## Sau khi sửa lỗi (nhánh fix/v1.2.0-bugs)

- **Ngày chạy:** 11/12/2026, từ 21:27 đến 22:05 (giờ Việt Nam).
- **Nhánh:** `fix/v1.2.0-bugs` tạo từ `e056d1a`, **chỉ commit trên máy**, chưa push, chưa mở pull request. `wave-api` **chưa deploy** (không chạy `wrangler deploy`, không đăng nhập Cloudflare).
- **Commit:**

| Commit | Giờ | Nội dung |
|---|---|---|
| `2b5182f` | 21:39 | Tin tức (app): đọc ngày không múi giờ của Tuổi Trẻ theo giờ Việt Nam, năm 2 chữ số của Thanh Niên; giải mã ký tự HTML trong tiêu đề, mô tả (tối đa 2 lượt), cả bài lấy từ `wave-api` |
| `a1996b1` | 21:39 | `wave-api`: `parseFeedDateMs` (giờ Việt Nam cho ngày không múi giờ), `decodeHtmlEntities` đủ ký tự Latin-1, thời lượng phim lấy từ danh mục gốc thay vì TMDB, thêm câu bịa "Hẹn gặp lại các bạn trong những video…" |
| `3a7af5b` | 21:39 | Whisper (app): phụ đề phim báo "Cần kết nối mạng để sử dụng Whisper AI." khi offline (dùng chung hàm `whisperErrorMessageRes` với lời bài hát); lọc câu bịa của Whisper trong lời bài hát |
| `4f46c30` | 21:39 | Nhạc (app): khi offline, danh sách phát/album/nghệ sĩ YouTube Music và ô tìm kiếm báo "Cần kết nối mạng để phát nhạc trực tuyến." (chuỗi mới `wave_online_music_needs_network`, đủ 7 ngôn ngữ) |
| `7144c1e` | 21:39 | Phim (app): giữ thời lượng trong danh mục có sẵn của APK khi máy chủ trả số phút của TMDB |
| `c8cc3fa` | 21:58 | Tin tức (app): giải mã ký tự HTML cả trong bài đã lưu đệm từ trước khi sửa |

Tổng: 23 tệp, +409/−48 dòng.

### Tệp sửa theo lỗi

| Lỗi | Tệp |
|---|---|
| B4 Giờ Tuổi Trẻ +7 giờ | App: `RssXmlParser.kt` (hàm `parseDateMs`, mẫu `MM/dd/yyyy h:mm:ss a` theo `Asia/Ho_Chi_Minh`, mẫu RFC 822 dùng `yy`). Máy chủ: `wave-api/src/news.ts` (`parseFeedDateMs`). |
| B5 Ký tự HTML Thanh Niên | App: `RssXmlParser.kt` (`decodeEntities`, `withDecodedText`), `WaveNewsRepository.kt`, `WaveNewsStore.kt`. Máy chủ: `wave-api/src/news.ts` (`decodeHtmlEntities`). |
| B8 Thông báo offline của Whisper (TC-26) | `WaveWhisperClient.kt` (`whisperErrorMessageRes`), `MoviePlayerScreen.kt`, `PlayerViewModel.kt` |
| TC-03 Nhạc trực tuyến khi offline | `MeloModel.kt` (danh sách phát, trang album/nghệ sĩ YouTube Music, tìm kiếm), 7 tệp `wave_strings.xml` |
| B7 Câu bịa của Whisper (tuỳ chọn) | `WaveWhisperModels.kt` (`dropHallucinations`), `WaveWhisperClient.kt`; `wave-api/src/whisper.ts` |
| B1 Thời lượng Big Buck Bunny (tuỳ chọn) | `WaveMovieRepository.kt`; `wave-api/src/movies.ts` |
| Kiểm thử | `WaveNewsTest.kt` (+4 ca), `WaveCustomNewsAndWhisperTest.kt` (+2), `WaveMovieStoreTest.kt` (+1), `wave-api/src/waveApi.test.ts` (+2 ca, thêm kiểm tra vào 2 ca cũ) |

**Nguyên nhân lỗi giờ:** RSS Tuổi Trẻ ghi `<pubDate>12/11/2026 6:57:00 PM</pubDate>` (tháng/ngày/năm, không có múi giờ; mục Giải trí còn dùng ký tự `U+202F` trước "PM"). Trên Cloudflare Worker (múi giờ UTC), `Date.parse` hiểu đó là 18:57 UTC, tức 01:57 giờ Việt Nam: lệch +7 giờ. Trong app, đường đọc RSS trực tiếp không có mẫu ngày này nên dùng giờ tải về (đúng như quan sát ở TC-09). **Nguyên nhân lỗi ký tự:** Thanh Niên để `&aacute;`, `&ocirc;`… bên trong CDATA; `wave-api` chỉ giải mã `&amp;`, `&lt;`, `&gt;`, `&quot;`, `&#39;`, `&nbsp;` và mã số, nên các ký tự có tên đi thẳng tới app.

### Kiểm thử tự động

| Bộ | Kết quả | Ghi chú |
|---|---|---|
| `:app:testDebugUnitTest` | **508/508 đạt**, 0 lỗi, 0 bỏ qua, 85 lớp, 1,986 s (Gradle 54 s) | 501 cũ + 7 mới. Lần chạy đầu (trước commit `c8cc3fa`) 507/507. |
| `wave-api` `npm test` | **17/17 đạt** (8 nhóm), 393 ms | 15 cũ + 2 mới |
| `wave-api` `tsc --noEmit` | không lỗi | |
| `:app:lintDebug` | **0 lỗi**, 665 cảnh báo, 14 gợi ý | Bằng số trước khi sửa |
| `:app:assembleDebug` | thành công | APK 124 MB |

Nhật ký: `report/kiem_thu/v120_fix/logs/`.

### Hai đường lấy tin và chuyện deploy

App lấy tin qua `wave-api` trước, chỉ đọc RSS trực tiếp khi máy chủ lỗi. Máy chủ đang chạy (`wave-api.truongminhkhue301.workers.dev`) vẫn là mã cũ, nên mình kiểm tra ba cách:

1. **Bản thường** (`com.tmk301.wave`, máy chủ đã deploy, mã cũ).
2. **Bản thử song song** `com.tmk301.wave.localapi`, build bằng `-PWAVE_API_BASE_URL=http://localhost:8787`, trỏ tới mã `wave-api` **của nhánh này chạy trên máy tính** (một tệp Node nhỏ gọi `handleRequest` của `src/index.ts`, nối vào máy ảo bằng `adb reverse tcp:8787 tcp:8787`). Không cần tài khoản Cloudflare; `wrangler dev` thì không chạy được vì ràng buộc `AI` đòi đăng nhập (`logs/wrangler_dev.log`), nên mình không dùng.
3. Đường đọc RSS trực tiếp: kiểm bằng kiểm thử đơn vị (`WaveNewsTest`), không build lại bản TC-09.

Gọi thẳng API lúc 21:36: máy chủ đã deploy trả bài Tuổi Trẻ 19:29 thành **02:29**, 10/10 bài Thanh Niên còn `&agrave;`, `&aacute;`; Big Buck Bunny `durationSec: 480`. Mã của nhánh này chạy trên máy trả **19:29**, 0/10 bài còn ký tự HTML.

### Ca kiểm thử chạy lại (Pixel 8, API 37)

| TC / lỗi | Kết quả | Chi tiết |
|---|---|---|
| TC-26 (phần offline) | **Đạt** | Chế độ máy bay, mở "Sintel" (đã tải, chưa có phụ đề đoạn sau): 8 s sau hiện **"Cần kết nối mạng để sử dụng Whisper AI."** (21:50:47). Đoạn đã có phụ đề vẫn hiện song ngữ khi offline. Ảnh `TC-26_offline_thong_bao_moi.png`, `TC-26_offline_phu_de_da_luu.png`. |
| TC-03 | **Đạt** | Máy bay bật: `bai_thu_offline.wav` phát được (`PLAYING`). "20 video thịnh hành tại Việt Nam" hiện **"Cần kết nối mạng để phát nhạc trực tuyến."**; tìm "son tung mtp" cũng hiện câu này. Ảnh `TC-03a/b/c_*_sau_sua.png`. |
| TC-05 | **Đạt** | Tắt app, máy bay bật, mở lại: "Đang offline", "Cập nhật lúc 21:50", tin lưu đệm. Ảnh `TC-05_offline_tin_tuc_sau_sua.png`. |
| TC-20 | **Đạt** | Kéo làm mới lúc 21:52:52, `lastUpdatedMs` của bộ đệm tin đổi thành 21:52:52. Ảnh `TC-20_keo_lam_moi_sau_sua.png`. |
| B5 Ký tự HTML Thanh Niên | **Đã sửa, thấy ngay trên bản thường** | App tự giải mã nên không cần deploy: tiêu đề, mô tả Thanh Niên không còn `&…;`, kể cả 12 bài cũ trong bộ đệm (sau commit `c8cc3fa`). Ảnh `TC-20_thanh_nien_ky_tu_qua_may_chu_cu.png`, `TC-20_thanh_nien_tin_cu_da_giai_ma.png`. |
| B4 Giờ Tuổi Trẻ | **Đã sửa trong mã; bản thường còn lệch tới khi deploy `wave-api`** | Bản thường (21:53): Tuổi Trẻ vẫn hiện **04:37, 04:22, 04:17** (RSS ghi 9:37, 9:22, 9:17 PM): dữ liệu sai từ máy chủ cũ, app không sửa lại được. Bản `localapi` (21:56): **21:37, 21:22, 21:17, 21:15**, khớp RSS và đồng hồ máy. Ảnh `TC-20_tuoi_tre_gio_qua_may_chu_cu.png`, `TC-20_tuoi_tre_gio_dung_wave_api_cuc_bo.png`. |
| B1 Big Buck Bunny | **Đã sửa, thấy trên bản thường sau khi làm mới** | Bản thường: trước khi kéo làm mới vẫn 08:00 (danh mục lưu đệm 6 giờ), kéo làm mới tab Phim thì hiện **09:56**. Bản `localapi`: 09:56. Ảnh `B1_bbb_ban_thuong_sau_sua.png`, `B1_bbb_09_56_wave_api_cuc_bo.png`. |
| B7 Câu bịa Whisper | **Chỉ kiểm bằng kiểm thử đơn vị** | Không chạy lại TC-27 trên máy ảo: bài "When She Loved Me" đã có lời bịa trong bộ đệm lời chung của máy chủ, app sẽ lấy lại bản đó. Bộ lọc mới chỉ áp cho lần tạo lời mới. |

**Quan sát thêm (chưa sửa):** lần đầu bật chế độ máy bay ngay sau khi cài bản mới (21:47:45), app không nhận ra mất mạng trong hơn 1 phút (không có banner "Đang offline", phụ đề vẫn báo lỗi chung vì `NetworkMonitor.online` còn `true`). Sau khi mở lại app, và ở các lần bật/tắt máy bay sau, app nhận ra trong vài giây. Chưa tìm được nguyên nhân; ghi lại để kiểm tra trên máy thật.

### Còn lại, chưa sửa

- B2 bảng tuỳ chọn không đóng sau "Thêm vào hàng đợi", B3 giới hạn tần suất theo từng isolate, B6 lấy nhầm lời khi bài thiếu tên nghệ sĩ.
- TC-26: một số đoạn thiếu câu tiếng Việt ở chế độ Song ngữ.
- Muốn bản thường hiện đúng giờ Tuổi Trẻ cần **deploy `wave-api`** từ nhánh này (`npm run deploy` trong `wave/wave-api`, cần tài khoản Cloudflare của nhóm). Mình không deploy.

### Trạng thái máy ảo sau khi chạy

- Chế độ máy bay: **tắt**. Bản `com.tmk301.wave` là bản debug của nhánh `fix/v1.2.0-bugs` (commit `c8cc3fa`). Đã gỡ `com.tmk301.wave.localapi` và bỏ `adb reverse`.
