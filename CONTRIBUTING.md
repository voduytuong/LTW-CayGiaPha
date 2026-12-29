# Quy ước làm việc của nhóm

Tài liệu này áp dụng cho cả 6 thành viên, từ tuần 1 đến tuần 5. Đọc hết một lần trước khi mở PR đầu tiên, rồi đánh dấu ở [mục 10](#10-xác-nhận-đã-đọc).

Tên bảng, API, mã FR và mã lỗi lấy theo Tài liệu đặc tả yêu cầu (SRS), bản Backend Java Spring Boot. Thấy SRS thiếu hoặc mâu thuẫn thì ghi vào [docs/requirements/srs-issues.md](docs/requirements/srs-issues.md), không tự sửa SRS.

## 1. Làm một việc từ đầu đến cuối

```bash
git switch main
git pull
git switch -c feature/lan-w2-persons        # nhánh riêng, tạo từ main mới nhất

# ... viết mã, chạy kiểm thử ...

git add <các tệp của việc này>
git commit -m "feat(genealogy): thêm thành viên có kiểm tra ngày sinh (FR-22)"
git push -u origin feature/lan-w2-persons   # rồi mở PR vào main trên GitHub
```

Ba điều không được làm:

- Không đẩy thẳng lên `main`.
- Không tự gộp PR khi chưa có người khác duyệt.
- Không đưa lên GitHub: tệp `.env`, khóa bí mật, thư mục `target/`, tệp nén, dữ liệu cá nhân thật của người trong họ.

## 2. Đặt tên

| Đối tượng | Quy tắc | Ví dụ |
|---|---|---|
| Bảng, cột CSDL | `snake_case`, số ít (riêng `users` giữ số nhiều) | `parent_child`, `birth_date` |
| Trường JSON | `camelCase` | `fullName`, `birthDate` |
| Đường dẫn API | Danh từ số nhiều, chữ thường, nối bằng gạch ngang | `/api/v1/join-requests` |
| Gói Java | `com.giapha.modules.<module>.<lớp>`, chữ thường | `com.giapha.modules.auth.service` |
| Lớp Java | `PascalCase`, hậu tố theo vai trò | `UserController`, `UserService`, `UserRepository` |
| DTO | `record`, hậu tố `Request` hoặc `Response` | `RegisterRequest`, `UserProfileResponse` |
| Interface cho module khác gọi | `XxxQuery` để đọc, `XxxCommand` để ghi | `MembershipQuery`, `UserCommand` |
| Lớp kiểm thử | Tên lớp gốc + `Test`; kiểm thử API là `...IntegrationTest` | `AuthServiceTest`, `AuthApiIntegrationTest` |
| Hằng số, mã nhật ký, trạng thái | `UPPER_SNAKE_CASE` | `LOGIN_FAILED`, `ACTIVE` |
| Trang giao diện | HTML, JS, CSS cùng tên, nối bằng gạch ngang | `join-family.html`, `join-family.js`, `join-family.css` |
| Tệp migration | `V<số>__<nội dung>.sql`, hai dấu gạch dưới | `V1__auth.sql` |
| Sơ đồ | `uc-`, `act-`, `seq-`, `state-`, `erd-`, `class-` + tên luồng; `flow-` + tên thuật toán. Sơ đồ chung giữ tên trơn: `component`, `deployment`, `sitemap` | `seq-login.drawio`, `flow-lca.drawio`, `deployment.drawio` |

Tên biến, hàm, lớp viết bằng tiếng Anh. Chú thích trong mã và tài liệu viết bằng tiếng Việt.

## 3. Cấu trúc module backend

Sơ đồ tổng thể: [component.png](docs/diagrams/architecture/component.png).

```
backend/src/main/java/com/giapha/
├── common/            phần dùng chung: security, audit, exception, web, calendar, config, util
└── modules/
    └── auth/          mỗi module là một gói riêng
        ├── api/           interface XxxQuery, XxxCommand cho module khác gọi
        ├── controller/    nhận yêu cầu, kiểm tra dữ liệu vào, trả kết quả
        ├── service/       toàn bộ nghiệp vụ, kiểm tra quyền, giao dịch, nhật ký
        ├── repository/    chỉ truy cập cơ sở dữ liệu
        ├── entity/        lớp JPA, kế thừa BaseEntity
        └── dto/           record có Bean Validation
```

Quy tắc bắt buộc:

1. **Đi đúng lớp:** Controller → Service → Repository. Controller không gọi Repository.
2. **Module chỉ gọi nhau qua `api/`.** Không dùng Service, Repository, Entity và không truy vấn bảng của module khác.
3. **Controller không trả Entity.** Đổi sang DTO trước khi trả.
4. **Kiểm tra quyền ở Service** bằng `PermissionGuard`. Truy vấn danh sách, tìm kiếm phải lọc theo `family_id` đã được kiểm tra quyền. Với một bản ghi, đọc theo `id` rồi kiểm tra quyền theo `family_id` (và chi) của chính bản ghi đó trước khi trả hoặc sửa; không dùng `family_id` do trình duyệt gửi lên (mẫu: `BranchService`).
5. **Ghi nhiều bảng thì bọc trong một `@Transactional`.** Mỗi thao tác ghi gọi `AuditLogger` trong cùng giao dịch.
6. **Lỗi nghiệp vụ ném `ApiException`** kèm mã lỗi. Không tự tạo phản hồi lỗi trong Controller.
7. **Muốn báo cho người dùng thì gọi `NotificationCommand`.** Không module nào tự mở kết nối SSE.

Ví dụ: module genealogy cần biết người gọi thuộc dòng họ nào.

```java
// Đúng: hỏi qua interface của module auth
private final MembershipQuery membershipQuery;

// Sai: đọc thẳng bảng member_verification của module auth
private final MemberVerificationRepository memberVerificationRepository;
```

## 4. API và giao diện

Mọi API trả một trong hai dạng:

```json
{ "success": true, "data": { "id": "...", "fullName": "Nguyễn Văn An" } }
```

```json
{ "success": false, "error": { "code": "VALID_001", "message": "Dữ liệu không hợp lệ", "details": { "email": "Email không đúng định dạng" } } }
```

- `details` là đối tượng "tên trường: câu báo lỗi", bằng `null` khi lỗi không gắn với trường nào.
- Danh sách có phân trang trả thêm `page`, `size`, `totalElements`, `totalPages`. Tham số `page` bắt đầu từ 0, `size` mặc định 20, tối đa 100.
- Mã lỗi lấy theo Bảng 5.4 của SRS. Cần mã mới thì báo Người 6.
- Sửa API thì sửa tệp trong [docs/openapi/](docs/openapi/) trong cùng PR. Hợp đồng viết trước, mã viết sau.
- Sau tuần 1, đổi API (đường dẫn, tham số, dạng dữ liệu, mã lỗi) phải báo Người 6 trước, vì kiểm thử và giao diện của người khác đang dựa vào hợp đồng cũ.

Phía giao diện:

- Mọi lời gọi API đi qua `assets/js/core/api.js`. Không gọi `fetch` trực tiếp trong trang.
- Đưa dữ liệu vào trang bằng `textContent` hoặc tạo phần tử DOM. Không ghép chuỗi HTML từ dữ liệu người dùng.
- Màu, cỡ chữ, khoảng cách dùng biến trong `tokens.css`. Không viết mã màu trong từng trang.

## 5. Cơ sở dữ liệu

- Bảng nghiệp vụ có đủ cột chuẩn: `id` (UUID, `CHAR(36)`), `created_at`, `updated_at`, `created_by`, `updated_by`, `deleted_at`. Riêng `audit_log` chỉ thêm, không sửa, không xóa.
- Xóa là xóa mềm. Thời gian lưu theo giờ UTC.
- Mọi thay đổi cấu trúc viết thành tệp migration, không sửa tay trên CSDL.
- **Migration đã gộp vào `main` thì không sửa.** Từ tuần 3, cần đổi bảng thì viết tệp mới `V6__...`, `V7__...` và báo số thứ tự lên nhóm trước.
- Đổi tên bảng hoặc cột sau tuần 1 phải báo Người 2.

## 6. Bảo mật

- Không ghi mật khẩu, token, mã đặt lại mật khẩu vào log, nhật ký hay phản hồi API.
- Khóa bí mật chỉ nằm trong `.env`. Thêm biến mới thì thêm tên biến (không có giá trị thật) vào `.env.example`.
- Dữ liệu mẫu và ảnh chụp màn hình dùng tên giả.
- API đọc hoặc sửa dữ liệu dòng họ phải có kiểm thử "người của dòng họ A không vào được dữ liệu dòng họ B".

## 7. Sơ đồ và tài liệu

- Vẽ bằng draw.io theo UML 2. Mỗi sơ đồ lưu hai tệp cùng tên: `.drawio` để sửa và `.png` để chèn báo cáo, chiều rộng từ 1600 px.
- Nền trắng, chữ đen, phông Arial, vừa một trang A4. Góc dưới ghi mã FR hoặc UC. Quá lớn thì tách thành nhiều sơ đồ, không thu nhỏ chữ.
- Tên bảng, lớp, API, mã lỗi, tác nhân trong sơ đồ phải trùng với SRS.
- Sơ đồ sequence vẽ đủ các tầng theo thứ tự: Trang HTML → Nginx → JwtAuthenticationFilter → Controller → Service → Repository → MySQL.
- Sửa `.drawio` thì xuất lại `.png` trong cùng PR.
- Mọi tài liệu để trong `docs/`, không gửi bản rời qua chat.

## 8. Nhánh và commit

| Nhánh | Dùng để | Ai gộp vào |
|---|---|---|
| `main` | Bản chung duy nhất, luôn phải chạy được; có tag cuối mỗi tuần (`docs-w1`, `w2`, `w3`...) | Người 1, sau khi PR được duyệt |
| `docs/<ten>-w<tuần>-<việc>` | Sơ đồ, tài liệu | Mở PR vào `main` |
| `feature/<ten>-w<tuần>-<việc>` | Chức năng | Mở PR vào `main` |
| `fix/<ten>-w<tuần>-<việc>` | Sửa lỗi | Mở PR vào `main` |

`<ten>` là tên người làm, viết không dấu. Ví dụ: `docs/lan-w1-auth`, `feature/lan-w2-core`, `fix/lan-w5-login-lock`.

Mỗi nhánh làm một việc và nên gộp trong 1 đến 3 ngày. Nhánh cũ hơn `main` thì cập nhật trước khi xin duyệt:

```bash
git fetch origin
git merge origin/main
```

Commit viết theo mẫu `<loại>(<phạm vi>): <đã làm gì> (<mã FR nếu có>)`:

| Loại | Dùng khi | Ví dụ |
|---|---|---|
| `feat` | Thêm chức năng | `feat(auth): đăng nhập có giới hạn 5 lần mỗi phút (FR-02, FR-06)` |
| `fix` | Sửa lỗi | `fix(tree): thẻ vợ chồng bị chồng lên nhau khi mở nhánh` |
| `docs` | Tài liệu, sơ đồ | `docs(auth): sequence đăng nhập và làm mới token (FR-02, FR-03)` |
| `test` | Kiểm thử | `test(genealogy): kiểm tra vòng lặp cha mẹ - con (FR-27)` |
| `refactor` | Sửa mã, không đổi chức năng | `refactor(events): tách phần tính ngày giỗ` |
| `chore` | Cấu hình, build, CI | `chore(docker): thêm volume backups` |

Không dùng tên commit như "update", "sửa lại", "final".

## 9. Pull request

Tiêu đề PR viết như commit. Sao chép mẫu dưới đây vào phần mô tả:

```markdown
## Đã làm
- Sequence đăng nhập, làm mới token, kiểm tra quyền

## Phủ yêu cầu
FR-02, FR-03, FR-06, FR-08

## Cách kiểm tra
1. Mở docs/diagrams/sequence/seq-login.png
2. Đối chiếu mã lỗi với Bảng 5.4 của SRS

## Còn thiếu hoặc cần chú ý
- Chờ nhóm chốt SRS-05 trong srs-issues.md

## Tự kiểm tra
- [ ] Nhánh đã cập nhật từ main mới nhất
- [ ] Mã biên dịch được, kiểm thử đạt (hoặc PR chỉ có tài liệu)
- [ ] Tên bảng, cột, API, mã lỗi trùng SRS
- [ ] Đã cập nhật OpenAPI, sơ đồ, README nếu có thay đổi liên quan
- [ ] Không có .env, khóa bí mật, dữ liệu cá nhân thật
```

Quy trình duyệt:

1. Gắn ít nhất 1 người khác duyệt. PR đụng phần dùng chung thì gắn người giữ phần đó (bảng dưới).
2. Người duyệt phản hồi trong ngày, đọc mã và chạy thử theo "Cách kiểm tra".
3. Có góp ý thì sửa trên cùng nhánh rồi đẩy tiếp, không mở PR mới.
4. CI xanh và có người duyệt thì Người 1 bấm **Squash and merge**, sau đó xóa nhánh.
5. PR nên dưới 400 dòng mã. Lớn hơn thì tách.

| Phần dùng chung | Người giữ |
|---|---|
| `common/` (trừ `calendar`), `api.js`, `auth.js`, `guard.js`, `CONTRIBUTING.md` | Người 1 (Tường) |
| `db/migration/`, ERD đầy đủ, dữ liệu mẫu | Người 2 (Quân) |
| Quy tắc nghiệp vụ, quyền riêng tư | Người 3 (Minh Hiếu) |
| CSS chung, `layout.js`, `ui.js` | Người 4 (Khôi) |
| `common/calendar`, Docker, Nginx, CI, README | Người 5 (Thùy Dương) |
| `common.yaml`, `realtime.js`, tải tệp, Test Plan | Người 6 (Thái Sơn) |

Cần đổi phần người khác giữ thì nhắn người đó trước, không tự sửa. Trễ hạn thì báo nhóm ngay để mọi người tính.

## 10. Xác nhận đã đọc

Mỗi người tự đánh dấu dòng của mình:

- [x] Người 1 (Tường)
- [x] Người 2 (Quân)
- [x] Người 3 (Minh Hiếu)
- [x] Người 4 (Khôi)
- [x] Người 5 (Thùy Dương)
- [x] Người 6 (Thái Sơn)
