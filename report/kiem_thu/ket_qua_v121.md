# Kết quả kiểm thử Wave v1.2.1 (chạy lại các ca liên quan)

- **Ngày chạy:** 12/12/2026, từ 13:37 đến 14:23 (giờ Việt Nam)
- **Người chạy:** Claude, trên máy tính của nhóm, điều khiển máy ảo qua `adb` (`uiautomator dump`, `input`, `screencap`)
- **Bản cài:** debug, commit `be88742`, `versionName 1.2.1`, `versionCode 5`, build lúc 13:37 bằng `:app:assembleDebug`. Không sửa mã nguồn.
- **Thiết bị:** máy ảo Pixel 8 (AVD `Pixel_8`), Android 17 (API 37), 1080×2400, múi giờ `Asia/Bangkok` (UTC+7). Không chạy trên máy thật.
- **Máy chủ:** `https://wave-api.truongminhkhue301.workers.dev`
- **Cách cài:** cài đè lên bản v1.2.0 đang có (`adb install -r`), **không** gỡ app như lần chạy v1.2.0, nên dữ liệu cũ của app được giữ.
- Ảnh: `report/kiem_thu/v121/`. Nhật ký thô: `report/kiem_thu/v121/logs/`.

## Tổng hợp

| Ca | Kết quả | Tóm tắt |
|---|---|---|
| TC-03 | **Đạt một phần** | Mở app khi đã mất mạng: đúng hết. Mất mạng khi app đang mở: 3/5 lần báo sai câu "The search was interrupted." |
| TC-26 | **Đạt một phần** | Song ngữ: 13/13 đoạn có lời thoại đều có tiếng Việt. Mất mạng khi app đang mở: 5/6 lần báo lỗi chung thay vì báo cần mạng. |
| TC-27 | **Đạt một phần** | Bản không lời: 2/3 bản vẫn có lời bịa. Bài có lời tạo mới: cuối bài không còn câu chào bịa. |
| Giờ Tuổi Trẻ | **Đạt** | 3/3 bài khớp tuoitre.vn. |
| Ký tự HTML Thanh Niên | **Đạt** | 0/26 bài còn ký tự HTML. |
| Thời lượng Big Buck Bunny | **Đạt** | 09:56. |
| Tên phim Charge | **Lỗi mới thấy** | Hiện tên Nhật "野村万作「最後の狐に挑む」". |

## TC-03: Nhạc khi mất mạng

**Kịch bản A: bật máy bay, rồi mở app (13:53–13:57)**

1. Nhạc › Thư viện › Tệp trên máy › `bai_thu_offline`: phát được (`PLAYING`). Ảnh `TC-03_a_nhac_tren_may_offline.png`.
2. Mở danh sách phát YouTube Music "Tollywood Hitlist": báo "Cần kết nối mạng để phát nhạc trực tuyến.". Ảnh `TC-03_b_danh_sach_phat_offline.png`. Lần trước dùng "20 video thịnh hành tại Việt Nam", hôm nay không tìm thấy mục này trên tab Nhạc nên thay bằng danh sách khác.
3. Tìm "son tung mtp": báo "Cần kết nối mạng để phát nhạc trực tuyến.". Ảnh `TC-03_c_tim_nhac_offline.png`.

**Kịch bản B: app đang mở thì bật máy bay, rồi tìm "son tung mtp" (5 lần)**

| Lần | Banner "Đang offline" | Câu báo |
|---|---|---|
| 1 | Không | "The search was interrupted." |
| 2 | Không | "The search was interrupted." |
| 3 | Có | "Cần kết nối mạng để phát nhạc trực tuyến." |
| 4 | Có | "Cần kết nối mạng để phát nhạc trực tuyến." |
| 5 | Không | "The search was interrupted." |

Ảnh `TC-03_d_khong_nhan_ra_mat_mang.png`, `logs/TC-03_lan_1.png` đến `TC-03_lan_5.png`. Câu tiếng Anh này viết cứng trong `MeloModel.kt` dòng 2740, chưa được dịch.

**Kết quả: Đạt một phần.**

## TC-26: Phụ đề Whisper

1. Chọn "Song ngữ (Việt + Gốc)". Ảnh `TC-26_00_cai_dat_song_ngu.png`.
2. "Tears of Steel", có mạng, chạm "Xem ngay" lúc 13:44:29: phụ đề đầu tiên hiện sau khoảng **12 giây** (đọc màn hình mỗi 2–3 giây; v1.2.0 là 18 giây). Câu đầu hiện đủ hai dòng Việt và Anh. Ảnh `TC-26_01_tears_of_steel_co_mang.png` chụp ngay sau đó nên **không** còn câu phụ đề trên hình.
3. Phụ đề đã lưu (`logs/TC-26_subtitle_store.json`): "Tears of Steel" 7 đoạn, 21 câu; "Sintel" 6 đoạn có lời, 13 câu (thêm 1 đoạn không có lời). **Không câu nào thiếu tiếng Việt.** Lỗi thiếu tiếng Việt ở v1.2.0 không tái hiện; chưa khẳng định được là đã hết hẳn, vì lỗi có thể chỉ xảy ra từng lúc và lần này tôi không đối chiếu mã phần dịch.
4. Xem lại khi offline: phụ đề Sintel đã lưu hiện đúng, đủ hai thứ tiếng. Ảnh `TC-26_04_phu_de_da_luu_offline.png`.
5. Phim đã tải nhưng chưa có phụ đề (Sintel), **app đang mở thì bật máy bay**, 6 lần bật: 5 lần báo "Không thể nhận diện âm thanh lúc này. Vui lòng thử lại sau.", 1 lần báo đúng "Cần kết nối mạng để sử dụng Whisper AI.". Nhật ký `logs/TC-26_lap_lai_offline.txt` (dòng 0 là mở lại phim trong cùng lần bật đầu tiên). Ảnh `TC-26_02a_offline_loi_chung.png` (sai), `TC-26_02_phim_moi_offline.png` (đúng).
6. Tắt hẳn app rồi mở lại khi đang ở chế độ máy bay: báo đúng câu cần mạng. Ảnh `TC-26_03_offline_sau_khi_mo_lai_app.png`.

**Kết quả: Đạt một phần.**

### Nguyên nhân chung của TC-03 và TC-26 (đọc mã, chưa sửa để kiểm chứng)

Trong 8/11 lần bật máy bay khi app đang mở, app báo như thể vẫn còn mạng; ở 3 lần hỏng của TC-03 tab Nhạc không hiện "Đang offline", và tab Tin tức cũng không hiện ở lần hỏng cuối của TC-26. Câu báo mới chỉ dùng khi `NetworkMonitor.online` là `false`. Khả năng cao lỗi nằm ở `NetworkMonitor.kt`, hàm `onLost`: hàm này hỏi lại `manager.activeNetwork` ngay trong callback, lúc hệ thống có thể chưa cập nhật xong. Nhật ký v1.2.0 đã ghi hiện tượng này một lần (21:47:45, ngày 11/12). Chưa thử trên máy thật.

## TC-27: Lời bài hát Whisper

| Bài | Cách tạo | Thời gian | Kết quả |
|---|---|---|---|
| "Steady as the Beating Drum" (Disney Peaceful Piano), không lời | Tự tạo | khoảng 30 giây | **Không đạt:** "Music" 5 dòng, "Thank you." 7 dòng |
| "Calm Wind" (Peder B. Helland), không lời | Tự tạo | khoảng 50 giây | **Không đạt:** "This video is brought to you by Satsang DVD." và nhiều dòng "Thank you." |
| "Dreaming" (Peder B. Helland), không lời | Tự tạo, rồi tạo tay | tạo tay 32 giây | **Đạt:** tạo tay báo "Không phát hiện giọng hát hoặc lời thoại rõ ràng trong bản này."; tự tạo chỉ hiện hộp hỏi tìm lời, không có câu báo |
| "Như Một Người Rưng (Orinn Remix)", có lời | Tự tạo | khoảng 50 giây | Lời tiếng Việt có dấu, đồng bộ, **cuối bài không có câu chào bịa**. Giữa bài (01:31–02:03) có vài dòng rác tiếng Anh ("I", "a"…); dòng cuối ở 02:58 trong khi bài dài khoảng 4:22, chưa rõ vì sao |
| "Như Một Người Rưng" (bản gốc) | Lấy từ bộ đệm chung | – | **Vẫn có câu bịa** "Hẹn gặp lại các bạn trong những video tiếp theo." và "Hãy subscribe cho kênh…", vì lời này tạo ngày 11/12 trước khi có bộ lọc |

- **Vì sao bộ lọc chưa chặn hết** (`WaveWhisperModels.kt`, `dropHallucinations`): các câu đệm như "Thank you." chỉ bị bỏ khi **cả bài** chỉ có câu đệm. Chỉ cần một dòng lạ như "Music" là giữ lại tất cả.
- **Lời bịa được lưu lâu dài:** app gửi lời lên kho lời chung của `wave-api`; kho không ghi đè bản đã có nên người dùng khác cũng nhận lời này.
- "When She Loved Me" (bài thử ở v1.2.0) không chạy lại. Giới hạn 24 yêu cầu Whisper mỗi phút không thử.

Ảnh `TC-27_01` đến `TC-27_06`; nhật ký `logs/TC-27_ban_khong_loi.txt`, `logs/TC-27_bai_co_loi.txt`.

**Kết quả: Đạt một phần.**

## Kiểm tra thêm

**(a) Giờ Tuổi Trẻ: Đạt.** Lọc Tuổi Trẻ lúc 13:41, so với `article:published_time` trên trang bài:

| Bài | App | tuoitre.vn |
|---|---|---|
| Khu vực biển quy hoạch làm du lịch… có thể được đấu giá từ 1-7-2027 | 12:39 | 12:39 (+07:00) |
| Phó Thủ tướng Phạm Gia Túc dự khởi công Khu công nghiệp Minh Hưng | 12:25 | 12:25 (+07:00) |
| Giá cả đầu ngày: Gừng bán chậm, xoài cát Hòa Lộc được giá | 12:19 | 12:19 (+07:00) |

Ảnh `TuoiTre_gio_app.png`.

**(b) Ký tự HTML: Đạt.** Trong bộ đệm tin của app, 0/26 bài Thanh Niên và 0/38 bài Tuổi Trẻ còn ký tự dạng `&…;`. Ảnh `ThanhNien_ky_tu.png`.

**(c) Phim.** Big Buck Bunny ghi **09:56** ở cả danh sách và trang chi tiết (ảnh `BBB_chi_tiet.png`). Phim **Charge** hiện tên "野村万作「最後の狐に挑む」" và poster của phim Nhật (ảnh `Charge_danh_sach.png`, `Charge_chi_tiet.png`). Danh mục gốc ghi đúng "Charge" nhưng `tmdbId` là `1061547`; máy chủ lấy tên và poster theo mã này, nên nhiều khả năng mã TMDB bị sai. Mô tả và thời lượng (04:16) vẫn đúng với danh mục gốc.

## Ghi chú môi trường

- Lúc đầu WiFi của máy ảo chưa được hệ thống xác thực có Internet, nên tải phim đứng ở 0%. Bật lại WiFi thì tải được. Đây là lỗi của máy ảo, không tính là lỗi app.
- Bộ ghi lỗi của máy ảo không có lần app bị văng nào trong lúc chạy.

## Sau khi chạy

- Đã tắt chế độ máy bay, trả ba cài đặt (ngôn ngữ, tự tạo lời, phụ đề) về như trước, xoá bản tải Sintel và `bai_thu_offline.wav`, tắt máy ảo.
- Còn lại trên máy ảo: app v1.2.1, lịch sử nghe/xem, phụ đề và lời đã tạo trong lúc thử.
- Kho lời chung của máy chủ có thêm 3 mục do lần thử này: `ytm:track:vhMMlMoEb00` và `ytm:track:gG7bCMABSFI` (lời bịa), `ytm:track:YMmsw-Rkhto`.
