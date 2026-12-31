# Quy tắc nghiệp vụ gia phả và quyền xem dữ liệu

**Nhóm 2 · Minh Hiếu · Sprint 1 · Bản đề nghị rà soát**

Tài liệu dùng SRS Backend Java Spring Boot, nhất là mục 2.6, 7.4 và Bảng 3.4. Các ví dụ đều giả lập. An, Bảo và Chi thuộc họ A, Dung thuộc họ B. Mũi tên A → B biểu thị A là cha hoặc mẹ của B. Các mã QT chỉ đánh số dòng để thảo luận, không phải mã lỗi API.

## Cách áp dụng

- **Chặn** nghĩa là từ chối thao tác và không ghi dở dang. Bảng 5.4 quy định 400 `VALID_001` cho dữ liệu không hợp lệ, 409 `CONFLICT_001` cho trùng hoặc sai trạng thái khi chưa có mã riêng. Theo góp ý PR #3 và nhóm mã GEN của Bảng 5.4, nối cha mẹ trả 409 `GEN_001` nếu đã có cha hoặc mẹ ruột cùng vai, 409 `GEN_002` nếu tạo vòng. Kiểm tra trùng cặp trước, dùng 409 `CONFLICT_001` (QT-15). Tạo mới thành công trả 201 theo SRS-10.
- **Cảnh báo** yêu cầu người nhập xác nhận trước khi gửi. Nếu chỉ có cảnh báo, người dùng có thể tiếp tục. **Tự động** là trách nhiệm của hệ thống, không yêu cầu người dùng tự sửa dữ liệu dẫn xuất.
- **Phân quyền** theo FR-08 và Bảng 2.11 tại máy chủ. JWT sai hoặc hết hạn trả 401 `AUTH_002`, tài khoản khóa trả 403 `AUTH_003`, chưa xác minh trả 403 `PERM_002`, không đủ quyền hoặc khác họ trả 403 `PERM_001`. Không tìm thấy trả 404 `NOT_FOUND_001`. SRS-06 cho phép kiểm tra tồn tại bằng `existsById(id)` khi truy vấn theo họ không có kết quả. Chỉ lấy đúng/sai để phân biệt 403 và 404.
- Các ô ghi “không mã riêng” không tạo thêm lỗi. Lỗi hệ thống trả 500 `SERVER_001`. Dữ liệu cần sửa nằm trong `error.details`. Không ghi mật khẩu, token hoặc mã đặt lại vào nhật ký.

## Hồ sơ, tài khoản và phạm vi

| Mã | Nguồn SRS | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc xử lý |
|---|---|---|---|---|---|
| QT-01 | 2.6, FR-13, Bảng 7.6 | `person` là người trên cây. `users` là tài khoản đăng nhập. Có thể có hồ sơ chưa gắn tài khoản. | Ghi tổ tiên chỉ bằng hồ sơ. | Tạo email và mật khẩu giả cho tổ tiên. | Tự động tách hai nghiệp vụ, không mã riêng. |
| QT-02 | 7.4, FR-12, Bảng 7.3 | Một tài khoản có tối đa một tư cách `PENDING` hoặc `APPROVED` chưa xóa. Cột sinh `active_user_id` có UNIQUE. | An hủy yêu cầu cũ rồi xin lại. | An đã được duyệt ở A và vẫn chờ ở B. | Chặn, 409 `CONFLICT_001`. |
| QT-03 | 7.4, FR-13, Bảng 7.6 | Một hồ sơ gắn tối đa một tài khoản và ngược lại khi chưa xóa. Tài khoản phải được duyệt đúng họ. | Gắn tài khoản An vào hồ sơ An còn trống. | Một tài khoản gắn hai người. | Chặn trùng bằng 409 `CONFLICT_001`, sai họ bằng 403 `PERM_001`. |
| QT-04 | FR-13, NFR-26 | Không gắn tài khoản cho người dưới 16. Khi thay cần lý do, tài khoản mới đã duyệt và khóa tài khoản cũ. | Thay tài khoản của An 25 tuổi do mất quyền truy cập, lưu lý do. | Gắn tài khoản cho Bảo 12 tuổi hoặc giữ cả hai tài khoản hoạt động. | Chặn vi phạm, không mã riêng. Tự động khóa tài khoản cũ qua auth. |
| QT-05 | FR-08, 2.10, Bảng 2.11, NFR-17, NFR-28 | Kiểm tra đăng nhập, trạng thái tài khoản, tư cách trong họ, vai trò rồi phạm vi. Trưởng chi quản lý chi được giao và chi con. Trưởng họ quản lý cả họ. | Trưởng chi 1 thêm người vào chi 1.2. | Trưởng chi 1 sửa người thuộc chi 2. | Chặn 403 `PERM_001`. SRS-07 miễn kiểm tra tư cách và phạm vi họ cho Quản trị viên hệ thống. Vẫn kiểm tra quyền thao tác và ghi nhật ký. |
| QT-06 | FR-22, Bảng 7.6 | Nhập họ tên tối đa 150 ký tự và giới tính `MALE`, `FEMALE` hoặc `OTHER`. Có thể kèm nơi sinh, tỉnh/thành, địa chỉ, chi, ghi chú, ảnh. | Lâm An, FEMALE, Đà Nẵng, không ảnh. | Bỏ họ tên hoặc gửi giới tính ngoài danh sách. | Chặn 400 `VALID_001`, nêu trường sai. |
| QT-07 | FR-22, FR-60, 2.13 | Người còn sống bắt buộc ngày sinh đầy đủ. Chọn một cách nhập, dương hoặc âm. Nhập âm kèm cờ nhuận. Lưu ngày dương. | Ghi 18/01/1996 dương cho An. | An còn sống chỉ có năm 1996, hoặc nhập cả ngày 18/01/1996 và năm 1988. | Chặn 400 `VALID_001`. Tự động đổi lịch ở máy chủ theo UTC+7. |
| QT-08 | FR-22, Bảng 7.6 | Tổ tiên không rõ ngày sinh được ghi riêng `birth_year`. | Tổ tiên sinh năm 1850, `birth_date` trống. | Tự điền 01/01/1850 để đủ ngày. | Giữ độ chính xác thực có, không mã riêng. |
| QT-09 | FR-23, UC10, UC20 | Chính chủ sửa hồ sơ đã gắn. Quản lý sửa hồ sơ chưa gắn trong phạm vi. | An tự sửa địa chỉ. Trưởng họ sửa hồ sơ tổ tiên. | Trưởng chi sửa thay hồ sơ đang gắn tài khoản của người khác. | Chặn 403 `PERM_001`. |
| QT-10 | FR-24, 5.4, 5.6 | Không xóa khi còn liên kết cha mẹ – con hoặc hôn nhân chưa gỡ. Xóa mềm bằng `deleted_at`. | Gỡ hết liên kết rồi xóa mềm, nhận 200 với `data: null`. | Xóa cha đang có con hoặc xóa vật lý. | Chặn quan hệ còn tồn tại bằng 409 `CONFLICT_001`. |
| QT-11 | FR-25, UC09, NFR-25–27 | Hồ sơ gồm thông tin, quan hệ, nghề, học vấn. Lọc cả người thân được nhắc tới theo quyền. | Hiện tên mẹ và con, ẩn liên hệ. | API trả điện thoại rồi chỉ giấu bằng CSS. | Tự động lọc DTO trước khi trả, không mã riêng. |
| QT-12 | FR-26, FR-44, 5.5–5.6 | Danh sách lọc chi, đời, giới tính, còn sống/đã mất, tìm tên trong họ. Chuẩn hóa `search_name` viết thường, bỏ dấu, đ thành d, có chỉ mục. | “dang an” tìm Đặng An trong A. | Kết quả có Đặng An ở B hoặc đổi tên mà không đổi khóa tìm. | Tự động chuẩn hóa mỗi lần lưu, giới hạn theo họ. |

## Cha mẹ, hôn nhân và đời

| Mã | Nguồn SRS | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc xử lý |
|---|---|---|---|---|---|
| QT-13 | 2.6, 7.4, Bảng 7.7–7.8 | Mọi quan hệ nằm trong cùng họ. Hai đầu phải là hai hồ sơ khác nhau. | An → Bảo trong A. | An → An, An → Dung hoặc An kết hôn với chính mình. | Chặn tự nối bằng 400 `VALID_001`, khác họ bằng 403 `PERM_001`. |
| QT-14 | FR-27, Bảng 7.7, SRS-21 | Vai trò `FATHER` hoặc `MOTHER`, mặc định theo giới tính. Riêng giới tính Khác (`OTHER`) không có mặc định, bắt buộc chọn vai cha hoặc mẹ. Loại `BIOLOGICAL` mặc định, `ADOPTED` nuôi, `STEP` kế. | Ghi Bảo là con nuôi với vai cha. | Gửi loại không có trong CHECK hoặc nhầm nuôi thành ruột. | Thiếu vai khi giới tính là `OTHER` hoặc dữ liệu sai trả 400 `VALID_001`. |
| QT-15 | Bảng 7.7, 5.5 | Một cặp `parent_id, child_id` chưa xóa chỉ tồn tại một lần, kể cả đổi loại. | Hai cặp có hai người con khác nhau. | Lưu hai lần An → Bảo. | Chặn bằng UNIQUE `pair_key`, 409 `CONFLICT_001`. |
| QT-16 | 2.6, 7.4, Bảng 7.7 | Mỗi con tối đa một cha ruột và một mẹ ruột. Nuôi, kế không chiếm suất này. | Bảo có một cha ruột và một cha nuôi. | Bảo có hai mẹ ruột. | Chặn 409 `GEN_001`. UNIQUE `bio_role_key` với con và vai ruột chưa xóa. |
| QT-17 | 2.6, 5.5, 7.4 | Trước khi nối P → C, tìm C trong tổ tiên của P bằng `WITH RECURSIVE` tối đa 30 đời. Không tạo vòng. | Đã An → Bảo, thêm Bảo → Chi. | Đã An → Bảo → Chi, thêm Chi → An. | Chặn 409 `GEN_002`, hoàn tác cả giao dịch. |
| QT-18 | 2.6, Bảng 6.5 | Cha/mẹ phải sinh trước con. | Cha sinh 1970, con sinh 1990. | Cùng ngày sinh hoặc cha sinh sau con. | Chặn 400 `VALID_001`. Không suy diễn ngày khi chỉ có năm. |
| QT-19 | 2.6, Bảng 6.5 | Nếu sinh trước nhưng chênh dưới 15 năm, giao diện cảnh báo và yêu cầu xác nhận. | Chênh 14 năm, xác nhận rồi lưu nếu các kiểm tra khác đạt. | Chặn vĩnh viễn vì chênh 14 năm hoặc cảnh báo khi tròn 15 năm. | Cảnh báo, không có mã lỗi. Hủy thì không gửi. |
| QT-20 | FR-27, 2.6, 7.4, SRS-22 | Một người tối đa một chi. Con chưa có chi theo chi cha/mẹ vừa nối, ưu tiên cha. | Con chưa có chi, cha ở chi 1 và mẹ ở chi 2, chọn chi 1 khi biết cả hai. | Gán cả hai chi hoặc tự thay chi hiện có. | Tự động trong giao dịch. Nếu con đã có chi, giữ nguyên chi đó. Khi nối cha ở chi khác, giao diện nhắc người quản lý đổi sang chi của cha nếu muốn. |
| QT-21 | FR-20, FR-37, Bảng 6.5 | Khi thêm con trai cho người tổ có chọn Lập chi, tạo chi gốc Chi N trong cùng giao dịch. Người con lập chi. | Sau Chi 2, thêm con trai có chọn lập Chi 3. | Nối hai người có sẵn rồi luôn tạo chi mới. | Tự động cho luồng thêm người thân UC19, không áp đặt cho mọi lần nối. |
| QT-22 | FR-31, SRS-23 | Người không có cha mẹ trong họ bắt đầu đời 1. Con tăng một đời theo cha ruột trong họ, nếu không có thì lần lượt theo mẹ ruột, cha mẹ nuôi, cha mẹ kế. Dâu/rể vào họ qua hôn nhân lấy đời của vợ/chồng. | An đời 3, con đời 4, bạn đời vào họ đời 3. | Đặt bạn đời vào họ ở đời 1 chỉ vì thiếu cha mẹ. | Tự động tính lại khi thay đổi quan hệ. |
| QT-23 | FR-28, 7.4, Bảng 7.8 | Tối đa một `MARRIED` mỗi người tại một thời điểm, kiểm tra cả hai vị trí trong giao dịch. | An đã ly hôn rồi lập bản ghi hôn nhân mới. | An còn MARRIED ở vị trí 2, tạo MARRIED khác ở vị trí 1. | Chặn 409 `CONFLICT_001`, kể cả yêu cầu đồng thời. |
| QT-24 | 2.6, FR-28 | Cấm hôn nhân trực hệ, anh chị em ruột và hôn nhân mới cho người đã mất. | Hai người cùng họ còn sống, không trực hệ, không là anh chị em ruột và đều tự do. | Cưới cha với con, hai anh em ruột hoặc người đã mất. | Chặn, không mã riêng. Đề xuất 400 `VALID_001` cho cặp không hợp lệ. |
| QT-25 | FR-28, Bảng 7.8 | Một bên vợ/chồng hoặc người quản lý được chuyển sang `DIVORCED`. Lưu ngày bắt đầu, ngày kết thúc nếu biết. Tái hôn sau ly hôn hoặc góa. | Một bên ghi ly hôn, giữ bản ghi cũ. | Thành viên ngoài cuộc tự ghi ly hôn hoặc mở lại bản ghi góa để tái hôn. | Chặn sai quyền 403 `PERM_001`, sai trạng thái 409 `CONFLICT_001`. |

## Báo mất, ngày giỗ và lịch sự kiện

| Mã | Nguồn SRS | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc xử lý |
|---|---|---|---|---|---|
| QT-26 | FR-29, Bảng 2.11, NFR-27 | Trưởng chi đúng phạm vi, Trưởng họ, Quản trị viên được đánh dấu trực tiếp. Ghi ngày mất, giờ mất và nơi an táng nếu biết. Không thu nguyên nhân. | Trưởng họ ghi ngày mất theo lịch âm. | Thành viên tự đánh dấu trực tiếp hoặc biểu mẫu hỏi bệnh gây mất. | Chặn sai quyền 403 `PERM_001`. Loại trường cấm khỏi cả yêu cầu, phản hồi và nhật ký. |
| QT-27 | 2.6, 7.4, Bảng 7.6 | Khi biết cả hai ngày, `death_date` không trước `birth_date`. | Sinh và mất cùng ngày. | Sinh 1950, mất 1949. | Chặn 400 `VALID_001`, CHECK ở MySQL. |
| QT-28 | FR-29, FR-60–61, 7.4 | Lưu ngày mất dương, `death_lunar_day` 1–30, `death_lunar_month` 1–12 và `death_lunar_leap`. Có ngày dương phải khớp quy đổi. | Mất ngày Tết Việt Nam 21/01/1985, giỗ 1/1 âm không nhuận. | Ghi ngày âm 31, tháng 13 hoặc lệch kết quả quy đổi. | Tự động đổi lịch ở Service, CHECK khoảng. Chặn sai bằng 400 `VALID_001`. |
| QT-29 | FR-29, NFR-23 | Chuyển hôn nhân đang hiệu lực sang `WIDOWED`. Khóa tài khoản gắn nếu có với lý do “Đã mất”. | Giữ DIVORCED cũ, chuyển MARRIED hiện tại, khóa qua auth. | Chuyển mọi hôn nhân trong lịch sử hoặc tạo tài khoản để khóa. | Tự động cùng giao dịch, ghi nhật ký. Auth đóng SSE khi khóa. |
| QT-30 | FR-30, UC11 | Người gửi phải là con ruột có tài khoản đã duyệt, kiểm tra cạnh với cha/mẹ đích. Nhập ngày mất ngay lúc gửi, quy đổi về ngày dương và lưu vào `death_report.death_date`. Chưa sửa `person`. | Bảo có tài khoản, là con ruột của An, báo mất An. | Con nuôi hoặc tài khoản không gắn hồ sơ gửi thay. | Chặn 403 `PERM_001` nếu không đủ quan hệ. |
| QT-31 | FR-30, 5.5, 7.4 | Mỗi người được báo mất có tối đa một `death_report` đang `PENDING`. | Hai con báo đồng thời, chỉ một báo chờ được lưu. | Mỗi con có riêng một báo chờ cho cùng cha. | Chặn trùng 409 `CONFLICT_001` qua cột sinh UNIQUE `pending_key CHAR(36)`. Bằng `person_id` khi `status = PENDING` và `deleted_at IS NULL`, còn lại NULL. |
| QT-32 | FR-30, FR-72, FR-75 | Người xác nhận phải là tài khoản khác đủ điều kiện của con ruột khác, vợ/chồng hoặc anh chị em ruột của người được báo. | Con báo, vợ người được báo xác nhận trong hạn. | Người báo tự xác nhận hoặc người không liên quan xác nhận. | Chặn 403 `PERM_001`. Báo cần xác nhận qua `NotificationCommand`, cập nhật số chờ. |
| QT-33 | FR-30, 6.1, 7.4 | Sau 7 ngày chưa xác nhận, bộ lập lịch đánh dấu hết hạn. Khi xác nhận, đối chiếu người được báo, dòng họ, hạn và trạng thái của chính báo đó. | Gửi 01/12 lúc 08 giờ, chưa xác nhận đến 08/12 cùng giờ thì hết hạn. | Xác nhận ngày thứ tám hoặc đổi hồ sơ ngay khi mới gửi. | Tự động hết hạn. Cập nhật số báo chờ khi kết thúc. Sai trạng thái 409 `CONFLICT_001`. Đổi PENDING thành `CONFIRMED` và áp dụng QT-28–29 với ngày đã báo khi xác nhận trước hạn. Đủ hạn chuyển `EXPIRED`, giữ nguyên hồ sơ. Ghi nhật ký trong giao dịch. |
| QT-34 | FR-59–61, 2.13, 5.5 | Dùng UTC+7, quy đổi 1800–2199. Tổ tiên không rõ năm mất hoặc ngoài khoảng quy đổi chỉ nhập trực tiếp ngày tháng giỗ âm. | Biết giỗ 12/3 âm, không dựng năm mất. | Tự gắn năm 1900 hoặc dùng lịch UTC+8. | Giữ ngày tháng âm, không tự đặt ngày dương hay số lần giỗ. |
| QT-35 | 2.13, FR-62 | Tính giỗ ở tháng chính cùng số, ngày 30 gặp tháng 29 ngày thì dùng ngày 29. | Mất 30/4 nhuận, năm giỗ tháng 4 chính có 29 ngày, lấy 29/4. | Dời giỗ sang tháng nhuận hoặc sang 1/5. | Tự động tính theo năm, giữ nguyên dữ liệu gốc. |
| QT-36 | FR-54, 7.4, Bảng 7.9 | Nếu có `end_at` thì phải sau `start_at`. Thời điểm lưu UTC. | Sự kiện 08–10 giờ cùng ngày. | Kết thúc bằng hoặc trước lúc bắt đầu. | Chặn 400 `VALID_001`, CHECK ở MySQL. |
| QT-37 | FR-64, 7.4, Bảng 7.9 | `ANNIVERSARY` bắt buộc có `memorial_person_id` tham chiếu logic tới người được giỗ. | Tạo giỗ cho An cùng họ. | Tạo giỗ thiếu người được giỗ. | Chặn 400 `VALID_001`, kiểm tra ở Service. |
| QT-38 | FR-64, 7.4, Bảng 7.9 | Mỗi người tối đa một sự kiện giỗ mỗi năm âm khi chưa xóa, UNIQUE `anniversary_key` từ người và năm âm. | Tác vụ chạy lại mà vẫn chỉ có một sự kiện. | Chèn hai sự kiện cùng người cùng năm. | Tự động tránh tạo trùng, xung đột 409 `CONFLICT_001` khi cần phản hồi. |
| QT-39 | FR-58, FR-64, 2.13 | Khi quản lý bật `hold_anniversary`, tạo sự kiện giỗ trước 30 ngày theo chi người được giỗ, nhắc thêm trước 7 ngày. | Lập giỗ chung trong chi khi đã bật. | Tự tạo giỗ cho mọi người đã mất. | Bộ lập lịch xử lý. Không lưu sẵn các ngày giỗ dương chưa thành sự kiện. |

## Toàn vẹn liên module, danh bạ và di sản

| Mã | Nguồn SRS | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc xử lý |
|---|---|---|---|---|---|
| QT-40 | 7.2, 7.4, 5.4 | Khóa ngoại nội bộ dùng `ON DELETE RESTRICT`, không xóa dây chuyền. | `parent_child.child_id` trỏ `person.id` cùng module. | Xóa vật lý hồ sơ kéo theo mất quan hệ. | Chặn ở CSDL, dùng xóa mềm. Không mã riêng. |
| QT-41 | 7.2, 7.4, 5.4 | Tham chiếu khác module là logic, Service kiểm tra bằng Query/Command. | `person.user_id` qua auth, `avatar_media_id` qua community, giỗ qua PersonQuery. | Đặt FK sang users hoặc truy vấn thẳng bảng media từ genealogy. | Kiểm tra tồn tại và phạm vi. Không tìm thấy 404 `NOT_FOUND_001`, sai quyền 403 `PERM_001`. |
| QT-42 | 2.6, 5.4, 7.4, FR-78 | Đổi quan hệ và cập nhật chi, đời, nhật ký trong một giao dịch. Thêm kèm quan hệ, lập chi và báo mất cũng phải nguyên tử. | Nếu ghi nhật ký lỗi thì hoàn tác cả nối và đổi chi. | Đã lưu con nhưng mất cạnh, hoặc đổi quan hệ mà chưa cập nhật chi. | Tự động dùng `@Transactional` và `AuditLogger`. Sự cố trả 500 `SERVER_001`. |
| QT-43 | FR-78, 5.4, 7.3 | Mọi thao tác ghi có nhật ký chỉ thêm gồm người thực hiện, hành động, đối tượng, IP và thời điểm. | Ghi ai xóa mềm hồ sơ nào và lúc nào. | Sửa nhật ký cũ hoặc ghi kèm token. | Tự động ghi trong giao dịch, không mã riêng. |
| QT-44 | 5.5, Bảng 7.6–7.8, NFR-17, SRS-24 | `parent_child` và `marriage` không có `family_id`. Repository nhận `family_id`, nối với `person` ở cả hai đầu quan hệ và lọc theo `person.family_id` ở cả hai đầu. | Lọc qua hai hồ sơ khi đọc marriage. | Chỉ lọc một ID rồi trả hồ sơ ở họ khác. | Chặn 403 `PERM_001`. |
| QT-45 | FR-45, FR-48, 5.6 | Danh bạ dạng thẻ, lọc nghề, tỉnh/thành, đời, chi, nhận không dấu. Trang từ 0, mặc định 20, tối đa 100, có sort. | Chọn Huế bằng “hue”, trang 0, cỡ 20. | Trả 150 bản ghi một trang hoặc lọc để lộ nơi ở của trẻ. | Chặn cỡ sai bằng 400 `VALID_001` theo đề xuất. Trả `page`, `size`, `totalElements`, `totalPages`. |
| QT-46 | FR-46, FR-23, Bảng 2.11 | Khai nghề, chức danh, nơi làm việc, lĩnh vực. Quản lý khai cho hồ sơ chưa gắn trong phạm vi. | An khai nghề của mình. | An đổi nơi làm việc của một thành viên khác. | Chặn 403 `PERM_001`. |
| QT-47 | FR-47, UC10, Bảng 2.11, SRS-25 | Chính chủ khai trường, chuyên ngành, bằng cấp, năm tốt nghiệp. Với hồ sơ chưa gắn tài khoản, Trưởng chi trong phạm vi chi và Trưởng họ trong họ được khai thay. | An sửa năm tốt nghiệp của mình. | Thành viên tự sửa học vấn của người khác. | Chặn 403 `PERM_001` nếu không đủ quyền. |
| QT-48 | FR-49, NFR-20 | Quản lý đúng phạm vi đăng PDF tối đa 10 MB kèm tiêu đề, mô tả, năm. Thành viên xem hoặc tải. Có sửa và xóa mềm. | Trưởng họ đăng PDF thật 8 MB. | Thành viên thường đăng hoặc tệp 11 MB. | Chặn sai quyền 403 `PERM_001`, quá lớn 413 `FILE_001`, sai định dạng 415 `FILE_002`. |
| QT-49 | FR-50 | Thành viên viết chuyện có thể gắn ảnh. Chỉ tác giả sửa, xóa chuyện của mình. | An sửa chuyện An viết. | Bảo xóa chuyện An viết. | Chặn 403 `PERM_001`, xóa mềm. |
| QT-50 | FR-51, NFR-20, 5.5 | Thư viện tổng hợp ảnh bài đăng, sự kiện, chuyện. JPG, PNG, WEBP tối đa 5 MB, kiểm định dạng thật, tải qua API có quyền. | Ảnh PNG 3 MB, lưu tên UUID. | Đổi đuôi tệp lạ thành JPG hoặc lộ đường dẫn volume. | Chặn 413 `FILE_001` hoặc 415 `FILE_002`. Kiểm quyền khi đọc. |
| QT-51 | FR-52, Bảng 2.11 | Quản lý đúng phạm vi vinh danh mỗi người tối đa một lần, ghi lý do. | Vinh danh An vì đóng góp tư liệu. | Vinh danh An lần hai hoặc bỏ lý do. | Chặn trùng 409 `CONFLICT_001`, thiếu lý do 400 `VALID_001`. |
| QT-52 | FR-53, UC12 | Kho lưu trữ tổng hợp tài liệu, ảnh, chuyện, lọc theo loại và năm trong họ. | Chọn ảnh năm 2026 của A. | Lẫn ảnh họ B hoặc vẫn trả chuyện năm 2025. | Tự động lọc tại nguồn. Không mã riêng. |
| QT-53 | NFR-25–29, FR-25 | Cùng chính sách lọc cho chi tiết, danh sách, cây, tra quan hệ, báo cáo, danh bạ. | Trẻ hiện tên, quan hệ, năm sinh với Thành viên. | CSV chứa điện thoại, hoặc trẻ được tính vào thống kê nghề, nơi ở. | Tự động lọc trường, loại trẻ khỏi hai thống kê. Không mã riêng. |

## Sửa hồ sơ bị báo mất nhầm

| Mã | Nguồn | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc cách xử lý |
|---|---|---|---|---|---|
| QT-54 | SRS-08, FR-23, FR-29, FR-78, FR-84, FR-87, Bảng 2.11, SRS-19, SRS-20 | Khi phát hiện báo nhầm, người có quyền xác nhận bỏ đánh dấu trên hồ sơ đã mất. Áp dụng phạm vi FR-29 cho thao tác đặc biệt này, gồm Trưởng chi trong chi và chi con, Trưởng họ trong họ, Quản trị viên hệ thống. Không cấp quyền sửa thay các trường khác của hồ sơ đã gắn. | Trưởng chi xác nhận gỡ báo nhầm trong chi. Gửi đồng thời `isDeceased: false` và `deathDate: null`. Quản trị viên mở lại tài khoản riêng ở trang quản trị. | Gửi riêng một trường, tự mở khóa tài khoản hoặc khôi phục hôn nhân khi người kia đã tái hôn. | Thiếu cặp trường trả 400 `VALID_001`, sai quyền trả 403 `PERM_001`. Khi đủ điều kiện theo SRS-19, đưa hôn nhân về `MARRIED` và xóa `end_date`. Xử lý và ghi nhật ký cùng giao dịch theo QT-43. |

- Tại `PUT /persons/{id}`, kiểm tra trạng thái đã mất và ngày sinh đầy đủ của người còn sống. Nếu thiếu ngày sinh, phải bổ sung theo quyền sửa hồ sơ trước khi hoàn tất. Không suy diễn ngày từ năm sinh.
- Đặt `is_deceased = FALSE`. Xóa ngày mất, giờ mất, nơi an táng, ngày và tháng giỗ âm. Đặt `death_lunar_leap` và `hold_anniversary` về FALSE. Không phát sinh giỗ mới từ hồ sơ đã sửa. Giữ nhật ký báo mất.
- Không tự mở khóa. Sau khi sửa hồ sơ, Quản trị viên thao tác riêng tại trang quản trị qua `DELETE /admin/users/{id}/lock`. Hộp thoại nhắc kiểm tra hồ sơ theo SRS-08.
- Theo SRS-19 và SRS-20, người có quyền theo QT-54 gỡ đánh dấu mất nhầm. Trong cùng giao dịch, chỉ khôi phục hôn nhân đã chuyển sang `WIDOWED` do lần đánh dấu đó. Nếu người kia còn sống và chưa tái hôn, đưa hôn nhân về `MARRIED` và xóa `end_date`. Nếu không đủ điều kiện, giữ nguyên hôn nhân.

## Trưởng họ và tư cách thành viên

| Mã | Nguồn SRS | Nội dung | Ví dụ đúng | Ví dụ sai | Mã lỗi hoặc xử lý |
|---|---|---|---|---|---|
| QT-55 | SRS-17, FR-84, 1.4, Bảng 7.3, 7.4 | Mỗi dòng họ có tối đa một Trưởng họ. Đó là người có tư cách `APPROVED`, vai trò `BRANCH_ADMIN` và `branch_id` là `NULL`. Gán vai trò này mà để trống chi là bổ nhiệm Trưởng họ. | Khi Bảo thay An làm Trưởng họ A, An trở về vai trò Thành viên trong cùng giao dịch. | Giữ cả An và Bảo làm Trưởng họ A sau khi lưu. | Trước khi lưu, hộp thoại ghi rõ “Trưởng họ” và nêu tên người được thay thế nếu có. Tầng Service kiểm tra tính duy nhất, cập nhật cả hai vai trò và ghi nhật ký trong cùng giao dịch. |
| QT-56 | SRS-18, FR-12, FR-84, 7.4 | Tài khoản có vai trò `SYSTEM_ADMIN` không được có bản ghi `member_verification` ở trạng thái `PENDING` hoặc `APPROVED`. Kiểm tra cả khi cấp vai trò Quản trị viên và khi gán tài khoản vào dòng họ. | An hủy yêu cầu gia nhập đang chờ trước khi được cấp quyền Quản trị viên. Bảo được thu hồi quyền Quản trị viên trước khi gia nhập họ A. | Cấp quyền Quản trị viên cho An khi An đang chờ duyệt hoặc đã thuộc họ A. Gán Bảo vào họ A khi Bảo vẫn là Quản trị viên. | Chặn cả hai chiều bằng 409 `CONFLICT_001`. Tài khoản phải rời họ hoặc hủy yêu cầu trước khi được cấp quyền Quản trị viên. Phải thu hồi quyền Quản trị viên trước khi gán tài khoản vào họ. |

## Ai được xem từng trường

Bảng áp dụng cho người xem đã được duyệt trong cùng họ. Cột Thành viên nói về **người khác còn sống, từ 16 tuổi**. Hai cột quản lý chỉ áp dụng trong chi được giao và các chi con hoặc toàn họ tương ứng. Không mở rộng đặc quyền quản lý ra ngoài phạm vi. Cột trẻ và người mất là phép chiếu cho Thành viên theo NFR-26, NFR-27. Cột người đã mất áp dụng từ 16 tuổi theo SRS-27. Trẻ đã mất vẫn áp dụng cột trẻ dưới 16 tuổi. “Có” chỉ áp dụng khi dữ liệu tồn tại. “Không” nghĩa là không trả trường đó. “—” nghĩa là không áp dụng.

| Trường | Thành viên | Trưởng chi | Trưởng họ | Trẻ dưới 16 | Người đã mất | Nguồn |
|---|---|---|---|---|---|---|
| Họ tên | Có | Có | Có | Có | Có | NFR-25–27 |
| Năm sinh | Có | Có | Có | Có | Có | NFR-25–27 |
| Ngày sinh đầy đủ, kể cả âm | Không | Có | Có | Không | Không | NFR-25–26 |
| Quan hệ cha mẹ, vợ/chồng, con | Có | Có | Có | Có | Có trên cây | FR-25, NFR-25–26, 4.4 |
| Điện thoại tài khoản | Không | Có | Có | Không | Không | NFR-25, Bảng 7.2 |
| Email tài khoản | Không | Có | Có | Không | Không | NFR-25, Bảng 7.2 |
| Tỉnh/thành nơi ở | Có | Có | Có | Không | Không | NFR-25–27, SRS-27 |
| Địa chỉ chi tiết | Không | Có | Có | Không | Không | NFR-25–26 |
| Giới tính | Có trên cây | Có | Có | Không | Có | 4.4, Bảng 4.3, SRS-27 |
| Nơi sinh | Không | Có | Có | Không | Không | FR-22, NFR-25, SRS-26, SRS-27 |
| Chi | Có theo màn hình | Có | Có | Không | Lịch giỗ | FR-25, FR-62 |
| Đời | Có theo màn hình | Có | Có | Không | Lịch giỗ | FR-25, FR-62 |
| Ảnh đại diện | Có trên cây | Có | Có | Không | Có | Bảng 4.3, NFR-26, SRS-27 |
| Ghi chú | Không | Có | Có | Không | Không | FR-22, NFR-25, SRS-26, SRS-27 |
| Nghề nghiệp | Có | Có | Có | Không | Không | FR-46, NFR-25, SRS-26, SRS-27 |
| Chức danh | Có | Có | Có | Không | Không | FR-46, NFR-25, SRS-26, SRS-27 |
| Nơi làm việc | Có | Có | Có | Không | Không | FR-46, NFR-25, SRS-26, SRS-27 |
| Lĩnh vực | Có | Có | Có | Không | Không | FR-46, NFR-25, SRS-26, SRS-27 |
| Trường học | Có | Có | Có | Không | Không | FR-47, NFR-25, SRS-26, SRS-27 |
| Chuyên ngành | Có | Có | Có | Không | Không | FR-47, NFR-25, SRS-26, SRS-27 |
| Bằng cấp | Có | Có | Có | Không | Không | FR-47, NFR-25, SRS-26, SRS-27 |
| Năm tốt nghiệp | Có | Có | Có | Không | Không | FR-47, NFR-25, SRS-26, SRS-27 |
| Ngày mất | — | Có nếu mất | Có nếu mất | Không | Có nếu biết | NFR-27 |
| Giờ mất | — | Có nếu mất | Có nếu mất | Không | Không | FR-29, NFR-27, SRS-27 |
| Ngày, tháng giỗ âm và cờ nhuận | — | Có nếu mất | Có nếu mất | Không | Theo lịch giỗ | FR-61–62, 4.4 |
| Nơi an táng | — | Có nếu mất | Có nếu mất | Không | Có | NFR-27 |
| Nguyên nhân mất | Không thu | Không thu | Không thu | Không thu | Không thu | FR-29, NFR-27 |

**Giới hạn khi các quy tắc giao nhau**

- Theo SRS-27, trẻ dưới 16 tuổi đã mất vẫn áp dụng NFR-26. Thành viên chỉ thấy họ tên, quan hệ và năm sinh. Trưởng chi và Trưởng họ xem đủ trong phạm vi quản lý. Người đã mất từ 16 tuổi hiển thị thêm giới tính và ảnh đại diện ngoài các trường theo NFR-27, các trường khác trên hồ sơ bị ẩn.
- Hồ sơ đăng nhập `profile.html` theo FR-09 khác với `person.html` theo FR-25. Không chép thông tin liên hệ vào bảng `person`. Quyền đọc không tự cấp quyền sửa.
- NFR-29 loại thông tin liên hệ và địa chỉ chi tiết khỏi PDF, CSV cả khi người xuất có quyền quản lý. Không trả trường ẩn trong dữ liệu lồng nhau hoặc cho phép suy ra qua sắp xếp, số đếm ngoài phạm vi quyền.
- FR-26 cho phép Thành viên lọc giới tính, chi, đời và tình trạng của người từ 16 tuổi, kể cả người đã mất. Loại trẻ dưới 16 tuổi trước khi đếm và phân trang cho các bộ lọc này. Phản hồi vẫn che trường theo NFR-25 đến NFR-27.

## Đối chiếu từng dòng mục 7.4

| Thứ tự trong SRS | Quy tắc để kiểm tra | Điểm kiểm tra |
|---|---|---|
| 1 | QT-40, QT-41 | RESTRICT nội bộ, tham chiếu logic liên module |
| 2 | QT-13, QT-44 | Cùng họ, hai đầu khác nhau |
| 3 | QT-15, QT-16 | Tính duy nhất của cặp và vai trò ruột |
| 4 | QT-17 | Không vòng tổ tiên |
| 5 | QT-23 | Một hôn nhân đang hiệu lực |
| 6 | QT-02 đến QT-04, QT-56 | Mỗi tài khoản có tối đa một tư cách đang chờ hoặc đã duyệt. Quản trị viên không có tư cách nào trong hai trạng thái này. Hồ sơ và tài khoản gắn một đối một nếu có. |
| 7 | QT-55 | Mỗi dòng họ có tối đa một Trưởng họ. Kiểm tra tại tầng Service trong cùng giao dịch khi thay Trưởng họ. |
| 8 | QT-30 đến QT-33 | Một báo chờ trên mỗi người được báo |
| 9 | QT-27, QT-36 | Ngày mất và thời điểm kết thúc sự kiện |
| 10 | QT-28, QT-34 | Miền ngày tháng âm và sự khớp ngày dương |
| 11 | QT-37, QT-38 | Người được giỗ và năm âm duy nhất |
| 12 | QT-20, QT-22, QT-42, QT-43 | Thay đổi quan hệ, chi, đời và nhật ký cùng giao dịch |
