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
- Cần làm thêm: đối chiếu ngẫu nhiên 20 năm với một lịch Việt Nam đã xuất bản.
- Dữ liệu trước 1968 được tính theo UTC+7, có thể khác lịch thực tế dùng thời đó.

