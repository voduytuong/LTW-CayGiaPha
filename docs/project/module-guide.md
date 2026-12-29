# Hướng dẫn viết một module backend

Module mẫu: **cấu hình hệ thống** (`GET`, `PATCH /api/v1/admin/configs`, FR-87) trong `modules/auth`. Mở các tệp dưới đây theo thứ tự, rồi làm module của mình giống vậy. Quy ước đầy đủ ở [CONTRIBUTING.md](../../CONTRIBUTING.md) mục 3, 4.

| Bước | Tệp mẫu | Điều cần nhớ |
|---|---|---|
| 1. Entity | `entity/SystemConfig.java` | Kế thừa `BaseEntity`: mã, thời gian, người ghi tự điền. Đổi dữ liệu bằng hàm có tên nghiệp vụ (`changeValue`), không mở setter |
| 2. Repository | `repository/SystemConfigRepository.java` | Truy vấn nào cũng lọc `deletedAt is null`. Bảng thuộc dòng họ thì hàm nào cũng nhận `familyId` |
| 3. DTO | `dto/ConfigUpdateRequest.java`, `dto/ConfigResponse.java` | `record`. Mỗi ràng buộc ghi `message` tiếng Việt, câu này hiện thẳng dưới ô nhập |
| 4. Service | `service/ConfigService.java` | Theo đúng thứ tự: kiểm tra quyền, kiểm tra dữ liệu, ghi, ghi nhật ký. Hàm ghi có `@Transactional` |
| 5. Controller | `controller/AdminConfigController.java` | Chỉ nhận yêu cầu và gọi Service. Tên hàm trùng `operationId` trong `docs/openapi/` |
| 6. Interface cho module khác | `api/ConfigQuery.java` | Module khác chỉ gọi qua `api/`, không gọi Service, Repository, Entity |
| 7. Kiểm thử | `ConfigServiceTest`, `AdminApiIntegrationTest` | Viết trước khi viết mã. Có ca sai quyền và ca dữ liệu sai |

## Dùng phần chung

```java
// Kiểm tra quyền: dòng đầu tiên của hàm trong Service. Không được phép thì tự ném lỗi.
permissionGuard.requireMember(familyId);              // người trong họ
permissionGuard.requireManager(familyId, branchId);   // Trưởng họ, hoặc Trưởng chi của chi này
permissionGuard.requireFamilyAdmin(familyId);         // chỉ Trưởng họ
permissionGuard.requireSystemAdmin();                 // Quản trị viên

// Người đang gọi
UUID userId = CurrentUser.require().userId();

// Báo lỗi: ném ApiException, không tự tạo phản hồi lỗi
throw new ApiException(ErrorCode.NOT_FOUND_001);
throw ApiException.invalidField("endAt", "Phải sau thời gian bắt đầu");   // 400, hiện dưới ô endAt

// Ghi nhật ký: gọi trong cùng @Transactional với thao tác ghi, gọi ngoài giao dịch sẽ báo lỗi
auditLogger.log(AuditAction.CONFIG_CHANGED, "SYSTEM_CONFIG", config.getId(), familyId, Map.of("key", key));

// Trả kết quả
return ApiResponse.ok(data);          // một đối tượng
return PageResponse.of(page);         // danh sách phân trang, page là Page<DTO>
ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(data));   // tạo mới trả 201
```

- Người chưa được duyệt vào dòng họ nào nhận `PERM_002`; người của dòng họ khác hoặc không đủ vai trò nhận `PERM_001`. Quản trị viên qua được cả bốn hàm (SRS-07).
- `requireManager` không tự kiểm tra chi có thuộc dòng họ hay không: đọc chi theo cả `familyId` và `branchId` trước khi gọi.
- Cần giờ hiện tại thì nhận `Clock` qua hàm dựng, không gọi `Instant.now()`, để kiểm thử đặt được thời điểm.
- Tìm tên không dấu: lưu `TextNormalizer.toSearchName(fullName)` vào cột `search_name`, và chuẩn hóa từ khóa bằng đúng hàm đó.
- Không ghi mật khẩu, token, mã đặt lại vào log hoặc `detail` của nhật ký.
- Phía giao diện gọi API bằng `api.get`, `api.getPage`, `api.post`... trong `core/api.js`; cách dùng ghi ở đầu tệp.
- Ảnh và tệp phải đăng nhập mới xem được nên không đặt thẳng vào `<img src>`: lấy bằng `api.getBlob(media.url)` rồi `URL.createObjectURL`.

## Chạy và kiểm thử trên máy

Kiểm thử tích hợp cần MySQL đang chạy. Dùng cơ sở dữ liệu riêng `giapha_test` để không lẫn với dữ liệu đang xem; tạo một lần:

```bash
docker compose exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "CREATE DATABASE giapha_test; GRANT ALL ON giapha_test.* TO \"$MYSQL_USER\"@\"%\""'
```

Đặt biến môi trường (trong IDE hoặc Git Bash), rồi chạy trong thư mục `backend/`:

```bash
export DB_URL='jdbc:mysql://localhost:3307/giapha_test?connectionTimeZone=UTC'
export FLYWAY_LOCATIONS='filesystem:../db/migration'
export MYSQL_USER=... MYSQL_PASSWORD=... JWT_SECRET=...    # giống tệp .env của bạn
mvn verify
```

Kiểm thử API dùng chú thích `@IntegrationTest`: chạy cả ứng dụng với MySQL thật và tự hoàn tác sau mỗi ca. Giả lập người đăng nhập bằng `TestLogin`:

```java
mvc.perform(get("/api/v1/admin/configs").with(TestLogin.as(userId, "MEMBER")))
        .andExpect(status().isForbidden());
```

Migration V1 đến V5 đã gộp thì không sửa. Mọi bảng dùng `DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci`, vì khóa ngoại nối hai bảng khác collation sẽ bị MySQL từ chối.
