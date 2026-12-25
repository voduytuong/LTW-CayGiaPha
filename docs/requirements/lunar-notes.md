# Ghi chú âm lịch và ngày giỗ (FR-59 đến FR-64, SRS mục 2.13)

## Quy tắc
- Múi giờ tính lịch: UTC+7.
- Tháng âm có 29 hoặc 30 ngày; năm nhuận có 13 tháng.
- Tháng nhuận là tháng đầu tiên không có trung khí trong năm có 13 tháng giữa hai tháng 11 âm.

## Ngày giỗ
- Ngày giỗ là ngày mất tính theo âm lịch; tổ tiên không rõ năm mất thì nhập trực tiếp ngày, tháng.
- Mất vào tháng nhuận: giỗ ở tháng chính cùng số. Năm có tháng nhuận trùng tháng giỗ: giỗ ở tháng chính.
- Mất ngày 30 mà năm đó tháng chỉ có 29 ngày: giỗ ngày 29.
- Lần đầu ghi "Giỗ đầu", sau đó "Giỗ lần thứ n" (n là số năm kể từ năm mất).
- Quy đổi hỗ trợ 1800 đến 2199; ngoài khoảng này chỉ nhập trực tiếp ngày, tháng giỗ.
- Thuật toán tự cài ở backend (FR-59).

## Dữ liệu kiểm tra: docs/testdata/lunar-calendar.csv
- Nguồn 1: thuật toán của Hồ Ngọc Đức (cài lại bằng Python), UTC+7.
- Nguồn 2: tính lại điểm sóc và trung khí bằng thư viện thiên văn PyEphem, UTC+7. Đây là phép tính độc lập, không phải lịch đã xuất bản.
- Lệch ở 3 năm: 1944, 2072, 2077 (ngày đầu tháng chênh 1 ngày). CSV giữ kết quả của nguồn 1 và đánh dấu LECH_CAN_KIEM_TRA.
- Kiểm tra ba năm lệch trên lịch trực tuyến (24/12/2026):
  - 1944: mùng 1 tháng 5 là 21/06/1944, khớp CSV (https://amlich.org/xem-lich-ngay/21/6/1944, https://licham.net/lich-van-nien/06-1944).
  - 2077: mùng 1 tháng 10 là 16/11/2077, khớp CSV (https://quantrimang.com/lich-am/2077).
  - 2072: trăng non đầu tháng 11 âm rơi sát nửa đêm giờ Việt Nam: thuật toán Hồ Ngọc Đức cho khoảng 00:00 ngày 10/12, PyEphem cho khoảng 23:58 ngày 09/12. Chênh lệch khoảng 2 phút, nhỏ hơn sai số dự báo thời gian cho năm xa (delta T), nên các trang lịch ghi khác nhau.
  - Kết luận cho dự án: giữ 10/12/2072 theo thuật toán Hồ Ngọc Đức, là thuật toán nhóm dùng cho LunarCalendar. Bộ kiểm thử so theo kết quả của thuật toán này.
- Đối chiếu ngày Tết 25 năm (2000, 2011 đến 2023, 2026 đến 2035, 2050) với lịch đã đăng trên https://lichviet.app và https://wiki.ngonngu.com/lich-van-nien/le/tet-nguyen-dan (một số năm từ trang khác cùng loại), ngày 23/12/2026: khớp cả 25. Đây là trang lịch bên thứ ba; chưa đối chiếu tháng nhuận.
- Thuật toán Hồ Ngọc Đức: https://informatik.uni-leipzig.de/%7Educ/amlich/calrules_en.html
- Dữ liệu trước 1968 được tính theo UTC+7, có thể khác lịch thực tế dùng thời đó.

