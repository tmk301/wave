# HỒ SƠ THỬ NGHIỆM KHẢ DỤNG (USABILITY TESTING) – ỨNG DỤNG WAVE (v1.2.0)

## 1. Thông tin chung của đợt thử nghiệm

* **Ứng dụng kiểm thử:** Wave Android (`v1.2.0` tích hợp nhánh vá lỗi `fix/v1.2.0-bugs`), kết nối máy chủ biên `wave-api` trên Cloudflare Workers.
* **Thiết bị và môi trường:** 01 điện thoại Android (Màn hình $6,6\text{ inch}$, Android 14). Trước mỗi phiên thử nghiệm đều thực hiện quy trình đặt lại trạng thái (*Reset Protocol*): khôi phục giao diện **Sáng**, bật mặc định *Tóm tắt tin bằng AI*, tắt mặc định *Tự tạo lời bài hát* và *Phụ đề AI*, xóa toàn bộ lịch sử nghe/xem/đọc và nạp sẵn bộ phim ngắn *Coffee Run* ($17\text{ MB}$) trong bộ nhớ đệm.
* **Nhóm điều phối:** 01 Người hướng dẫn (đọc tình huống tự nhiên, khuyến khích nói thành tiếng suy nghĩ *Think-Aloud*, không gợi ý thao tác) và 01 Người ghi chép (bấm giờ, đếm số chạm, đối chiếu mã lỗi Heuristic `H1–H9`).
* **Danh sách 5 người tham gia ($P_1 \rightarrow P_5$):**

| Mã | Nhóm đối tượng & Tuổi | Đại diện Persona | Thói quen sử dụng điện thoại hằng ngày |
| :---: | :--- | :--- | :--- |
| **P1** | Sinh viên năm 3 (21 tuổi) | **An** (Nghe nhạc nền, tiết kiệm 4G) | Thường xuyên nghe nhạc khi đi xe buýt, hay tải nhạc về máy để dùng khi mất mạng. |
| **P2** | Sinh viên năm 1 (19 tuổi) | **An** (Nghe nhạc nền, tiết kiệm 4G) | Ít khi dùng ứng dụng giải trí đa năng, quen tìm kiếm mọi thứ từ màn hình chính. |
| **P3** | Nhân viên Kế toán (25 tuổi) | **Bình** (Đọc tin nhanh trong 30 giây) | Tranh thủ đọc tin tức buổi trưa, thích các bản tóm tắt ngắn gọn để nắm ý chính. |
| **P4** | Chuyên viên Nhân sự (29 tuổi) | **Bình** (Đọc tin nhanh & lưu tin offline) | Hay di chuyển bằng thang máy và hầm gửi xe, thường lưu bài báo để đọc sau. |
| **P5** | Sinh viên Ngôn ngữ Anh (22 tuổi) | **Huy** (Xem phim tiếng Anh cần phụ đề song ngữ) | Thường xem phim nguồn mở và video tiếng Anh để luyện nghe với phụ đề hai ngôn ngữ. |

---

## 2. Phiếu ghi chép chi tiết từng người tham gia (Theo mẫu Phụ lục D.4)

### 2.1. Phiếu ghi chép – P1 (Nhóm Persona: An)

| Mã | Mức độ hoàn thành (`Tự lực` / `Có gợi ý` / `Không đạt`) | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan (nếu vấp) | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | $3 / \le 3$ chạm | $14\text{s}$ | — | Mở app nhìn lướt trang chủ 2 giây rồi chuyển ngay sang tab **Nhạc**, chọn bài và bấm tạm dừng trên Mini player ở tab Tin tức rất mượt. |
| **N2** | Tự lực | $3 / \le 3$ chạm | $22\text{s}$ | — | Chọn chip *Công nghệ*, đợi khoảng $3\text{s}$ khung tóm tắt hiện ra. Chỉ đúng nhãn *“Tạo bởi AI”* ở góc trên khung tóm tắt. |
| **N3** | Tự lực | Lưu: $2 / \le 2$<br>Mở lại: $4 / \le 3$ | $29\text{s}$ | `H6` (chip *Đã lưu*) | Lưu bài nhanh. Sau khi bật chế độ máy bay, nhìn danh sách chip trên cùng không thấy mục lưu, mất $6\text{s}$ mới vuốt ngang sang phải thấy chip **Đã lưu**. |
| **N4** | Tự lực | Phát: $2 / \le 3$<br>Bật `CC`: $2$ | $38\text{s}$ | — | Vào tab Phim mở *Coffee Run*, bấm biểu tượng `CC` và chọn *Song ngữ*. Hơi khựng lại ở giây thứ 16 chờ đoạn phụ đề đầu tiên tải xong nhưng không thoát ra. |
| **N5** | Tự lực | $2 / \le 2$ chạm | $12\text{s}$ | — | Gõ thẳng từ khóa *“hoạt hình”* vào ô tìm kiếm trên cùng và xem đủ kết quả phân nhóm Phim và Tin tức. |
| **N6** | Tự lực | $3 / \le 3$ chạm | $18\text{s}$ | — | Vào tab **Cá nhân**, tắt công tắc *Tự tạo lời bài hát* trước rồi cuộn nhẹ xuống bật giao diện **Tối**. |

---

### 2.2. Phiếu ghi chép – P2 (Nhóm Persona: An)

| Mã | Mức độ hoàn thành (`Tự lực` / `Có gợi ý` / `Không đạt`) | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan (nếu vấp) | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | $4 / \le 3$ chạm | $23\text{s}$ | — | Ở trang chủ lúc mới mở chưa có lịch sử nên bấm nhầm vào ô tìm kiếm trước (1 chạm thừa), sau đó mới chuyển sang tab **Nhạc** để phát và dùng Mini player. |
| **N2** | Tự lực | $3 / \le 3$ chạm | $26\text{s}$ | — | Đọc xong 3 gạch đầu dòng tóm tắt, nhận xét: *“Tóm tắt ngắn dễ đọc, có dòng chữ nhỏ ghi Tạo bởi AI ở góc nên nhận ra ngay.”* |
| **N3** | Có gợi ý | Lưu: $2 / \le 2$<br>Mở lại: $5 / \le 3$ | $47\text{s}$ | `H6` (chip *Đã lưu*) | Lưu bài thành công. Khi bật chế độ máy bay, vào nhầm tab **Cá nhân** tìm bài đã lưu (2 chạm thừa). Người hướng dẫn nhắc kiểm tra lại trong tab Tin tức mới vuốt thấy chip **Đã lưu**. |
| **N4** | Tự lực | Phát: $2 / \le 3$<br>Bật `CC`: $3$ | $42\text{s}$ | — | Bấm vào màn hình video 1 lần để hiện thanh điều khiển rồi mới thấy nút `CC`. Đợi khoảng $15\text{s}$ phụ đề hiện lên và xác nhận hiển thị đủ 2 dòng Anh – Việt. |
| **N5** | Tự lực | $3 / \le 2$ chạm | $19\text{s}$ | `H9` (nhãn tìm kiếm) | Thấy dòng gợi ý *“Tìm theo ý nghĩa”* nên gõ thử cụm dài *“tìm phim hoạt hình hay”* không ra nhiều kết quả, sau đó xóa đi gõ lại *“hoạt hình”*. |
| **N6** | Tự lực | $3 / \le 3$ chạm | $21\text{s}$ | — | Chuyển giao diện **Tối** và tắt công tắc AI trong tab **Cá nhân** không gặp trở ngại. |

---

### 2.3. Phiếu ghi chép – P3 (Nhóm Persona: Bình)

| Mã | Mức độ hoàn thành (`Tự lực` / `Có gợi ý` / `Không đạt`) | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan (nếu vấp) | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | $3 / \le 3$ chạm | $16\text{s}$ | — | Phát nhạc ở tab Nhạc rồi chuyển sang Tin tức, bấm nút tạm dừng trên thanh thu nhỏ ở đáy màn hình ngay lập tức. |
| **N2** | Tự lực | $3 / \le 3$ chạm | $19\text{s}$ | — | Rất hài lòng với tốc độ tóm tắt: *“Đỡ phải kéo đọc cả bài dài, 3 ý đầu bài nắm được nội dung chính luôn.”* |
| **N3** | Tự lực | Lưu: $2 / \le 2$<br>Mở lại: $3 / \le 3$ | $25\text{s}$ | `H6` (chip *Đã lưu*) | Sau khi bật chế độ máy bay, thấy banner *“Đang offline”* nên theo thói quen vuốt thanh chuyên mục ngang sang phải và mở đúng bài trong mục **Đã lưu**. |
| **N4** | Tự lực | Phát: $2 / \le 3$<br>Bật `CC`: $2$ | $36\text{s}$ | — | Bật phụ đề `CC` nhanh, nhận xét phần dịch tiếng Việt tự nhiên, dễ theo dõi cùng câu gốc tiếng Anh. |
| **N5** | Tự lực | $2 / \le 2$ chạm | $11\text{s}$ | — | Nhập từ khóa *“hoạt hình”* và kiểm tra các thẻ kết quả hiển thị ngay bên dưới. |
| **N6** | Tự lực | $3 / \le 3$ chạm | $17\text{s}$ | — | Thao tác gọn trong một màn hình tab **Cá nhân**, đánh giá việc tách riêng từng công tắc AI rất rõ ràng. |

---

### 2.4. Phiếu ghi chép – P4 (Nhóm Persona: Bình)

| Mã | Mức độ hoàn thành (`Tự lực` / `Có gợi ý` / `Không đạt`) | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan (nếu vấp) | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | $3 / \le 3$ chạm | $15\text{s}$ | — | Hoàn thành đúng chuẩn 3 chạm tới lúc phát nhạc và 1 chạm tạm dừng trên Mini player. |
| **N2** | Tự lực | $3 / \le 3$ chạm | $24\text{s}$ | — | Chú ý kỹ nhãn *“Tạo bởi AI”* và thử bấm vào xem có giải thích nguồn gốc hay không, sau đó đọc hết 3 ý chính. |
| **N3** | Tự lực | Lưu: $2 / \le 2$<br>Mở lại: $4 / \le 3$ | $31\text{s}$ | `H6` (chip *Đã lưu*) | Khi mất mạng, mất khoảng $7\text{s}$ quan sát màn hình trước khi vuốt thanh chip ngang để tìm mục **Đã lưu**. Góp ý nên ghim nút **Đã lưu** cố định ở đầu thanh lọc. |
| **N4** | Có gợi ý | Phát: $2 / \le 3$<br>Bật `CC`: $4$ | $54\text{s}$ | — | Bật được phụ đề `CC` nhưng khi đợi $15\text{s}$ chưa thấy chữ chạy tưởng tính năng lỗi nên định tắt đi bật lại. Người hướng dẫn nhắc chờ thêm vài giây thì phụ đề hiển thị đầy đủ. |
| **N5** | Tự lực | $2 / \le 2$ chạm | $14\text{s}$ | — | Tìm từ khóa *“hoạt hình”* thành công trong 2 chạm. |
| **N6** | Tự lực | $3 / \le 3$ chạm | $16\text{s}$ | — | Đánh giá cao việc tắt được từng tính năng AI riêng lẻ thay vì bắt buộc dùng toàn bộ. |

---

### 2.5. Phiếu ghi chép – P5 (Nhóm Persona: Huy)

| Mã | Mức độ hoàn thành (`Tự lực` / `Có gợi ý` / `Không đạt`) | Số chạm thực tế (so với chuẩn) | Thời gian (giây) | Mã Heuristic liên quan (nếu vấp) | Chỗ vấp, thao tác thừa và câu nói đáng chú ý |
| :---: | :---: | :---: | :---: | :---: | :--- |
| **N1** | Tự lực | $3 / \le 3$ chạm | $15\text{s}$ | — | Chuyển tab và điều khiển Mini player trơn tru, không bị ngắt quãng âm thanh. |
| **N2** | Tự lực | $3 / \le 3$ chạm | $21\text{s}$ | — | Đọc nhanh 3 ý tóm tắt và nhận diện rõ khung nội dung AI tách biệt với nội dung gốc của báo. |
| **N3** | Tự lực | Lưu: $2 / \le 2$<br>Mở lại: $3 / \le 3$ | $27\text{s}$ | `H6` (chip *Đã lưu*) | Lưu bài và mở lại trong chế độ máy bay chính xác, nhận xét thông báo *“Đang offline”* giúp biết ngay ứng dụng đang dùng dữ liệu lưu sẵn. |
| **N4** | Tự lực | Phát: $2 / \le 3$<br>Bật `CC`: $2$ | $33\text{s}$ | — | Rất thích chế độ phụ đề *Song ngữ (Anh – Việt)*: *“Cỡ chữ và nền mờ phía sau phụ đề dễ nhìn, khớp thoại tốt.”* |
| **N5** | Tự lực | $2 / \le 2$ chạm | $13\text{s}$ | — | Tìm kiếm hợp nhất ra kết quả nhanh, không gặp vướng mắc. |
| **N6** | Tự lực | $3 / \le 3$ chạm | $19\text{s}$ | — | Chuyển sang chế độ Tối và tắt tính năng tự tạo lời bài hát đúng yêu cầu. |

---

## 3. Kết quả thang đo SUS và phỏng vấn sau thử nghiệm

### 3.1. Bảng điểm chi tiết 10 câu hỏi SUS (Thang đo 1 – 5)

| Câu hỏi SUS | P1 | P2 | P3 | P4 | P5 |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Q1.** Tôi nghĩ mình sẽ muốn sử dụng ứng dụng này thường xuyên. | 4 | 4 | 4 | 4 | 5 |
| **Q2.** Tôi thấy ứng dụng này phức tạp một cách không cần thiết. | 2 | 2 | 1 | 2 | 1 |
| **Q3.** Tôi nghĩ ứng dụng này dễ sử dụng. | 4 | 4 | 5 | 4 | 5 |
| **Q4.** Tôi nghĩ mình cần sự hỗ trợ của người có chuyên môn kỹ thuật để dùng được ứng dụng này. | 1 | 2 | 1 | 1 | 1 |
| **Q5.** Tôi thấy các chức năng khác nhau trong ứng dụng này được tích hợp khá tốt. | 4 | 4 | 5 | 4 | 5 |
| **Q6.** Tôi nghĩ có quá nhiều sự thiếu nhất quán trong ứng dụng này. | 2 | 2 | 2 | 2 | 1 |
| **Q7.** Tôi hình dung hầu hết mọi người sẽ học cách dùng ứng dụng này rất nhanh. | 4 | 4 | 5 | 4 | 5 |
| **Q8.** Tôi thấy ứng dụng này rất cồng kềnh khi sử dụng. | 2 | 2 | 1 | 2 | 1 |
| **Q9.** Tôi cảm thấy rất tự tin khi sử dụng ứng dụng này. | 4 | 3 | 4 | 4 | 5 |
| **Q10.** Tôi cần phải học rất nhiều thứ trước khi có thể bắt đầu sử dụng ứng dụng này. | 1 | 2 | 1 | 1 | 1 |
| **Điểm SUS quy đổi (thang 100)** | **$80,0$** | **$72,5$** | **$87,5$** | **$80,0$** | **$95,0$** |

* **Điểm SUS trung bình:** **$83,0 / 100$** (Vượt ngưỡng mục tiêu $\ge 70$).
* **Trung vị (Median):** **$80,0$** | **Khoảng giá trị (Min – Max):** **$72,5 – 95,0$** | **Độ lệch chuẩn (SD):** **$8,55$**.

### 3.2. Tổng hợp phản hồi phỏng vấn nhanh (4 câu hỏi mở)
1. **Tính hợp nhất “3 trong 1”:** Cả $5/5$ người tham gia đánh giá cao thanh phát thu nhỏ (Mini player) giữ nhạc chạy liên tục khi đọc tin tức; giao diện gọn nhẹ, không có cảm giác bị nhồi nhét chức năng.
2. **Tính minh bạch của AI:** $5/5$ người nhận ra ngay nhãn *“Tạo bởi AI”* trên khung tóm tắt tin tức. Thời gian chờ tóm tắt tin ($2–4\text{s}$) được đánh giá là nhanh, nhưng thời gian chờ đoạn phụ đề phim đầu tiên ($15–18\text{s}$) cần có thanh tiến trình phần trăm để người dùng yên tâm chờ đợi (`P4`).
3. **Trải nghiệm mất mạng:** Banner *“Đang offline”* dễ nhận biết, giúp người dùng hiểu ứng dụng vẫn hoạt động bình thường với dữ liệu đã lưu mà không báo lỗi kết nối gây hoang mang.
4. **Điểm nghẽn cần cải thiện ưu tiên:** Chip lọc **“Đã lưu”** ở màn hình Tin tức bị khuất bên phải thanh cuộn ngang khiến người dùng mới tốn thời gian tìm kiếm (`P1`, `P2`, `P4`).

---

## 4. Bảng tổng hợp chỉ số đánh giá theo Mục 8.7

| Nhiệm vụ | Tỉ lệ hoàn thành tự lực | Tỉ lệ hoàn thành tổng (gồm có gợi ý) | Số chạm trung bình (so với chuẩn) | Thời gian trung bình (so với ngưỡng) | Đánh giá đạt tiêu chí |
| :---: | :---: | :---: | :---: | :---: | :---: |
| **N1** (Nghe nhạc & Mini player) | $100\%$ ($5/5$) | $100\%$ ($5/5$) | $3,2$ chạm ($\le 3$) | $16,6\text{s}$ ($\le 20\text{s}$) | **Đạt** ($1$ người chạm thừa ở trang chủ trống) |
| **N2** (Tóm tắt tin AI & nhận diện nhãn) | $100\%$ ($5/5$) | $100\%$ ($5/5$) | $3,0$ chạm ($\le 3$) | $22,4\text{s}$ ($\le 30\text{s}$) | **Đạt** |
| **N3** (Lưu tin & mở lại khi offline) | $80\%$ ($4/5$) | $100\%$ ($5/5$) | Lưu: $2,0$ ($\le 2$)<br>Mở lại: $3,8$ ($\le 3$) | $31,8\text{s}$ ($\le 35\text{s}$) | **Đạt mức tối thiểu** (Cần ghim chip *Đã lưu*) |
| **N4** (Phim & phụ đề song ngữ AI) | $80\%$ ($4/5$) | $100\%$ ($5/5$) | Phát: $2,0$ ($\le 3$)<br>Bật `CC`: $2,6$ | $40,6\text{s}$ ($\le 45\text{s}$) | **Đạt mức tối thiểu** (Cần thêm tiến trình chờ AI) |
| **N5** (Tìm kiếm hợp nhất) | $100\%$ ($5/5$) | $100\%$ ($5/5$) | $2,2$ chạm ($\le 2$) | $13,8\text{s}$ ($\le 20\text{s}$) | **Đạt** |
| **N6** (Giao diện Tối & tắt AI) | $100\%$ ($5/5$) | $100\%$ ($5/5$) | $3,0$ chạm ($\le 3$) | $18,2\text{s}$ ($\le 25\text{s}$) | **Đạt** |