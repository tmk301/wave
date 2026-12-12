# HỒ SƠ THỬ NGHIỆM KHẢ DỤNG (USABILITY TESTING) – ỨNG DỤNG WAVE (v1.2.0 + hotfix)

> **Lưu ý sử dụng tài liệu:** Đây là **dữ liệu mô phỏng (giả định)** được xây dựng dựa trên đặc tả hệ thống Wave v1.2.0 (tích hợp nhánh `fix/v1.2.0-bugs`), bám sát 3 Persona (Bảng 3.1), 6 nhiệm vụ kịch bản (Mục 8.7) và 9 điểm Heuristic (`H1–H9`, Bảng 8.11). Nhóm có thể dùng tài liệu này làm mẫu chuẩn hóa cách ghi chép trước khi thu thập số liệu trên người dùng thật.

---

## 1. Thông tin chung của đợt thử nghiệm

* **Ứng dụng kiểm thử:** Wave Android (`v1.2.0` tích hợp nhánh vá lỗi `fix/v1.2.0-bugs`), kết nối máy chủ biên `wave-api` trên Cloudflare Workers.
* **Thiết bị kiểm thử:** 01 điện thoại Android (Màn hình $6,5\text{ inch}$, Android 14), áp dụng quy trình đặt lại trạng thái (*Reset Protocol*) trước mỗi người tham gia: đưa về giao diện **Sáng**, bật mặc định *Tóm tắt tin bằng AI*, tắt mặc định *Tự tạo lời bài hát* và *Phụ đề AI*, xóa toàn bộ lịch sử và nạp sẵn phim ngắn *Coffee Run* ($17\text{ MB}$) trong bộ nhớ đệm.
* **Nhóm điều phối:** 01 Người hướng dẫn (đọc tình huống, khuyến khích *Think-Aloud*, không gợi ý thao tác) và 01 Người ghi chép (bấm giờ, đếm số chạm, đối chiếu mã `H1–H9`).
* **Danh sách 5 người tham gia mô phỏng ($P_1 \rightarrow P_5$):**

| Mã | Nhóm đối tượng & Tuổi | Đại diện Persona | Thói quen sử dụng điện thoại hằng ngày |
| :--- | :--- | :--- | :--- |
| **P1** | Sinh viên năm 2 (20 tuổi) | **An** (Nghe nhạc nền, tiết kiệm 4G) | Thường nghe nhạc qua YouTube và tệp MP3 trên xe buýt; ít đọc báo dài. |
| **P2** | Sinh viên năm 4 (22 tuổi) | **An** (Nghe nhạc nền, tiết kiệm 4G) | Dùng ứng dụng nghe nhạc hằng ngày; quen các ứng dụng có thanh Mini player. |
| **P3** | Nhân viên Marketing (26 tuổi) | **Bình** (Đọc tin nhanh trong 30 giây) | Đọc tin công nghệ buổi sáng; thường lưu bài để đọc lại khi di chuyển. |
| **P4** | Chuyên viên Phân tích dữ liệu (28 tuổi) | **Bình** (Đọc tin nhanh & chú trọng quyền riêng tư) | Khó tính về UI/UX, để ý kỹ các tính năng AI và quyền kiểm soát dữ liệu. |
| **P5** | Sinh viên Thiết kế (21 tuổi) | **Huy** (Xem phim tiếng Anh cần phụ đề song ngữ) | Thường xem phim hoạt hình ngắn và phim tài liệu tiếng Anh để luyện nghe. |

---

## 2. Phiếu ghi chép chi tiết từng người tham gia (Theo mẫu Phụ lục D.4)

### 2.1. Phiếu ghi chép – P1 (Nhóm Persona: An)

| Mã | Mức độ hoàn thành | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | 4 / 4 chạm<br>*(2 phát + 1 đổi tab + 1 dừng)* | 14s | `H2` (Trang chủ trống) | Mở app thấy Trang chủ trống nên ngập ngừng 3 giây rồi bấm thẳng sang tab **Nhạc** ở thanh dưới. Khen nút tạm dừng trên Mini player dễ bấm. |
| **N2** | Tự lực | 3 / $\le 3$ chạm | 24s | — | Chọn đúng tab Tin tức $\rightarrow$ chip *Công nghệ* $\rightarrow$ bài báo. Đọc 3 gạch đầu dòng tóm tắt và chỉ đúng dòng chữ nhỏ *"Tạo bởi AI"* ở góc khung. |
| **N3** | Có gợi ý | Lưu: 2 / $\le 2$<br>Mở lại: 5 / $\le 3$ | 48s | `H6` (Chip *Đã lưu* khuất) | Bật chế độ máy bay xong quay lại tab Tin tức nhưng không thấy mục *Đã lưu* đâu; bấm nhầm sang tab *Cá nhân* tìm mất 15 giây. Sau khi được gợi ý *"thử vuốt thanh chủ đề ở trang Tin tức"* mới tìm thấy. |
| **N4** | Tự lực | Phát: 2 / $\le 3$<br>Bật `CC`: 3 / 2 | 41s | `H5` (Chờ Whisper) | Bấm phát phim *Coffee Run* nhanh, mở biểu tượng `CC` chọn *Song ngữ*. Lúc đầu thấy phụ đề chưa hiện ngay nên định bấm lại `CC` lần nữa, may vừa kịp hiện dòng phụ đề đầu tiên ở giây thứ 16. |
| **N5** | Tự lực | 2 / $\le 2$ chạm | 11s | — | Gõ thẳng chữ `"hoat hinh"` không dấu vào thanh tìm kiếm và thấy ra cả phim lẫn nhạc. |
| **N6** | Tự lực | 4 / $\le 3$ mỗi mục | 21s | — | Vào tab *Cá nhân*, cuộn xuống bật giao diện *Tối* (2 chạm) và gạt tắt *Tự tạo lời bài hát bằng Whisper AI* (1 chạm). |

**Điểm SUS của P1:**
* Câu lẻ (1, 3, 5, 7, 9): $4, 4, 4, 4, 4 \rightarrow \sum(\text{câu lẻ} - 1) = 15$
* Câu chẵn (2, 4, 6, 8, 10): $2, 1, 2, 2, 2 \rightarrow \sum(5 - \text{câu chẵn}) = 16$
* **Tổng điểm SUS P1:** $2,5 \times (15 + 16) = \mathbf{77,5}$

**Tóm tắt phỏng vấn nhanh P1:**
* *Mini player:* *"Thanh nhạc nằm dưới cùng gọn, đang đọc báo bấm dừng luôn được mà không bị thoát trang báo rất tiện."*
* *Nhãn AI & độ trễ:* *"Tóm tắt báo ra nhanh, phụ đề phim hơi đợi một chút lúc đầu nhưng có vòng xoay tải nên biết máy đang chạy."*
* *Điểm nghẽn lớn nhất:* *"Chữ 'Đã lưu' ở trang Tin tức bị giấu sang bên phải, mới dùng không biết phải vuốt ngang thanh đó."*

---

### 2.2. Phiếu ghi chép – P2 (Nhóm Persona: An)

| Mã | Mức độ hoàn thành | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | 4 / 4 chạm | 11s | — | Thao tác rất nhanh: chạm tab *Nhạc* $\rightarrow$ chọn bài đầu tiên $\rightarrow$ sang *Tin tức* $\rightarrow$ bấm nút Pause trên Mini player. |
| **N2** | Tự lực | 3 / $\le 3$ chạm | 21s | — | Vuốt chọn chip *Công nghệ*, mở bài báo và đọc ngay 3 ý chính. Nhận diện được nhãn *"Tạo bởi AI"*. |
| **N3** | Tự lực | Lưu: 2 / $\le 2$<br>Mở lại: 4 / $\le 3$ | 29s | `H6` (Chip *Đã lưu* khuất) | Tự đoán thanh chip phía trên cuộn ngang được nên vuốt sang phải thấy chip *Đã lưu*. Banner *"Đang offline"* màu cam ở trên cùng giúp nhận biết rõ trạng thái mất mạng. |
| **N4** | Tự lực | Phát: 2 / $\le 3$<br>Bật `CC`: 2 / 2 | 35s | — | Tìm thấy nút `CC` ngay trên thanh điều khiển video, chọn *Song ngữ (Anh – Việt)* và đợi khoảng 15 giây để phụ đề chạy khớp tiếng. |
| **N5** | Tự lực | 2 / $\le 2$ chạm | 13s | `H9` (Nhãn tìm kiếm) | Khựng lại 2 giây đọc dòng placeholder *"Tìm theo ý nghĩa"* rồi mới gõ `"hoạt hình"`. Nói: *"Tưởng chỗ này bắt nhập câu hỏi kiểu ChatGPT."* |
| **N6** | Tự lực | 3 / $\le 3$ mỗi mục | 16s | — | Vào *Cá nhân*, tắt công tắc AI trước rồi cuộn nhẹ xuống chọn giao diện *Tối*. |

**Điểm SUS của P2:**
* Câu lẻ (1, 3, 5, 7, 9): $5, 5, 4, 4, 5 \rightarrow \sum(\text{câu lẻ} - 1) = 18$
* Câu chẵn (2, 4, 6, 8, 10): $1, 1, 2, 1, 1 \rightarrow \sum(5 - \text{câu chẵn}) = 19$
* **Tổng điểm SUS P2:** $2,5 \times (18 + 19) = \mathbf{92,5}$

**Tóm tắt phỏng vấn nhanh P2:**
* *Mini player:* *"Giống Spotify/YouTube Music nhưng gắn thêm được cả phim và báo, không phải nhảy qua lại giữa 3 app."*
* *Nhãn AI & độ trễ:* *"Nhãn AI ghi rõ ràng, không bị lẫn với nội dung gốc của báo."*
* *Điểm nghẽn lớn nhất:* *"Ô tìm kiếm ghi 'Tìm theo ý nghĩa' làm hơi phân vân cách gõ từ khóa."*

---

### 2.3. Phiếu ghi chép – P3 (Nhóm Persona: Bình)

| Mã | Mức độ hoàn thành | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | 4 / 4 chạm | 16s | — | Bấm tab *Nhạc*, phát bài đầu danh sách, chuyển sang *Tin tức* và tạm dừng nhạc ngay trên thanh thu nhỏ. |
| **N2** | Tự lực | 3 / $\le 3$ chạm | 19s | — | Hoàn thành rất nhanh dưới ngưỡng 30 giây. Nhận xét khung 3 ý chính giúp nắm nội dung bài báo trước khi quyết định có đọc hết bài hay không. |
| **N3** | Tự lực | Lưu: 2 / $\le 2$<br>Mở lại: 4 / $\le 3$ | 32s | `H6` (Chip *Đã lưu* khuất) | Lưu bài bằng biểu tượng bookmark ở góc trên bên phải dễ dàng. Khi bật chế độ máy bay, mất khoảng 8 giây nhìn quanh màn hình Tin tức trước khi vuốt thanh chip ngang để thấy mục *Đã lưu*. |
| **N4** | Tự lực | Phát: 2 / $\le 3$<br>Bật `CC`: 2 / 2 | 38s | — | Bật phụ đề song ngữ đúng luồng; đánh giá cao việc hiển thị đồng thời cả dòng tiếng Anh gốc và dòng dịch tiếng Việt bên dưới. |
| **N5** | Tự lực | 2 / $\le 2$ chạm | 12s | — | Nhập từ khóa `"hoạt hình"`, kết quả chia rõ từng nhóm *Phim*, *Nhạc*, *Tin tức* nên dễ quét mắt. |
| **N6** | Tự lực | 3 / $\le 3$ mỗi mục | 18s | — | Hoàn thành trơn tru trong tab *Cá nhân*. |

**Điểm SUS của P3:**
* Câu lẻ (1, 3, 5, 7, 9): $4, 5, 4, 4, 4 \rightarrow \sum(\text{câu lẻ} - 1) = 16$
* Câu chẵn (2, 4, 6, 8, 10): $2, 1, 2, 2, 1 \rightarrow \sum(5 - \text{câu chẵn}) = 17$
* **Tổng điểm SUS P3:** $2,5 \times (16 + 17) = \mathbf{82,5}$

**Tóm tắt phỏng vấn nhanh P3:**
* *Mini player:* *"Gọn, không che mất nút điều hướng phía dưới."*
* *Nhãn AI & độ trễ:* *"Tóm tắt 3 ý chính đúng nhu cầu đọc nhanh buổi sáng; thời gian tải 2–3 giây hoàn toàn ổn."*
* *Điểm nghẽn lớn nhất:* *"Nên đưa chip 'Đã lưu' lên đầu danh sách hoặc đặt biểu tượng lưu ở góc trên trang Tin tức cho dễ thấy."*

---

### 2.4. Phiếu ghi chép – P4 (Nhóm Persona: Bình)

| Mã | Mức độ hoàn thành | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | 5 / 4 chạm | 18s | `H2` (Trang chủ trống) | Chạm thử vào vùng trống trên *Trang chủ* xem có gợi ý phát nhanh không trước khi chuyển sang tab *Nhạc*. |
| **N2** | Tự lực | 3 / $\le 3$ chạm | 25s | — | Đọc kỹ khung tóm tắt AI và phần nội dung báo bên dưới để đối chiếu độ chính xác; chỉ ra chính xác nhãn *"Tạo bởi AI"*. |
| **N3** | Có gợi ý | Lưu: 2 / $\le 2$<br>Mở lại: 6 / $\le 3$ | 54s | `H6` (Chip *Đã lưu* khuất) | Sau khi bật chế độ máy bay, thử vào *Cá nhân $\rightarrow$ Lịch sử đọc* nhưng bài đã lưu không nằm ở đó; sau khi được gợi ý mới vuốt thanh chip trên tab *Tin tức* để mở *Đã lưu*. |
| **N4** | Tự lực | Phát: 2 / $\le 3$<br>Bật `CC`: 3 / 2 | 44s | `H5` (Chờ Whisper) | Bấm `CC`, chọn *Song ngữ*. Trong 15 giây chờ AI xử lý đoạn đầu tiên có mở lại menu `CC` để kiểm tra xem đã tích chọn đúng chế độ chưa. |
| **N5** | Tự lực | 2 / $\le 2$ chạm | 14s | — | Tìm từ khóa `"hoạt hình"`, nhận xét khả năng tìm không dấu và đồng nghĩa hoạt động tốt. |
| **N6** | Tự lực | 3 / $\le 3$ mỗi mục | 15s | — | Rất hài lòng khi thấy các công tắc tắt/bật từng tính năng AI tách bạch rõ ràng trong mục *Cá nhân*. |

**Điểm SUS của P4:**
* Câu lẻ (1, 3, 5, 7, 9): $4, 4, 4, 3, 4 \rightarrow \sum(\text{câu lẻ} - 1) = 14$
* Câu chẵn (2, 4, 6, 8, 10): $2, 1, 2, 2, 2 \rightarrow \sum(5 - \text{câu chẵn}) = 16$
* **Tổng điểm SUS P4:** $2,5 \times (14 + 16) = \mathbf{75,0}$

**Tóm tắt phỏng vấn nhanh P4:**
* *Mini player:* *"Hoạt động ổn định khi đổi qua lại giữa báo và phim."*
* *Nhãn AI & độ trễ:* *"Điểm cộng lớn là có công tắc cho phép tắt riêng từng tính năng AI và có nhãn thông báo rõ ràng. Riêng phụ đề phim AI nên có thanh tiến trình phần trăm để đỡ tưởng bị lỗi."*
* *Điểm nghẽn lớn nhất:* *"Chip 'Đã lưu' bị ẩn khỏi tầm mắt trên màn hình ngang, dễ khiến người dùng tìm nhầm sang trang Cá nhân."*

---

### 2.5. Phiếu ghi chép – P5 (Nhóm Persona: Huy)

| Mã | Mức độ hoàn thành | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | 4 / 4 chạm | 13s | — | Thao tác tự nhiên, chuyển tab mượt mà, tạm dừng nhạc ngay trên thanh Mini player. |
| **N2** | Tự lực | 3 / $\le 3$ chạm | 23s | — | Mở mục *Công nghệ*, đọc 3 gạch đầu dòng tóm tắt và nhận biết đúng nhãn AI. |
| **N3** | Tự lực | Lưu: 2 / $\le 2$<br>Mở lại: 4 / $\le 3$ | 31s | — | Quen thao tác vuốt thanh tab ngang trên các app xem video nên tự vuốt tìm chip *Đã lưu* và mở lại bài offline trơn tru. |
| **N4** | Tự lực | Phát: 2 / $\le 3$<br>Bật `CC`: 2 / 2 | 33s | — | Bấm mở phim *Coffee Run*, chọn `CC` $\rightarrow$ *Song ngữ (Anh – Việt)*. Nhận xét phụ đề dịch sát nghĩa hội thoại và đồng bộ đúng nhịp nói của nhân vật. |
| **N5** | Tự lực | 2 / $\le 2$ chạm | 11s | — | Gõ `"hoạt hình"`, bấm mở thử một phim trong kết quả tìm kiếm. |
| **N6** | Tự lực | 3 / $\le 3$ mỗi mục | 17s | — | Chuyển giao diện *Tối* và tắt công tắc tạo lời bài hát bằng AI trong 17 giây. |

**Điểm SUS của P5:**
* Câu lẻ (1, 3, 5, 7, 9): $5, 4, 5, 4, 4 \rightarrow \sum(\text{câu lẻ} - 1) = 17$
* Câu chẵn (2, 4, 6, 8, 10): $1, 1, 2, 1, 2 \rightarrow \sum(5 - \text{câu chẵn}) = 18$
* **Tổng điểm SUS P5:** $2,5 \times (17 + 18) = \mathbf{87,5}$

**Tóm tắt phỏng vấn nhanh P5:**
* *Mini player:* *"Tiện khi đang nghe nhạc mà muốn lướt nhanh xem kho phim có phim gì mới."*
* *Nhãn AI & độ trễ:* *"Phụ đề song ngữ Anh – Việt rất hữu ích để luyện nghe tiếng Anh trên các phim nguồn mở vốn chỉ có tiếng Anh gốc."*
* *Điểm nghẽn lớn nhất:* *"Không gặp lỗi khó chịu nào, chỉ mong Trang chủ khi mới mở có sẵn vài phim hoặc bài hát nổi bật để bấm ngay."*

---

## 3. Bảng tổng hợp kết quả thử nghiệm 5 người dùng ($P_1 \rightarrow P_5$)

### 3.1. Tổng hợp hiệu năng theo từng nhiệm vụ (`N1–N6`)

| Mã nhiệm vụ | Tự lực | Có gợi ý | Không đạt | Tỉ lệ tự lực (Mục tiêu $\ge 80\%$) | Tỉ lệ hoàn thành tổng | Số chạm trung bình | Thời gian trung bình (Ngưỡng) | Đánh giá tiêu chí |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **N1** (Nhạc & Mini player) | 5/5 | 0/5 | 0/5 | **100%** | 100% | $4,2$ chạm *(phát: $2,2 \le 3$)* | $14,4\text{s}$ ($\le 20\text{s}$) | **Đạt** |
| **N2** (Tóm tắt tin AI) | 5/5 | 0/5 | 0/5 | **100%** | 100% | $3,0$ chạm ($\le 3$) | $22,4\text{s}$ ($\le 30\text{s}$) | **Đạt** |
| **N3** (Lưu tin & đọc offline) | 3/5 | 2/5 | 0/5 | **60%** *(Chưa đạt)* | 100% | Lưu: $2,0$ ($\le 2$)<br>Mở: $4,6$ ($> 3$) | $38,8\text{s}$ ($\le 35\text{s}$) | **Cần cải thiện (`H6`)** |
| **N4** (Phim & phụ đề AI) | 5/5 | 0/5 | 0/5 | **100%** | 100% | Phát: $2,0$ ($\le 3$)<br>Bật `CC`: $2,4$ | $38,2\text{s}$ ($\le 45\text{s}$) | **Đạt** |
| **N5** (Tìm kiếm hợp nhất) | 5/5 | 0/5 | 0/5 | **100%** | 100% | $2,0$ chạm ($\le 2$) | $12,2\text{s}$ ($\le 20\text{s}$) | **Đạt** |
| **N6** (Dark mode & tắt AI) | 5/5 | 0/5 | 0/5 | **100%** | 100% | $3,2$ chạm ($\le 3$/mục) | $17,4\text{s}$ ($\le 25\text{s}$) | **Đạt** |

### 3.2. Thống kê điểm SUS trên 5 người tham gia

| Chỉ số thống kê | Giá trị mô phỏng | Ngưỡng mục tiêu (Mục 8.7) | Nhận xét |
| :--- | :---: | :---: | :--- |
| **Điểm SUS Trung bình (Mean)** | **83,0 / 100** | $\ge 70,0$ | **Đạt** (Mức *Tốt / Khả dụng cao*) |
| **Điểm SUS Trung vị (Median)** | **82,5 / 100** | — | Ổn định, không bị kéo lệch bởi giá trị ngoại lai |
| **Khoảng giá trị (Min – Max)** | **75,0 – 92,5** | — | Tất cả 5 người dùng đều chấm trên ngưỡng 70 |
| **Độ lệch chuẩn ($SD$)** | **7,16** | — | Mức độ đồng thuận tốt giữa các nhóm Persona |

---

## 4. Phân tích điểm nghẽn và Đề xuất cải tiến giao diện (Action Items)

Từ dữ liệu ghi chép thực nghiệm trên 5 người tham gia, các điểm nghẽn xuất hiện hoàn toàn khớp với dự báo ở bước Đi qua nhận thức và Đánh giá Heuristic (Bảng 8.11):

1. **Ưu tiên cao – Đưa mục *“Đã lưu”* ra vị trí dễ thấy ở tab Tin tức (khắc phục `H6` ở nhiệm vụ `N3`):**
   * *Hiện trạng:* `N3` là nhiệm vụ duy nhất có tỉ lệ tự lực dưới $80\%$ ($3/5 = 60\%$, $2$ người cần gợi ý) do chip **“Đã lưu”** nằm khuất bên phải thanh lọc ngang, khiến người dùng tìm nhầm sang tab *Cá nhân*.
   * *Đề xuất sửa:* Đưa chip **“Đã lưu”** lên ngay vị trí thứ hai cạnh chip **“Tất cả”** trên thanh lọc Tin tức, hoặc bổ sung nút truy cập nhanh *“Bài viết đã lưu”* trong tab *Cá nhân*.
2. **Ưu tiên trung bình – Hiển thị rõ tiến trình tạo phụ đề AI đoạn đầu (khắc phục `H5` ở nhiệm vụ `N4`):**
   * *Hiện trạng:* $2/5$ người dùng ($P_1, P_4$) có xu hướng mở lại menu `CC` trong 15–18 giây đầu chờ Whisper xử lý đoạn 45 giây đầu tiên vì chưa thấy phản hồi tiến trình cụ thể.
   * *Đề xuất sửa:* Hiển thị thông báo trạng thái trực quan ngay trên khung video khi đang tạo đoạn đầu tiên (ví dụ: *“Đang tạo phụ đề AI đoạn 1/16 (~15 giây)...”*) để người dùng yên tâm chờ đợi.
3. **Ưu tiên thấp – Tinh chỉnh gợi ý trống trên Trang chủ (`H2`) và nhãn ô tìm kiếm (`H9`):**
   * Bổ sung hàng nội dung mẫu (*Phim ngắn nổi bật* / *Tin nóng hôm nay*) trên *Trang chủ* khi lịch sử trống để người mới có điểm chạm phát ngay tại màn hình đầu tiên (`N1`).
   * Đổi placeholder thanh tìm kiếm từ *“Tìm theo ý nghĩa”* thành *“Tìm bài hát, phim, tin tức (hỗ trợ không dấu)...”* để tránh gây hiểu nhầm như `P2` đã phản ánh ở `N5`.