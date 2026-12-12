# Kết quả chạy 25 ca kiểm thử thủ công (TC-01 … TC-25) và NFR-01

- **Ngày chạy:** 11/12/2026, từ 17:00 đến 17:50 (giờ Việt Nam)
- **Người chạy:** Claude chạy trên máy tính của nhóm, điều khiển máy ảo qua `adb` (uiautomator, input, screencap)
- **Bản app:** `com.tmk301.wave` v1.1.1 (versionCode 3), bản **debug** (`wave/app/build/outputs/apk/debug/app-debug.apk`, build lúc 13:08 ngày 11/12, sau đó mã nguồn không đổi)
- **Máy chủ:** `https://wave-api.truongminhkhue301.workers.dev`

## Thiết bị

| Thiết bị | Loại | Android (API) | Màn hình | Ghi chú |
|---|---|---|---|---|
| Pixel 8 (AVD, `sdk_gphone16k_x86_64`) | Máy ảo | 17 (API 37) | 1080×2400, 420 dpi (~6,2") | Google Play image, giao diện tối, ngôn ngữ app: Tiếng Việt. Chạy 25 ca. |
| Samsung Galaxy S25+ | Máy thật | 17 | 6,7" | Nhóm tự chạy phần rút tai nghe của TC-14 và TC-25 |

Lệnh lấy thông tin: `adb shell getprop ro.product.model | ro.build.version.release | ro.build.version.sdk`, `adb shell wm size`, `adb shell wm density`.

Trước khi chạy, app được gỡ và cài lại (TC-01), nên dữ liệu cũ trên máy ảo đã bị xoá.

## Bảng kết quả

| TC | Kết quả | Quan sát ngắn | Ảnh |
|---|---|---|---|
| TC-01 | Đạt | Cài mới rồi mở app: hiện hộp chọn chia sẻ thống kê (Firebase), rồi màn "Chào mừng đến Wave" (chọn giao diện, xem hướng dẫn). Bấm "Không phải bây giờ" và "Bỏ qua hướng dẫn" là vào thẳng Trang chủ. Không có bước đăng nhập. | TC-01a_consent, TC-01b_welcome, TC-01 |
| TC-02 | Đạt | Phát "All I Want for Christmas Is You" rồi chuyển lần lượt Trang chủ, Nhạc, Phim, Tin tức, Cá nhân. Ở cả 5 tab mini player đều hiện; bấm Tạm dừng thì trạng thái MediaSession về PAUSED, bấm lại thì về PLAYING. | TC-02_nhac, TC-02_home/music/movie/news/me |
| TC-03 | Không đạt (một phần) | Bật chế độ máy bay. Tệp `bai_thu_offline.mp3` trên máy phát bình thường. Bài trực tuyến đã nghe hết trước đó vẫn phát vì còn trong bộ đệm. Danh sách phát trực tuyến chưa có trong bộ đệm báo "Không thể đọc danh sách phát YouTube Music này", tìm nhạc báo "Không có kết quả". App không lỗi, nhưng không có câu nào nói rõ là **cần kết nối mạng** như kết quả mong đợi. | TC-03a_nhac_tren_may, TC-03b_bai_truc_tuyen, TC-03c_tim_nhac_offline |
| TC-04 | Đạt | Phim "Coffee Run" đã tải về phát bình thường khi bật chế độ máy bay; trình phát có nhãn "Offline". | TC-04_phim_da_tai_offline |
| TC-05 | Đạt | (a) Tắt app, bật chế độ máy bay, mở lại app: tab Tin tức hiện tin đã lưu đệm, banner "Đang offline" và "Cập nhật lúc 17:12". (b) Đang mở app thì bật chế độ máy bay: banner "Đang offline" và "Cập nhật lúc …" hiện ngay ở tab Phim và tab Tin tức. Lỗi banner ghi trong bảng "Ca kiểm thử không đạt" của bản nháp chương 7 **không tái hiện** ở lần chạy này. | TC-05a_mo_app_khi_offline, TC-05b_mat_mang_khi_dang_mo |
| TC-06 | Đạt | Lưu 2 bài Tuổi Trẻ khi có mạng. Tắt app, bật chế độ máy bay, mở Tin tức > "Đã lưu": thấy 2 bài, mở ra đọc được đầy đủ. | TC-06a_da_luu, TC-06b_doc_offline |
| TC-07 | Đạt | Offline: bài đã có tóm tắt AI từ trước vẫn hiện "Tóm tắt nhanh – Tạo bởi AI"; bài chưa từng mở hiện "Tóm tắt nhanh (offline)" với 2 ý trích từ phần mô tả. | TC-07a_bai_co_tom_tat_offline, TC-07b_bai_moi_offline |
| TC-08 | Đạt | Xem "Big Buck Bunny" trực tuyến khoảng 30 giây rồi bật chế độ máy bay. Phim chạy tiếp bằng phần đã đệm khoảng 2 phút, đến 03:39 thì hiện "Phát video bị gián đoạn. Kiểm tra kết nối mạng hoặc xem bản đã tải về." kèm nút "Thử lại". Quay lại trang chi tiết: nút "Tiếp tục từ 03:39", nghĩa là vị trí đã được lưu. | TC-08a, TC-08b_gian_doan, TC-08c_vi_tri |
| TC-09 | Chưa chạy | Đã thử build bản riêng `-PmeloTestApplicationId=com.tmk301.wave.tc09 -PWAVE_API_BASE_URL=https://khong-ton-tai.invalid` để không đụng bản đang cài, nhưng Gradle trên máy báo `java.io.IOException: Unable to establish loopback connection` (3 lần). Cần build trong Android Studio rồi chạy lại. | – |
| TC-10 | Đạt (có ghi chú) | Gửi 25 yêu cầu POST `/api/ai/summarize` liên tiếp bằng PowerShell: yêu cầu 1–18 trả 200, 19–20 trả 502 (lỗi phía AI), 21–25 trả **429** "Rate limit exceeded" (retryAfterSec 15–16). Trong app, khi máy chủ không tóm tắt được, bài báo hiện "Tóm tắt nhanh (offline)" (tóm tắt trích câu). Ghi chú: hai lần gửi sau (30 và 40 yêu cầu tuần tự, 26 yêu cầu song song) **không** nhận 429 dù quá 20 yêu cầu, chỉ có nhiều 502. Bộ giới hạn chưa ổn định, cần xem lại. | TC-10_app_khi_bi_gioi_han |
| TC-11 | Chưa chạy | Thử lần 2 (18:00) với bài "Hát cho một người nằm xuống" (Trịnh Công Sơn) theo gợi ý của nhóm: ba bản tìm được trên YouTube Music, gồm bản Khánh Ly, đều phát bình thường trên máy ảo dùng mạng Việt Nam (MediaSession PLAYING, không lỗi). Bài không bị giới hạn vùng ở Việt Nam nên chưa kiểm tra được hành vi "bỏ qua kèm lý do". | TC-11_tim_va_phat, TC-11_phat_duoc |
| TC-12 | Đạt | Tắt "Tóm tắt tin bằng AI" trong Cá nhân rồi mở một bài VnExpress chưa đọc: không có khối tóm tắt nào. Chưa bắt gói tin để chứng minh "không có yêu cầu mạng", mới quan sát giao diện. Bấm "Xoá lịch sử nghe, xem, đọc", hộp xác nhận "Xoá toàn bộ lịch sử trên máy?" hiện ra, bấm "Xoá lịch sử": Trang chủ mất mục "Tiếp tục xem" và "Vừa nghe gần đây", "Dành cho bạn" chuyển sang "Gợi ý từ Wave". Đã bật lại AI sau khi thử. | TC-12a … TC-12f |
| TC-13 | Đạt | `pm revoke … READ_MEDIA_AUDIO`, mở lại app, vào Nhạc > Thư viện > Tệp trên máy: app không lỗi, hiện thẻ "Quyền truy cập nhạc trên điện thoại này" có nút "Cho phép". Tab Phim, Tin tức vẫn dùng được. Đã cấp lại quyền. Ghi chú: cấp quyền từ ngoài app (cài đặt hệ thống) thì danh sách "Tệp trên máy" chỉ cập nhật sau khi mở lại app. | TC-13_the_xin_quyen |
| TC-14 | Đạt | Máy ảo: giả lập cuộc gọi đến bằng `adb emu gsm call 0901234567` khi đang phát nhạc, nhạc chuyển PLAYING → PAUSED; kết thúc cuộc gọi thì phát lại. Phần rút tai nghe do nhóm thử trên Samsung Galaxy S25+ (Android 17): đạt. | TC-14a_cuoc_goi_den, TC-14b_sau_cuoc_goi |
| TC-15 | Đạt (có ghi chú) | Lấp bộ nhớ chỉ còn khoảng 25 MB rồi tải "Tears of Steel" (73 MB): app không treo, không thoát (PID giữ nguyên). WorkManager trả `RETRY` nhiều lần và thử lại theo thời gian chờ tăng dần. Giao diện đứng ở "Đang tải 0%", không chuyển sang "Đang chờ" và không báo hết bộ nhớ. Đã huỷ tải và xoá tệp lấp bộ nhớ. | TC-15_bo_nho_day |
| TC-16 | Đạt | Tìm "hoat hinh" (adb không gõ được dấu tiếng Việt): kết quả chia nhóm Phim (9), Nhạc (15), Tin tức (8). Mỗi kết quả có nhãn "Khớp: Hoạt hình" hoặc "Khớp: Tìm kiếm nhạc". | TC-16 |
| TC-17 | Đạt | Xem "Big Buck Bunny", tua tới gần 02:00, thoát ra: trang chi tiết hiện "Tiếp tục từ 02:00". Buộc dừng app rồi mở lại: phim mở tiếp từ khoảng 02:00 (thẻ "Tiếp tục xem"). | TC-17a_dang_xem, TC-17b_tiep_tuc, TC-17c_mo_lai |
| TC-18 | Đạt | Tải "Sintel" (74 MB), bấm "Huỷ tải" khi tiến độ khoảng 30–50%: nút trở về "Tải xem offline", phần tải dở bị xoá (thư mục `movie-files` không còn tệp Sintel). Tải lại: tiến độ tăng đều 0% → 97% → "Đã tải (73.8 MB)". Bộ lọc "Đã tải về" hiện Sintel và Coffee Run, cả hai có nhãn "Offline". | TC-18a … TC-18d |
| TC-19 | Đạt | Mở bài khi có mạng, AI bật: hiện "Tóm tắt nhanh – Tạo bởi AI" với 2–3 ý. Thời gian từ lúc chạm tới lúc thấy nhãn "Tạo bởi AI": 2,18 giây và 2,20 giây (đã gồm độ trễ của uiautomator). | TC-19_tom_tat_ai, TC-19b |
| TC-20 | Đạt | Kéo xuống ở tab Tin tức lúc 17:23. Bật chế độ máy bay để xem banner: "Cập nhật lúc" đổi từ 17:12 sang 17:23. | TC-20a_keo_lam_moi, TC-20b_gio_cap_nhat |
| TC-21 | Đạt (có ghi chú) | Thêm "Có Chắc Yêu Là Đây" và "Nơi Này Có Anh" vào hàng đợi: cả hai nằm ở mục "Tiếp theo trong hàng đợi", ngay sau bài đang phát. Bật/tắt trộn bài thì thứ tự phần "Tự động phát" đổi. Bật "Lặp một bài" rồi tua tới cuối: bài phát lại từ 00:00. Ghi chú: bảng tuỳ chọn bài hát không tự đóng sau khi chọn "Thêm vào hàng đợi", người dùng dễ bấm hai lần và thêm trùng bài. | TC-21a_hang_doi, TC-21b_tron_bai, TC-21c_lap_mot |
| TC-22 | Đạt | Trang "Big Buck Bunny": mô tả, năm 2008, thời lượng, giấy phép CC BY 3.0, dòng nguồn "Blender Foundation · peach.blender.org · Metadata by TMDB", danh sách "Phim tương tự" (Sintel, Elephants Dream, Coffee Run). Ghi chú: trang chi tiết ghi 08:00 nhưng video thực tế dài 09:57. | TC-22a, TC-22b |
| TC-23 | Đạt | Có mạng: chạm "Đọc bài gốc" thì mở Chrome (máy ảo đang ở màn hình chào lần đầu của Chrome, chưa đồng ý điều khoản nên chưa thấy trang báo). Offline: hiện thông báo "Cần kết nối mạng để mở trang báo gốc.", app không lỗi. | TC-23a_online, TC-23b_offline |
| TC-24 | Đạt (có ghi chú) | Sau khi tải 2 phim và lưu 2 bài, Cá nhân hiện "2 phim · 2 bài đã lưu · 109.4 MB". Trang chi tiết: Coffee Run 16.7 MB, Sintel 73.8 MB (khớp kích thước tệp 17.475.695 B và 77.410.288 B), cộng 18.9 MB bộ đệm nhạc. Xoá phim: tổng giảm còn "0 phim · 2 bài đã lưu · 18.9 MB", bộ lọc "Đã tải về" trống. Ghi chú: phim chỉ xoá được từng phim (không có nút xoá cả nhóm như với bài báo) và xoá không hỏi xác nhận. | TC-24a … TC-24c |
| TC-25 | Đạt | Nhóm thử với tài khoản YouTube Music trên Samsung Galaxy S25+ (Android 17). Claude không nhập thông tin đăng nhập nào. | – |

**Tổng hợp (cập nhật 18:00):** Đạt 23 ca (TC-01, 02, 04–08, 10, 12–25; trong đó TC-10, 15, 21, 24 có ghi chú), Không đạt 1 ca (TC-03), Chưa chạy 2 ca (TC-09, TC-11).

Kịch bản offline của NFR-04 (TC-03 đến TC-07): 4/5 đạt (TC-03 không đạt vì thiếu thông báo cần mạng).

## NFR-01: thời gian khởi động lạnh

Lệnh: `adb shell am force-stop com.tmk301.wave` rồi `adb shell am start -W -n com.tmk301.wave/in.melo.LauncherMint`, lặp 5 lần (LaunchState: COLD).

| Lần | 1 | 2 | 3 | 4 | 5 | Trung bình |
|---|---|---|---|---|---|---|
| TotalTime (ms) | 3484 | 3774 | 3459 | 3370 | 3435 | **3504** |

Kết quả: **3,5 giây, chưa đạt** mục tiêu dưới 2 giây. Đây là bản **debug** (không R8/không baseline profile) chạy trên **máy ảo x86_64**, nên chậm hơn bản release trên máy thật. Cần đo lại bằng bản release trên máy thật trước khi kết luận.

## NFR-05: không lộ khoá, chỉ dùng HTTPS

Giải nén `app-debug.apk`, tìm chuỗi dạng khoá (`AIza…`, `sk-…`) trong 26 tệp `classes*.dex`. Không có khoá Gemini. Chỉ thấy các khoá công khai của ứng dụng khách YouTube, nằm trong `in/melo/data/youtube/YouTubeClientKeys.kt` (kế thừa Melo). Manifest có `usesCleartextTraffic=false` và `networkSecurityConfig`. Kết quả: **Đạt**.

## Lỗi khác phát hiện khi chạy (không thuộc ca nào)

1. **Giờ đăng bài Tuổi Trẻ lệch +7 giờ.** RSS Tuổi Trẻ ghi `pubDate` dạng "12/11/2026 4:26:00 PM" theo giờ Việt Nam, không có múi giờ. App hiện 23:26 khi giờ máy là 17:23. Bài VnExpress hiện đúng giờ (16:40). Nghi `RssXmlParser` coi giờ này là UTC.
2. Bộ giới hạn tần suất của `wave-api` không ổn định (xem TC-10).
3. Bảng tuỳ chọn bài hát không đóng sau khi chọn thao tác (xem TC-21).
4. Thời lượng phim trong danh mục khác thời lượng video thật (xem TC-22).

## Ca chưa chạy và lý do

- **TC-09:** Gradle trên máy không build được (lỗi loopback). Cách chạy: build trong Android Studio với `-PWAVE_API_BASE_URL=https://khong-ton-tai.invalid -PmeloTestApplicationId=com.tmk301.wave.tc09`, cài bản này song song bản chính, mở Tin tức và Phim.
- **TC-11:** bài "Hát cho một người nằm xuống" vẫn phát được ở Việt Nam; cần một bài thật sự bị chặn ở Việt Nam, hoặc dùng VPN sang nước khác.

## Trạng thái máy ảo sau khi chạy

- Đã tắt chế độ máy bay, đặt tốc độ mạng về `full`.
- Đã cấp lại quyền `READ_MEDIA_AUDIO`; công tắc "Tóm tắt tin bằng AI" đang bật.
- Đã xoá tệp lấp bộ nhớ `/sdcard/Download/lap_day.bin` (bộ nhớ trống lại 7,5 GB), xoá các phim đã tải thử và tệp `bai_thu_offline.mp3`.
- Còn lại: 2 bài báo đã lưu, ngôn ngữ app đặt là Tiếng Việt, lịch sử đã xoá trong TC-12. Chrome dừng ở màn hình chào lần đầu.
- Bản APK gốc được sao lưu thêm ở thư mục tạm của phiên chạy; tệp trong `wave/app/build/outputs/apk/debug/` không đổi vì các lần build TC-09 đều lỗi trước khi tạo APK.
