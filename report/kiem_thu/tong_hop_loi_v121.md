# Tổng hợp lỗi Wave v1.2.1

- **Bản kiểm tra:** Wave v1.2.1 (commit `be88742`, versionCode 5), máy chủ `wave-api` đã deploy ngày 12/12/2026.
- **Nguồn:** kiểm thử lần 4 ngày 12/12/2026 trên máy ảo Pixel 8, Android 17 (`report/kiem_thu/ket_qua_v121.md`), các lần chạy trước (v1.1.1, v1.2.0, nhánh sửa lỗi) và đọc mã nguồn.
- **Kiểm thử tự động v1.2.1:** unit test app 509/509 đạt, `wave-api` 17/17 đạt, lint 0 lỗi (665 cảnh báo).
- Cột "Nghi nguyên nhân" dựa trên việc đọc mã. Các nguyên nhân này chưa được sửa thử để xác nhận.

## 1. Lỗi app còn tồn tại

| # | Lỗi | Ca / NFR | Nghi nguyên nhân | Tệp liên quan | Đề xuất sửa | Ưu tiên |
|---|---|---|---|---|---|---|
| 1 | Bật chế độ máy bay khi app đang mở thì 8/11 lần app vẫn coi như còn mạng: báo lỗi chung, có 4 lần không hiện banner "Đang offline". Tắt app rồi mở lại thì báo đúng. | TC-03, TC-26, NFR-04 | `onLost` hỏi lại `activeNetwork` ngay trong callback, lúc hệ thống chưa cập nhật xong | `NetworkMonitor.kt` | Coi `onLost` là mất mạng ngay; dùng `NetworkCallback` theo dõi `NET_CAPABILITY_INTERNET` / `VALIDATED` | Cao |
| 2 | Câu báo tiếng Anh viết cứng "The search was interrupted." (chưa dịch) | TC-03 | Chuỗi viết cứng trong code | `MeloModel.kt` (khoảng dòng 2740) | Chuyển vào `wave_strings.xml`; khi offline thì dùng câu "Cần kết nối mạng…" | Trung bình |
| 3 | Whisper bịa lời ở nhạc không lời: 2/3 bản ra "Music", "Thank you.", "This video is brought to you by…" | TC-27, FR-08 | Bộ lọc chỉ bỏ câu đệm khi **cả bài** toàn câu đệm; chỉ cần một dòng lạ là giữ lại tất cả | `WaveWhisperModels.kt` (`dropHallucinations`), `wave-api/src/whisper.ts` | Bỏ từng dòng câu đệm; nếu phần còn lại quá ít thì báo "Không phát hiện giọng hát" | Cao |
| 4 | Lời bịa cũ vẫn nằm trong kho lời dùng chung trên máy chủ, nên người dùng khác cũng nhận lời này (ví dụ "Như Một Người Rưng"). Lần thử 12/12 thêm 2 mục bịa: `ytm:track:vhMMlMoEb00`, `ytm:track:gG7bCMABSFI` | TC-27 | Kho không ghi đè bản đã có | SQLite Durable Object trong `wave-api` | Xoá các mục bịa; lọc lời trước khi lưu, hoặc cho phép ghi đè | Trung bình |
| 5 | Phim "Charge" hiện tiêu đề và ảnh bìa của một phim Nhật | – | Mã TMDB `1061547` trong danh mục có vẻ sai | Danh mục phim (`wave-api/src/movies.ts` và seed trong app) | Sửa `tmdbId` hoặc đặt `tmdbAttributed: false` | Trung bình |
| 6 | Chữ màu Teal `#14B8A6` trên nền sáng chỉ đạt tương phản 2,37:1 (WCAG yêu cầu từ 4,5:1) | Heuristic H8 | `tertiary` của giao diện sáng là Teal | `ui/theme/Theme.kt` | Chữ nhỏ dùng Navy `#0B3C5D` hoặc Ocean `#1565C0`; Teal chỉ dùng cho biểu tượng và nền | Trung bình |
| 7 | Ô tìm kiếm ghi "Tìm theo ý nghĩa…", trong khi thuật toán là khớp từ khoá có mở rộng đồng nghĩa | Heuristic H9, FR-17 | Chữ gợi ý không đúng với chức năng | `wave_search_semantic_hint` trong `values*/wave_strings.xml` (7 ngôn ngữ) | Đổi thành "Tìm trong Nhạc, Phim, Tin tức" | Thấp |
| 8 | Hết bộ nhớ khi tải phim: app không báo lỗi, tác vụ đứng ở "Đang tải 0%" và cứ thử lại | – | Mọi `IOException` đều được coi là lỗi mạng, chuyển về `QUEUED` và `Result.retry()` | `WaveMovieDownloadWorker.kt` | Kiểm tra `usableSpace` trước khi tải; nếu thiếu chỗ thì báo "Không đủ bộ nhớ" và dừng, không thử lại | Trung bình |
| 9 | Android 8.0 (API 26): tệp nhạc thêm vào khi app đang mở không hiện trong mục Files, phải mở lại app | NFR-07 | Chưa theo dõi thay đổi của MediaStore trên API 26 | Phần quét thư viện nhạc trên máy | Đăng ký `ContentObserver` cho MediaStore, hoặc quét lại khi quay về app | Thấp |
| 10 | Bảng tuỳ chọn bài hát không tự đóng sau khi chọn "Thêm vào hàng đợi", nên dễ thêm trùng bài | TC-21 | – | Bảng tuỳ chọn bài hát (kế thừa Melo) | Đóng bảng sau khi chọn và hiện thông báo ngắn | Thấp |
| 11 | Bài thiếu tên nghệ sĩ (hiện là "Bài hát") bị lấy nhầm lời của bài khác | TC-27 | Tìm lời chỉ theo tên bài | Phần tìm lời bài hát | Không tìm lời khi thiếu tên nghệ sĩ, hoặc so khớp thêm thời lượng | Thấp |

## 2. NFR chưa đạt hoặc đạt một phần

| NFR | Yêu cầu | Số đo hiện tại | Trạng thái | Việc cần làm | Tệp / nơi liên quan |
|---|---|---|---|---|---|
| NFR-02 | Chuyển tab dưới 0,3 giây, không giật | Khoảng 50% khung bị giật, 90% khung dưới 57–61 ms (máy ảo) | Chưa đạt | Giảm hoặc tắt hiệu ứng kính mờ nền khi chuyển tab; đo lại trên máy thật | Hiệu ứng nền kính mờ (kế thừa Melo) |
| NFR-03 | Phát nhạc dưới 1 giây sau khi chạm | Tệp trên máy 0,31 giây; YouTube Music khoảng 2,0 giây | Chưa đạt | Lấy sẵn luồng phát cho bài kế tiếp; đo lại trên máy thật | Phần lấy luồng YouTube Music |
| NFR-06 | Vùng chạm từ 48 dp | Nút "Cuộn tới gợi ý" 56×32 dp; 4 chip nguồn báo cao 44 dp | Chưa đạt | Tăng vùng chạm lên ít nhất 48 dp | Tab Nhạc, tab Tin tức |
| NFR-04 | Dùng được khi offline, có banner "Đang offline" | Mở app khi đã mất mạng: 5/5 đạt. Mất mạng khi app đang mở: 8/11 lần báo sai câu lỗi | Đạt một phần | Sửa lỗi số 1 và số 2 ở mục 1 | `NetworkMonitor.kt`, `MeloModel.kt` |
| NFR-08 | CI build, test, lint; không có lỗi lint | Lint 0 lỗi; CI có đủ các bước nhưng chưa xem được kết quả chạy | Đạt một phần | Chạy CI trên GitHub, lưu ảnh kết quả | `.github/workflows/build.yml` |
| NFR-11 | Giới hạn 20 yêu cầu tóm tắt mỗi phút cho mỗi IP | 25 yêu cầu: 20 mã 200, 5 mã 429; bộ đếm nằm riêng trong từng isolate | Đạt một phần | Chuyển bộ đếm sang Durable Object hoặc Cloudflare Rate Limiting | `wave-api/src/index.ts` |

**Đã đạt (5):** NFR-01 (bản release 1,318 giây trên máy ảo; nên bật R8 và đo trên máy thật), NFR-05, NFR-07, NFR-09, NFR-10.

## 3. Lỗi đã sửa và đã xác nhận trên v1.2.1

| Lỗi | Cách xác nhận | Kết quả |
|---|---|---|
| Giờ đăng bài Tuổi Trẻ lệch +7 giờ | Gọi `wave-api` và xem trên app, so với tuoitre.vn | 3/3 bài khớp (12:39, 12:25, 12:19) |
| Ký tự HTML trong bài Thanh Niên | Bộ đệm tin của app | 0/26 bài Thanh Niên và 0/38 bài Tuổi Trẻ còn ký tự `&…;` |
| Big Buck Bunny ghi 08:00 thay vì 09:56 | Máy chủ và trang chi tiết trên app | Máy chủ trả 596 giây; app hiện 09:56 |
| Câu chào bịa ở cuối bài có lời (Whisper) | Tạo lời mới cho "Như Một Người Rưng (Orinn Remix)" | Không còn câu chào cuối bài |
| Phụ đề Song ngữ thiếu câu tiếng Việt | "Tears of Steel", "Sintel" | 13/13 đoạn có lời thoại đều có câu tiếng Việt (không tái hiện) |
| Nhạc trực tuyến khi offline không báo cần mạng | Mở app khi đã bật chế độ máy bay | Báo "Cần kết nối mạng để phát nhạc trực tuyến." (chỉ đúng khi mở app lúc đã mất mạng, xem lỗi số 1) |
