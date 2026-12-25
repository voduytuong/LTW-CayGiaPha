# Test case cây gia phả và xưng hô

Dữ liệu giả; chưa chạy vì tuần 1 chưa có mã.

| Mã TC | Mã FR | Bước | Dữ liệu | Kết quả mong đợi |
|---|---|---|---|---|
| TC-TREE-01 | FR-32 | Mở cây mặc định, sau đó depth=10 và 11 | Họ A, cây nhiều đời | 200: 3 đời mặc định, 10 đời tối đa; 11 trả VALID_001 |
| TC-TREE-02 | FR-33 | Phóng to, thu nhỏ, kéo, vừa màn hình, về gốc | Cây 3 đời | Viewport thay đổi đúng, dữ liệu không đổi |
| TC-TREE-03 | FR-34 | Mở rồi thu nhánh | Thẻ hasMoreChildren=true | Gọi rootId đúng; không trùng thẻ; thu nhánh |
| TC-TREE-04 | FR-35 | Xem cặp vợ chồng và hôn nhân cũ | tree.sample.json | Dâu/rể cạnh vợ/chồng; nhãn đã ly hôn |
| TC-TREE-05 | FR-36, FR-37 | Chọn thẻ, thêm con bằng trưởng chi; thử lại bằng thành viên | Trong chi; cha/mẹ còn lại có hôn nhân | 201, tạo hồ sơ và quan hệ cùng lúc; thành viên nhận PERM_001 |
| TC-TREE-06 | FR-37 | Thêm cha ruột trùng, tạo vòng lặp, ngoài chi | Hồ sơ đã có cha ruột; quan hệ vòng; chi khác | GEN_001, GEN_002, PERM_001 tương ứng; không lưu dở |
| TC-TREE-07 | FR-38, FR-39 | Tìm tên không dấu và bấm Về tôi | Nam có tài khoản gắn hồ sơ | Thẻ tìm được nổi bật; Về tôi đưa đúng thẻ vào giữa |
| TC-TREE-08 | FR-40, FR-41 | Tra ông nội, thím, con nuôi và đổi chiều | Dữ liệu họ A có quan hệ tương ứng | Cách gọi đúng chiều A là gì của B; nhãn nuôi khi có |
| TC-TREE-09 | FR-42 | Bấm xem đường quan hệ | An và Nam | Đường An–Bình–Nam nổi bật; thẻ khác mờ |
| TC-TREE-10 | FR-43 | Tra hai người không liên hệ; thử người khác họ | Hai nhánh rời; họ B | supported=false, câu đúng SRS; khác họ PERM_001 |
