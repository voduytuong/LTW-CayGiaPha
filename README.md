# Đề Tài Dự Án: Website Cây Gia Phả Tương Tác

## 1. Tên Dự Án / Project Names

* **Tiếng Anh (English Name):** Interactive Family Tree Website – A Web Platform for Digitizing Family Genealogies and Connecting Vietnamese Clans
* **Tiếng Việt (Vietnamese Name):** Website cây gia phả tương tác – Nền tảng số hóa gia phả và gắn kết dòng họ Việt Nam
* **Môn học (Course):** Lập Trình Web – Nhóm 2
* **Giảng viên hướng dẫn (Supervisor):** Trần Thịnh Mạnh Đức

> **Trạng thái / Status:** Sprint 2/5 (27/12 – 31/12/2026). Cả hệ thống chạy bằng một lệnh `docker compose up -d --build`; chức năng đang được bổ sung theo bảng phân công.

---

## 2. Nội Dung Đề Xuất Chính / Main Proposal Content

### a) Bối Cảnh & Đặt Vấn Đề / Context & Problem Statement

#### Tiếng Việt
* **Gia phả – truyền thống văn hóa của người Việt:** Gia phả ghi lại nguồn gốc, thế thứ và công đức của tổ tiên qua nhiều đời. Tuy nhiên, phần lớn gia phả hiện nay vẫn được ghi trên giấy (chữ Hán Nôm hoặc chữ Quốc ngữ), chỉ có một hoặc vài bản do trưởng họ lưu giữ.
* **Hạn chế của gia phả giấy:** Dễ hư hỏng, thất lạc; khó cập nhật khi có thành viên mới; con cháu sinh sống ở xa hoặc ở nước ngoài khó tiếp cận; việc tra cứu quan hệ họ hàng nhiều đời mất nhiều thời gian.
* **Cách xưng hô ngày càng khó với thế hệ trẻ:** Cách gọi họ hàng theo văn hóa Việt (nội, ngoại, bác, chú, cô, cậu, dì, dâu, rể...) phụ thuộc vào vai vế và bên nội hay bên ngoại, nên người trẻ thường không biết gọi thế nào cho đúng.
* **Hoạt động dòng họ rời rạc:** Giỗ chạp, họp họ chủ yếu được báo qua điện thoại hoặc các nhóm nhắn tin rời rạc, dễ bỏ sót. Ngày giỗ tính theo âm lịch Việt Nam (có tháng nhuận) nên mỗi năm rơi vào một ngày dương lịch khác nhau.
* **Yêu cầu về quyền riêng tư:** Gia phả chứa nhiều dữ liệu cá nhân (họ tên, ngày sinh, quan hệ gia đình, nơi ở), phải được bảo vệ theo Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15. Dữ liệu của mỗi dòng họ phải được tách biệt.
* **Giải pháp đề xuất:** Nhóm xây dựng **Website cây gia phả tương tác**, một nền tảng web miễn phí dùng chung cho nhiều dòng họ. Mỗi dòng họ có không gian riêng; người thân gia nhập bằng mã dòng họ hoặc mã chi và được Trưởng họ, Trưởng chi duyệt. Website hiển thị cây nhiều đời dạng sơ đồ tương tác, trả lời câu hỏi "A là gì của B", tự quy đổi ngày giỗ âm lịch, đồng thời có bảng tin, sự kiện, kho di sản và thông báo tức thời.

#### English
* **Genealogy as a Vietnamese Cultural Tradition:** A family genealogy (gia phả) records the origin, generations and merits of ancestors over many generations. However, most genealogies today are still kept on paper (in Han Nom or modern Vietnamese script), with only one or a few copies held by the clan head.
* **Limitations of Paper Genealogies:** Paper records are easily damaged or lost, hard to update when new members are born, and hard to access for descendants who live far away or abroad. Looking up kinship across many generations also takes a lot of time.
* **Kinship Terms Are Hard for Young People:** Vietnamese kinship terms (nội, ngoại, bác, chú, cô, cậu, dì, dâu, rể...) depend on seniority and on the paternal or maternal side, so younger generations often do not know the correct way to address relatives.
* **Fragmented Clan Activities:** Death anniversaries and clan meetings are mostly announced by phone or in scattered chat groups, so people easily miss them. Death anniversaries follow the Vietnamese lunar calendar (with leap months), so each year they fall on a different solar date.
* **Privacy Requirements:** Genealogies contain a lot of personal data (full names, dates of birth, family relationships, places of residence). This data must be protected under Vietnam's Personal Data Protection Law No. 91/2025/QH15, and each clan's data must be kept separate.
* **Proposed Solution:** We build the **Interactive Family Tree Website**, a free web platform shared by many clans. Each clan has its own private space; relatives join with a clan code or branch code and are approved by the Clan Head or a Branch Head. The website shows a multi-generation family tree as an interactive diagram, answers "how is A related to B", converts lunar death anniversaries automatically, and provides a news feed, events, a heritage archive and real-time notifications.

---

### b) Giải Pháp Đề Xuất / Proposed Solutions

Hệ thống gồm 10 phân hệ chức năng:

1. **Account & Security (Tài khoản và bảo mật):** Đăng ký, đăng nhập bằng JWT, làm mới phiên, đăng xuất, đổi mật khẩu, đặt lại mật khẩu bằng mã dùng một lần, phân quyền theo vai trò, giới hạn đăng nhập sai.
2. **Clans & Branches (Dòng họ và chi họ):** Tạo, sửa dòng họ; chi họ nhiều cấp, lập chi tự động; mã dòng họ, mã chi; xin gia nhập và duyệt; bổ nhiệm trưởng chi; gắn, thay tài khoản cho hồ sơ.
3. **Members & Relationships (Thành viên và quan hệ):** Thêm, sửa, xóa mềm thành viên; quan hệ cha mẹ - con (ruột, nuôi, kế); hôn nhân, ly hôn, tái hôn; báo mất theo hai luồng; tự tính đời.
4. **Family Tree & Kinship Terms (Cây gia phả và xưng hô):** Cây tương tác, tải dần theo nhánh, thêm người thân ngay trên cây; tra cứu "A là gì của B" theo văn hóa Việt và làm nổi bật đường quan hệ.
5. **Clan Heritage (Di sản dòng họ):** Tài liệu lịch sử (PDF), câu chuyện gia đình, thư viện ảnh, người tiêu biểu, kho lưu trữ số.
6. **Member Directory (Danh bạ thành viên):** Hồ sơ nghề nghiệp, học vấn; tìm và lọc theo nghề nghiệp, nơi ở, đời; tìm kiếm không dấu.
7. **Events & Lunar Calendar (Sự kiện và lịch âm):** Tạo sự kiện, đăng ký tham dự, điểm danh, ảnh sự kiện, nhắc lịch; lịch âm dương, ngày giỗ âm lịch tự quy đổi sang dương lịch hằng năm, tự tạo sự kiện giỗ.
8. **Community & Notifications (Cộng đồng và thông báo):** Bảng tin có chọn người xem, bình luận, cảm xúc, thông báo dòng họ có ghim, báo cáo vi phạm, chuông thông báo cập nhật tức thời.
9. **Statistics & Reports (Thống kê và báo cáo):** Thống kê nhân khẩu, theo đời, hoạt động cộng đồng, sự kiện; xuất tệp CSV và báo cáo PDF.
10. **System Administration (Quản trị hệ thống):** Quản lý người dùng, kiểm duyệt nội dung, nhật ký kiểm toán, sao lưu và khôi phục, cấu hình hệ thống.

**Kiến trúc & công nghệ / Architecture & Technology:** kiến trúc ba tầng. Nginx phục vụ giao diện và chuyển `/api/v1` sang backend; backend là một khối chia module (modular monolith) gồm phần dùng chung `common/` và 7 module `auth`, `genealogy`, `heritage`, `directory`, `events`, `community`, `dashboard`. Một yêu cầu đi qua: Nginx → `JwtAuthenticationFilter` → Controller → Service → Repository → MySQL.

| Thành Phần (Component) | Công Nghệ (Technology) |
| :--- | :--- |
| **Frontend** | HTML5, CSS3, JavaScript ES modules, Fetch API (không framework, không bước build); dagre vẽ cây, Chart.js 4, icon Lucide, phông Inter |
| **Backend** | Java 17, Spring Boot 3.3 (Web, Security, Data JPA, Validation, Actuator, Scheduling), Maven; JWT (JJWT), BCrypt; Apache PDFBox |
| **Real-time** | Server-Sent Events: `EventSource` ở trình duyệt, `SseEmitter` ở máy chủ |
| **Lunar Calendar** | Lớp `LunarCalendar` tự viết theo thuật toán thiên văn của Hồ Ngọc Đức, giờ Việt Nam (UTC+7) |
| **Database** | MySQL 8.4 (utf8mb4), migration bằng Flyway |
| **API** | REST `/api/v1`, hợp đồng OpenAPI 3 viết tay, Swagger UI |
| **DevOps** | Docker Compose (`mysql`, `backend`, `nginx`), Nginx 1.27, GitHub Actions |
| **Testing** | JUnit 5, Mockito, Spring Boot Test trên MySQL thật |

---

### c) Yêu Cầu Chức Năng / Functional Requirements

SRS có 88 yêu cầu chức năng (FR-01 đến FR-88). Phần dưới đây viết 30 use case (UC01 đến UC30) dưới dạng user story. Tác nhân cấp dưới thực hiện được mọi use case của tác nhân cấp trên nó, ví dụ Trưởng chi làm được mọi use case của Thành viên.

#### 1) Khách (Guest)
* **UC01:** As a Guest, I want to register an account with my email, password and date of birth, so that I can create or join a clan.
  *(Là Khách, tôi muốn đăng ký tài khoản bằng email, mật khẩu và ngày sinh để có thể tạo hoặc gia nhập dòng họ.)*
* **UC02:** As a Guest or signed-in user, I want to log in and log out, so that I can access my clan's space securely.
  *(Là Khách hoặc người dùng, tôi muốn đăng nhập, đăng xuất để vào không gian dòng họ một cách an toàn.)*
* **UC03:** As a Guest, I want to reset my password with a one-time code issued by my Clan Head or an Administrator, so that I can regain access without email.
  *(Là Khách, tôi muốn đặt lại mật khẩu bằng mã do Trưởng họ hoặc Quản trị viên cấp để lấy lại tài khoản mà không cần email.)*

#### 2) Thành Viên Chưa Xác Minh (Unverified Member)
* **UC04:** As an Unverified Member, I want to view and edit my account information and change my password, so that my profile stays accurate and secure.
  *(Là Thành viên chưa xác minh, tôi muốn xem, sửa thông tin tài khoản và đổi mật khẩu để hồ sơ luôn đúng và an toàn.)*
* **UC05:** As an Unverified Member, I want to create a new clan and become its Clan Head, so that I can start building my family tree.
  *(Là Thành viên chưa xác minh, tôi muốn tạo dòng họ mới và trở thành Trưởng họ để bắt đầu dựng cây gia phả.)*
* **UC06:** As an Unverified Member, I want to request to join a clan with a clan code or branch code, so that the clan managers can approve me.
  *(Là Thành viên chưa xác minh, tôi muốn gửi mã dòng họ hoặc mã chi để xin gia nhập và chờ người quản lý duyệt.)*

#### 3) Thành Viên (Member)
* **UC07:** As a Member, I want to view the family tree, zoom, pan, expand branches and preview profiles, so that I can explore many generations easily.
  *(Là Thành viên, tôi muốn xem cây gia phả, phóng to, kéo, mở nhánh và xem nhanh hồ sơ để dễ dàng tìm hiểu nhiều đời.)*
* **UC08:** As a Member, I want to choose two people and see how they address each other and the path between them, so that I use the correct Vietnamese kinship term.
  *(Là Thành viên, tôi muốn chọn hai người để xem cách gọi và đường quan hệ giữa họ, nhờ đó xưng hô đúng theo văn hóa Việt.)*
* **UC09:** As a Member, I want to view profiles, the member list and the directory under the privacy rules, so that I can find information about my relatives.
  *(Là Thành viên, tôi muốn xem hồ sơ, danh sách và danh bạ thành viên theo quy tắc riêng tư để tìm thông tin người thân.)*
* **UC10:** As a Member, I want to update my own profile, profession and education, so that my information on the tree is correct.
  *(Là Thành viên, tôi muốn tự sửa hồ sơ, khai nghề nghiệp và học vấn của mình để thông tin trên cây luôn chính xác.)*
* **UC11:** As a Member who is a biological child, I want to report the death of my parent and have other relatives confirm it, so that the genealogy is updated correctly.
  *(Là Thành viên là con ruột, tôi muốn gửi báo mất cho cha hoặc mẹ và để người thân khác xác nhận, nhờ đó gia phả được cập nhật đúng.)*
* **UC12:** As a Member, I want to view historical documents and photos and write family stories, so that our clan's history is preserved.
  *(Là Thành viên, tôi muốn xem tài liệu, ảnh và viết câu chuyện gia đình để lưu giữ lịch sử dòng họ.)*
* **UC13:** As a Member, I want to post, comment and react on the clan news feed, so that I stay connected with my relatives.
  *(Là Thành viên, tôi muốn đăng bài, bình luận và bày tỏ cảm xúc trên bảng tin để giữ liên lạc với người thân.)*
* **UC14:** As a Member, I want to create events and answer Attending, Not attending or Maybe, so that clan gatherings are easy to organize.
  *(Là Thành viên, tôi muốn tạo sự kiện và chọn Tham dự, Không hoặc Có thể để việc tổ chức họp họ dễ dàng hơn.)*
* **UC15:** As a Member, I want to view a lunar–solar calendar with death anniversaries and convert dates, so that I never miss an anniversary.
  *(Là Thành viên, tôi muốn xem lịch tháng có ngày âm, ngày giỗ và đổi ngày âm - dương để không bỏ lỡ ngày giỗ.)*
* **UC16:** As a Member, I want to report inappropriate content, so that the clan space stays clean.
  *(Là Thành viên, tôi muốn báo cáo nội dung không phù hợp để giữ không gian dòng họ lành mạnh.)*
* **UC17:** As a Member, I want to receive notifications instantly and mark them as read, so that I see news without reloading the page.
  *(Là Thành viên, tôi muốn nhận thông báo tức thời và đánh dấu đã đọc để nắm tin mới mà không cần tải lại trang.)*

#### 4) Trưởng Chi / Trưởng Họ (Branch Head / Clan Head)
* **UC18:** As a Branch Head or Clan Head, I want to approve or reject join requests and link the new account to a profile on the tree, so that only real relatives enter the clan.
  *(Là Trưởng chi, Trưởng họ, tôi muốn duyệt, từ chối yêu cầu gia nhập và gắn tài khoản với hồ sơ trên cây để chỉ người thân thật mới vào được dòng họ.)*
* **UC19:** As a Branch Head or Clan Head, I want to add a relative directly on the tree in one step, so that building the tree is fast.
  *(Là Trưởng chi, Trưởng họ, tôi muốn thêm người thân ngay trên cây trong một thao tác để dựng cây nhanh hơn.)*
* **UC20:** As a Branch Head or Clan Head, I want to edit and delete profiles, link parents and marriages, and mark people as deceased, so that the genealogy stays accurate.
  *(Là Trưởng chi, Trưởng họ, tôi muốn sửa, xóa hồ sơ, nối cha mẹ, hôn nhân và đánh dấu đã mất để gia phả luôn chính xác.)*
* **UC21:** As a Branch Head or Clan Head, I want to create and edit branches, establish new branches and choose branch heads, so that the clan structure matches reality.
  *(Là Trưởng chi, Trưởng họ, tôi muốn tạo, sửa chi, lập chi và chọn trưởng chi để cơ cấu dòng họ đúng với thực tế.)*
* **UC22:** As a Clan Head, I want to appoint branch heads and issue password reset codes, so that I can delegate management and help members who are locked out.
  *(Là Trưởng họ, tôi muốn bổ nhiệm trưởng chi và cấp mã đặt lại mật khẩu để chia việc quản lý và giúp thành viên quên mật khẩu.)*
* **UC23:** As a Branch Head or Clan Head, I want to publish announcements, documents and outstanding members, so that official clan content is managed in one place.
  *(Là Trưởng chi, Trưởng họ, tôi muốn đăng thông báo, tư liệu và người tiêu biểu để quản lý nội dung chính thức của dòng họ.)*
* **UC24:** As a Branch Head or Clan Head, I want to take attendance at events, so that I know who actually came.
  *(Là Trưởng chi, Trưởng họ, tôi muốn điểm danh sự kiện để ghi nhận người có mặt thực tế.)*
* **UC25:** As a Branch Head, Clan Head or Administrator, I want to hide, dismiss or restore reported content, so that violations are handled fairly.
  *(Là Trưởng chi, Trưởng họ hoặc Quản trị viên, tôi muốn ẩn, bỏ qua hoặc khôi phục nội dung bị báo cáo để xử lý vi phạm công bằng.)*
* **UC26:** As a Branch Head or Clan Head, I want to view statistics charts and export CSV and PDF reports, so that I understand the clan and can share reports.
  *(Là Trưởng chi, Trưởng họ, tôi muốn xem biểu đồ thống kê và xuất báo cáo CSV, PDF để nắm tình hình dòng họ.)*

#### 5) Quản Trị Viên Hệ Thống (System Administrator)
* **UC27:** As an Administrator, I want to lock and unlock users, change roles and assign clans, so that I can keep accounts under control.
  *(Là Quản trị viên, tôi muốn khóa, mở khóa người dùng, đổi vai trò và gán dòng họ để quản lý tài khoản.)*
* **UC28:** As an Administrator, I want to search the audit log, so that I can trace who did what and when.
  *(Là Quản trị viên, tôi muốn tra cứu nhật ký kiểm toán để biết ai đã làm gì, vào lúc nào.)*
* **UC29:** As an Administrator, I want to back up, restore and configure the system, so that the website runs reliably.
  *(Là Quản trị viên, tôi muốn sao lưu, khôi phục và cấu hình hệ thống để website vận hành ổn định.)*

#### 6) Hệ Thống (System)
* **UC30:** As the Scheduler, I want to send event reminders 24 hours and 1 hour in advance and create death-anniversary events 30 days ahead, so that relatives can prepare in time.
  *(Bộ lập lịch nhắc sự kiện trước 24 giờ, 1 giờ và tạo sự kiện giỗ trước 30 ngày để người thân kịp chuẩn bị.)*
* **FR-08:** As the System, I want to check every API request in order (signed in, account active, verified clan member, correct role and branch scope), so that no one can access another clan's data.
  *(Hệ thống kiểm tra lần lượt từng yêu cầu: đã đăng nhập, tài khoản đang hoạt động, đã xác minh thuộc dòng họ, đúng vai trò và phạm vi chi, để không ai xem được dữ liệu của dòng họ khác.)*
* **FR-59:** As the System, I want to convert between solar and Vietnamese lunar dates in Vietnam time (UTC+7), including leap months, so that anniversary dates are always correct.
  *(Hệ thống đổi hai chiều giữa dương lịch và âm lịch Việt Nam theo giờ UTC+7, có tháng nhuận, để ngày giỗ luôn tính đúng.)*
* **FR-73, FR-74:** As the System, I want to push each new notification to the recipient's open browsers within 2 seconds, reconnect after a network loss and resend missed notifications, so that no message is lost.
  *(Hệ thống đẩy thông báo mới tới trình duyệt đang mở của người nhận trong vòng 2 giây, tự kết nối lại khi mất mạng và gửi bù thông báo bị lỡ.)*
* **FR-78:** As the System, I want to record every create, update and delete action and every login in an append-only audit log, so that all changes can be traced.
  *(Hệ thống ghi mọi thao tác tạo, sửa, xóa và mọi lần đăng nhập vào nhật ký kiểm toán chỉ thêm, không sửa, không xóa, để truy vết được mọi thay đổi.)*

---

### d) Yêu Cầu Phi Chức Năng / Non-Functional Requirements

| Tiêu Chí (Attribute) | Yêu Cầu Chi Tiết (English) | Chi Tiết Tiếng Việt |
| :--- | :--- | :--- |
| **Performance** | • Main content loads in **< 2.5 seconds** on 4G (LCP)<br>• 95% of API requests respond in **< 500 ms**<br>• Tree API returns in **< 1 second** for a clan of 5,000 people (loads 3 generations first)<br>• New notifications appear within **2 seconds** | • Nội dung chính hiển thị **< 2,5 giây** với mạng 4G (LCP)<br>• 95% yêu cầu API phản hồi **< 500 ms**<br>• API cây trả kết quả **< 1 giây** với dòng họ 5.000 người (tải trước 3 đời)<br>• Thông báo mới hiện trong vòng **2 giây** |
| **Scalability** | • Up to **10,000 members and 30 generations** per clan<br>• At least **100 concurrent users**, each holding a real-time connection<br>• New features are added as new modules through Query/Command interfaces | • Một dòng họ tối đa **10.000 thành viên, 30 đời**<br>• Tối thiểu **100 người dùng đồng thời**, mỗi người giữ một kết nối thông báo tức thời<br>• Thêm chức năng bằng module mới, gọi nhau qua interface Query, Command |
| **Security** | • **HTTPS/TLS 1.2+** in production<br>• BCrypt passwords; JWT access token 15 minutes, one-time refresh token 7 days<br>• Server-side checks by role and `family_id`, with **IDOR** tests for every API<br>• OWASP Top 10 protection; login limited to **5 attempts per minute** | • Dùng **HTTPS/TLS 1.2+** khi triển khai thật<br>• Mật khẩu băm BCrypt; access token 15 phút, refresh token 7 ngày dùng một lần<br>• Kiểm quyền ở máy chủ theo vai trò và `family_id`, mỗi API có kiểm thử **IDOR**<br>• Chống OWASP Top 10; đăng nhập tối đa **5 lần mỗi phút** |
| **Privacy** | • Complies with **Law No. 91/2025/QH15**<br>• Members cannot see others' full date of birth, phone, email or detailed address<br>• Children under 16: only name, relationship and birth year; cause of death is never collected | • Tuân thủ **Luật số 91/2025/QH15**<br>• Thành viên không thấy ngày sinh đầy đủ, số điện thoại, email, địa chỉ chi tiết của người khác<br>• Trẻ dưới 16 tuổi chỉ hiện tên, quan hệ, năm sinh; không thu thập nguyên nhân mất |
| **Availability & Reliability** | • Containers restart automatically (`restart: unless-stopped`)<br>• Daily backups, keep the latest 30; restore within **1 hour**<br>• Browsers reconnect within **5 seconds** and receive missed notifications<br>• Lunar conversion matches **100%** of the reference dataset (1900–2100) | • Container tự khởi động lại (`restart: unless-stopped`)<br>• Sao lưu hằng ngày, giữ 30 bản; khôi phục trong **1 giờ**<br>• Trình duyệt kết nối lại trong **5 giây** và nhận bù thông báo<br>• Quy đổi âm lịch khớp **100%** bộ dữ liệu chuẩn (1900–2100) |
| **Usability & Accessibility** | • A new user creates a clan and adds 10 relatives within **15 minutes** without a manual<br>• Vietnamese interface with correct kinship terms<br>• **WCAG 2.1 AA**: contrast 4.5:1, text at least 16 px, full keyboard support | • Người dùng mới tạo dòng họ và thêm 10 người thân trong **15 phút** không cần hướng dẫn<br>• Giao diện tiếng Việt, cách gọi theo văn hóa Việt<br>• Đạt **WCAG 2.1 AA**: tương phản 4,5:1, chữ tối thiểu 16 px, dùng được bằng bàn phím |
| **Compatibility** | • Latest two versions of Chrome, Edge, Firefox, Safari<br>• iOS 16+ and Android 10+<br>• Screen widths from **360 px to 2560 px** | • Hai phiên bản mới nhất của Chrome, Edge, Firefox, Safari<br>• iOS 16 trở lên, Android 10 trở lên<br>• Màn hình rộng từ **360 px đến 2560 px** |
| **Maintainability** | • Modular code: Controller, Service, Repository, DTO, Entity in each module<br>• At least **70% test coverage** in the Service layer; all tests pass on GitHub Actions before merging into `main`<br>• Database changes only through versioned Flyway migrations | • Mã chia module, mỗi module có Controller, Service, Repository, DTO, Entity<br>• Độ bao phủ kiểm thử tầng Service tối thiểu **70%**; kiểm thử phải đạt trên GitHub Actions trước khi gộp vào `main`<br>• Mọi thay đổi CSDL viết thành tệp migration Flyway |
| **Deployment** | • The whole system runs with **one command** (`docker compose up -d`), configured by `.env`<br>• Logs via `docker compose logs`, never containing passwords or tokens | • Cả hệ thống chạy bằng **một lệnh** (`docker compose up -d`), cấu hình qua `.env`<br>• Xem log bằng `docker compose logs`, log không chứa mật khẩu, token |

---

### e) Cơ Sở Lý Thuyết & Thực Tiễn / Theory & Practical Methodologies

* **Quy trình phát triển phần mềm:** Scrum, mỗi sprint 1 tuần, 5 sprint từ 21/12/2026 đến 24/01/2027.
* **Tiêu chuẩn phân tích & thiết kế:** UML 2 (vẽ bằng draw.io), ERD; hợp đồng API OpenAPI 3 viết trước, mã viết sau.
* **Quản lý mã nguồn:** Git và GitHub; nhánh `main` và nhánh riêng cho từng việc, gộp qua Pull Request có người duyệt (chi tiết ở [CONTRIBUTING.md](CONTRIBUTING.md)).

#### Lộ Trình 5 Sprint (5-Sprint Roadmap)

| Sprint | Thời Gian (Time) | Mục Tiêu (Goal) |
| :--- | :--- | :--- |
| **1** | 21/12 – 24/12/2026 | Sơ đồ UML, ERD 28 bảng, wireframe, 4 tệp OpenAPI, Test Plan 0.1; tag `docs-w1` |
| **2** | 27/12 – 31/12/2026 | Nền tảng: đăng ký → đăng nhập → tạo dòng họ → thêm thành viên → xem cây 3 đời; chạy bằng một lệnh |
| **3** | 04/01 – 10/01/2027 | Xin gia nhập và duyệt, thông báo tức thời, thêm người thân trên cây, báo mất, ngày giỗ âm trên lịch |
| **4** | 11/01 – 17/01/2027 | Đủ 88 yêu cầu chức năng; đóng băng chức năng tối Chủ nhật |
| **5** | 18/01 – 24/01/2027 | Kiểm thử, sửa lỗi, hoàn thiện tài liệu, bản `v1.0`, chuẩn bị bảo vệ |

#### Danh Mục Sản Phẩm Hồ Sơ Dự Kiến (Expected Deliverables)
1. Software Requirements Specification (SRS) – Tài liệu đặc tả yêu cầu
2. UML Diagrams (Use Case, Activity, Sequence, State, Class, Component, Deployment)
3. Entity Relationship Diagram (ERD) & Database Design Specification
4. REST API Documentation (OpenAPI 3, Swagger UI, Postman collection)
5. User Interface (UI) Design: Sitemap, Wireframes, Design Tokens
6. Source Code Repository (tag `v1.0`)
7. Test Plan and Test Report
8. Installation & Operation Guide (`README.md`, `docs/operations.md`)
9. User Manual – Hướng dẫn sử dụng
10. Final Report, Presentation Slides and Demo Video

---

### f) Sản Phẩm Đầu Ra / Expected Products

1. **Interactive Family Tree Website:** Website viết bằng HTML, CSS, JavaScript thuần, dùng tốt trên máy tính và điện thoại: cây gia phả tương tác, tra cứu xưng hô, hồ sơ thành viên, danh bạ, di sản, sự kiện, lịch giỗ, bảng tin.
2. **REST API Services:** Backend Spring Boot 3.3 với REST `/api/v1`, xác thực JWT, phân quyền theo dòng họ và chi, tài liệu Swagger đầy đủ.
3. **Real-time Notification Service:** Thông báo tức thời qua Server-Sent Events, tự kết nối lại và gửi bù khi mất mạng.
4. **Lunar Calendar Engine:** Lớp quy đổi âm - dương lịch Việt Nam kèm bộ dữ liệu kiểm thử chuẩn từ năm 1900 đến 2100.
5. **Administration & Reporting Platform:** Trang quản lý dòng họ và quản trị hệ thống: duyệt gia nhập, kiểm duyệt, nhật ký kiểm toán, thống kê, xuất CSV, PDF, sao lưu và khôi phục.
6. **Database & Deployment Package:** CSDL MySQL 8.4 với migration Flyway, triển khai bằng Docker Compose, tích hợp liên tục bằng GitHub Actions.

---

### g) Các Gói Công Việc Đề Xuất / Proposed Tasks

| Task Package | Nội Dung Chi Tiết (English) | Chi Tiết Tiếng Việt |
| :--- | :--- | :--- |
| **Task Package 1**<br>Người 1 – Tường (nhóm trưởng) | Accounts, authentication and system administration; backend skeleton, code review and merging (FR-01 – FR-09, FR-78, FR-79, FR-84, FR-87, FR-88). | Tài khoản, xác thực, quản trị hệ thống; khung backend, duyệt và gộp PR (FR-01 – FR-09, FR-78, FR-79, FR-84, FR-87, FR-88). |
| **Task Package 2**<br>Người 2 – Quân | Clans, branches, membership requests, statistics and reports; database lead: full ERD, migrations, demo data (FR-10 – FR-21, FR-80 – FR-83). | Dòng họ, chi họ, gia nhập, thống kê và báo cáo; đầu mối CSDL: ERD đầy đủ, migration, dữ liệu mẫu (FR-10 – FR-21, FR-80 – FR-83). |
| **Task Package 3**<br>Người 3 – Minh Hiếu | Member profiles, family relationships, death reports, member directory and clan heritage (FR-22 – FR-31, FR-44 – FR-53). | Thành viên, quan hệ, báo mất, danh bạ, di sản (FR-22 – FR-31, FR-44 – FR-53). |
| **Task Package 4**<br>Người 4 – Khôi | Interactive family tree, kinship term lookup and the shared user interface (FR-32 – FR-43). | Cây gia phả tương tác, tra cứu xưng hô, giao diện chung (FR-32 – FR-43). |
| **Task Package 5**<br>Người 5 – Thùy Dương | Events, lunar calendar, death anniversaries, backup and restore; Docker, CI (FR-54 – FR-64, FR-86). | Sự kiện, lịch âm, ngày giỗ, sao lưu và khôi phục; Docker, CI (FR-54 – FR-64, FR-86). |
| **Task Package 6**<br>Người 6 – Thái Sơn | News feed, real-time notifications and content moderation; Test Plan and Test Report (FR-65 – FR-77, FR-85). | Bảng tin, thông báo tức thời, kiểm duyệt nội dung; Test Plan và Test Report (FR-65 – FR-77, FR-85). |

> **Notice:** Each member keeps one feature area from Sprint 1 to Sprint 5 and builds the whole of it: user interface, API and database tables. During the defense, questions about a feature are answered first by the member who built it.
>
> *(Mỗi thành viên giữ một mảng chức năng từ Sprint 1 đến Sprint 5 và tự làm trọn mảng đó: giao diện, API và bảng CSDL. Khi bảo vệ, câu hỏi về chức năng nào thì người làm chức năng đó trả lời trước.)*

---

## 3. Ý Kiến Khác / Other Comments

* **Mở rộng nếu còn thời gian:** nhập, xuất dữ liệu gia phả theo chuẩn GEDCOM hoặc tệp Excel.
* **Ngoài phạm vi giai đoạn này:** trí tuệ nhân tạo, ứng dụng di động cài riêng, email, SMS, thông báo đẩy khi đã đóng trình duyệt, đăng nhập Google/Facebook, xác thực hai lớp, giao diện đa ngôn ngữ, cây gia phả công khai cho người ngoài dòng họ.

---

## Chạy local — quy ước cổng (áp dụng từ Sprint 2)

> **Cổng chính là 80 (Nginx).** Trình duyệt, Postman và mọi kiểm thử API đều gọi `http://localhost`. Nginx phục vụ giao diện và chuyển `/api/` sang backend, nên giao diện và API cùng địa chỉ, không cần CORS.

| Cổng | Thành phần | Ghi chú |
|---|---|---|
| **80** | nginx | Cổng duy nhất client gọi. Phục vụ thư mục `frontend/`, chuyển `/api/` và `/swagger/` sang backend |
| 443 | nginx | HTTPS khi triển khai thật (chứng chỉ Let's Encrypt) |
| 8080 | backend (Spring Boot) | API, Flyway chạy khi khởi động, Swagger UI; kiểm tra tình trạng: `/actuator/health`. Chỉ mở trong mạng Docker; trên máy gọi API qua cổng 80, xem tình trạng bằng `docker compose ps` |
| **3307** | mysql | MySQL 8.4: cổng 3307 trên máy, 3306 trong mạng Docker; dữ liệu lưu ở volume `mysql-data` |

**Yêu cầu máy:** Git và Docker Desktop (đang chạy, có Docker Compose v2); các cổng 80 và 3307 còn trống; có mạng ở lần build đầu.

Chạy cả hệ thống bằng 1 lệnh:

```bash
git clone https://github.com/voduytuong/LTW-CayGiaPha.git
cd LTW-CayGiaPha
cp .env.example .env          # PowerShell: Copy-Item .env.example .env
# Mở .env, điền MYSQL_ROOT_PASSWORD, MYSQL_PASSWORD, JWT_SECRET (ít nhất 32 byte)
# Tạo JWT_SECRET: mở Git Bash gõ `openssl rand -hex 32`
docker compose up -d --build
```

Mở `http://localhost`, bấm **Đăng ký** để tạo tài khoản. Lần đầu mất vài phút vì phải tải ảnh Docker.

* **Swagger:** http://localhost/swagger/ để xem và thử API theo hợp đồng trong `docs/openapi/`.
* **Lệnh hay dùng:** `docker compose logs -f backend` (xem log), `docker compose down` (dừng, giữ dữ liệu), `cd backend && mvn verify` (chạy kiểm thử backend, cần MySQL; cần JDK 17, đặt biến môi trường theo `docs/project/module-guide.md`).
* **Quản trị viên:** tạo từ `ADMIN_EMAIL`, `ADMIN_PASSWORD` trong `.env` (FR-88), **không có** trong dữ liệu mẫu. Điền `ADMIN_EMAIL`, `ADMIN_PASSWORD` trong `.env` rồi chạy lại `docker compose up -d`.
* **Tài khoản demo:** các tài khoản còn lại có trong `R__seed_demo.sql`, xem bảng ở mục [Tài khoản mẫu](#tài-khoản-mẫu). Mật khẩu ghi trong tệp nội bộ của nhóm, không ghi lên GitHub.

**Lỗi thường gặp**

* **`Điền MYSQL_PASSWORD trong .env`** (hoặc biến khác): chưa tạo `.env` hoặc còn để trống biến đó.
* **backend khởi động lại liên tục:** xem `docker compose logs backend`; hay gặp nhất là `JWT_SECRET` ngắn hơn 32 byte.
* **Cổng 3307 đang bị dùng:** tắt chương trình MySQL khác đang chiếm cổng.
* **Sai mật khẩu MySQL sau khi sửa `.env`:** volume cũ vẫn giữ mật khẩu cũ; chạy `docker compose down -v` (xóa toàn bộ dữ liệu trên máy) rồi chạy lại.
* **Lỗi cổng 80 đang bị dùng:** tắt chương trình đang chiếm cổng 80 (IIS, XAMPP...) rồi chạy lại.
* **Flyway báo lỗi checksum:** có tệp migration đã chạy bị sửa. Không sửa migration đã gộp vào `main`, cần đổi bảng thì viết tệp mới `V6__...`. Trên máy cá nhân có thể chạy `docker compose down -v` rồi chạy lại, nhưng lệnh này **xóa toàn bộ dữ liệu MySQL** trên máy. Cũng vì vậy, không chạy backend khi các tệp migration còn rỗng.

## 4. Cấu Trúc Repository / Repository Structure

- `frontend/`: giao diện HTML, CSS, JavaScript thuần; mỗi màn hình một tệp HTML, `admin/` chứa trang quản trị; `assets/` gồm `css/`, `js/core` (`api.js`, `auth.js`, `realtime.js`...), `js/pages`, `js/tree` và thư viện `vendor/` (dagre, Chart.js).
- `backend/`: Java 17/Maven/Spring Boot; mã nguồn dùng package `com.giapha`, gồm `common/` (security, audit, exception, web, calendar, config, util) và `modules/` (7 module).
- `db/migration/`: tệp Flyway `V1__auth.sql` … `V5__events.sql` (28 bảng) và `R__seed_demo.sql` (dữ liệu mẫu).
- `docker/`, `docker-compose.yml`: cấu hình Nginx (`nginx/default.conf`), Dockerfile của backend và khai báo các dịch vụ.
- `docs/`: tài liệu của dự án:
  - [`diagrams/`](docs/diagrams/): sơ đồ use case, activity, sequence, state, class, ERD, component, deployment;
  - [`openapi/`](docs/openapi/): hợp đồng API theo module;
  - [`database/`](docs/database/): thiết kế cơ sở dữ liệu;
  - [`requirements/`](docs/requirements/): quy tắc nghiệp vụ, bảng xưng hô, ghi chú âm lịch, [vấn đề SRS cần chốt](docs/requirements/srs-issues.md);
  - [`ui/`](docs/ui/): sitemap, wireframe, bộ màu;
  - [`project/`](docs/project/): kế hoạch dự án, sổ rủi ro, thiết kế CI;
  - [`testing/`](docs/testing/), [`testdata/`](docs/testdata/): Test Plan, dữ liệu kiểm thử (lịch âm 1900–2100, cây mẫu).
- `.github/workflows/ci.yml`: tích hợp liên tục bằng GitHub Actions.
- `.env.example`: mẫu cấu hình môi trường; tạo `.env` cục bộ và điền giá trị thật trước khi chạy. Không đưa `.env` lên GitHub.
- `package.json`, `eslint.config.js`, `.prettierrc`: kiểm tra và định dạng mã JavaScript.
- [`CONTRIBUTING.md`](CONTRIBUTING.md): quy ước làm việc của nhóm (đặt tên, nhánh, commit, Pull Request); đọc trước khi mở PR đầu tiên.

Chức năng được bổ sung từ Sprint 2 theo bảng phân công. Tên bảng, API, mã FR và mã lỗi lấy theo Tài liệu đặc tả yêu cầu (SRS) bản Backend Java Spring Boot.

## Tài khoản mẫu

Tạo bởi `db/migration/R__seed_demo.sql`. Mật khẩu gửi riêng trong nhóm.

| Email | Vai trò |
|---|---|
| `truongho@example.com` | Trưởng họ |
| `truongchi@example.com` | Trưởng chi |
| `thanhvien@example.com` | Thành viên |
| `truongho.b@example.com` | Trưởng họ thứ hai |
| `choduyet@example.com` | Đang chờ duyệt |
| `chuavao@example.com` | Chưa vào dòng họ |
