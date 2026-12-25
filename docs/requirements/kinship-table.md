# Bảng cách xưng hô

Dùng cho FR-40 đến FR-43 (UC08) và làm dữ liệu cho kiểm thử đơn vị của `KinshipService`. Nguồn: SRS Bảng 2.8, Bảng 2.9. Thuật toán: [flow-lca](../diagrams/activity/flow-lca.png).

**Cách đọc:** mỗi dòng trả lời "A là gì của B". A tên An, B tên Bình (tên giả, giới tính theo từng dòng). (a, b) là số đời từ tổ tiên chung gần nhất đến A và đến B. Cột cuối là câu trả lời khi bấm "Đổi chiều" (B là gì của A).

| STT | (a, b) | Điều kiện | A là gì của B | Ví dụ | Đổi chiều |
|---|---|---|---|---|---|
| 1 | 0, 1 | A nam | Cha | An là cha ruột của Bình | Con |
| 2 | 0, 1 | A nữ | Mẹ | An là mẹ ruột của Bình | Con |
| 3 | 0, 2 | A nam, qua cha của B | Ông nội | An là cha của cha Bình | Cháu nội |
| 4 | 0, 2 | A nữ, qua cha của B | Bà nội | An là mẹ của cha Bình | Cháu nội |
| 5 | 0, 2 | A nam, qua mẹ của B | Ông ngoại | An là cha của mẹ Bình | Cháu ngoại |
| 6 | 0, 2 | A nữ, qua mẹ của B | Bà ngoại | An là mẹ của mẹ Bình | Cháu ngoại |
| 7 | 0, 3 | Qua cha của B | Cụ | An là ông nội của cha Bình | Chắt |
| 8 | 0, 3 | Qua mẹ của B | Cụ | An là ông nội của mẹ Bình | Chắt |
| 9 | 0, 4 | Không có | Kỵ | An trên Bình bốn đời | Chút |
| 10 | 0, 5 | Không có | Tiên tổ | An trên Bình năm đời | Chít |
| 11 | 0, 6 | Từ 6 đời trở lên | Tổ tiên 6 đời trên | An trên Bình sáu đời | Con cháu 6 đời dưới |
| 12 | 1, 0 | A nam | Con trai | An là con trai của Bình | Cha hoặc mẹ theo giới tính của Bình |
| 13 | 1, 0 | A nữ | Con gái | An là con gái của Bình | Cha hoặc mẹ theo giới tính của Bình |
| 14 | 2, 0 | Qua con trai của B | Cháu nội | An là con của con trai Bình | Ông nội hoặc bà nội |
| 15 | 2, 0 | Qua con gái của B | Cháu ngoại | An là con của con gái Bình | Ông ngoại hoặc bà ngoại |
| 16 | 3, 0 | Không có | Chắt | An dưới Bình ba đời | Cụ |
| 17 | 4, 0 | Không có | Chút | An dưới Bình bốn đời | Kỵ |
| 18 | 5, 0 | Không có | Chít | An dưới Bình năm đời | Tiên tổ |
| 19 | 1, 1 | A nam, lớn tuổi hơn | Anh | An và Bình chung cha mẹ, An sinh trước | Em |
| 20 | 1, 1 | A nữ, lớn tuổi hơn | Chị | An và Bình chung cha mẹ, An sinh trước | Em |
| 21 | 1, 1 | A nhỏ tuổi hơn | Em | An và Bình chung cha mẹ, An sinh sau | Anh hoặc chị theo giới tính của Bình |
| 22 | 1, 1 | A nam, lớn tuổi hơn, chỉ chung cha | Anh cùng cha khác mẹ | An là con của cha Bình với người vợ trước | Em cùng cha khác mẹ |
| 23 | 1, 1 | A nữ, lớn tuổi hơn, chỉ chung mẹ | Chị cùng mẹ khác cha | An là con của mẹ Bình với người chồng trước | Em cùng mẹ khác cha |
| 24 | 1, 2 | A nam, lớn tuổi hơn cha của B | Bác | An là anh trai của cha Bình | Cháu |
| 25 | 1, 2 | A nam, nhỏ tuổi hơn cha của B | Chú | An là em trai của cha Bình | Cháu |
| 26 | 1, 2 | A nữ, bên cha | Cô | An là chị hoặc em gái của cha Bình | Cháu |
| 27 | 1, 2 | A nam, bên mẹ | Cậu | An là anh hoặc em trai của mẹ Bình | Cháu |
| 28 | 1, 2 | A nữ, bên mẹ | Dì | An là chị hoặc em gái của mẹ Bình | Cháu |
| 29 | 2, 1 | Không có | Cháu | An là con của anh trai Bình | Chú hoặc cô theo giới tính của Bình |
| 30 | 2, 2 | A nam, lớn tuổi hơn, qua cha của B | Anh họ bên nội | An và Bình chung ông bà nội của Bình | Em họ |
| 31 | 2, 2 | A nữ, lớn tuổi hơn, qua mẹ của B | Chị họ bên ngoại | An và Bình chung ông bà ngoại của Bình | Em họ |
| 32 | 2, 2 | A nhỏ tuổi hơn, qua cha của B | Em họ bên nội | An và Bình chung ông bà nội của Bình | Anh họ hoặc chị họ |
| 33 | 1, 3 | A nam; b − a = 2 | Ông họ | An là em trai của ông nội Bình | Cháu họ |
| 34 | 1, 3 | A nữ; b − a = 2 | Bà họ | An là em gái của ông nội Bình | Cháu họ |
| 35 | 2, 3 | A nam, nhỏ tuổi hơn cha của B, bên cha; b − a = 1 | Chú họ | An là em họ của cha Bình | Cháu họ |
| 36 | 2, 3 | A nữ, bên mẹ; b − a = 1 | Dì họ | An là chị em họ của mẹ Bình | Cháu họ |
| 37 | 3, 2 | b − a = −1 | Cháu họ | An là con của anh họ Bình | Chú họ hoặc cô họ |
| 38 | 4, 1 | b − a = −3 | Chắt họ | An là chắt của anh trai Bình | Cụ họ |
| 39 | 3, 3 | A nam, lớn tuổi hơn; b = a = 3 | Anh họ đời thứ 3 | An và Bình chung cụ, An sinh trước | Em họ đời thứ 3 |
| 40 | Hôn nhân | A nữ, đang kết hôn với B | Vợ | An và Bình có hôn nhân MARRIED | Chồng |
| 41 | Hôn nhân | A nam, đang kết hôn với B | Chồng | An và Bình có hôn nhân MARRIED | Vợ |
| 42 | Hôn nhân | Vợ của con trai B | Con dâu | An là vợ của con trai Bình | Không có trong Bảng 2.9 |
| 43 | Hôn nhân | Chồng của con gái B | Con rể | An là chồng của con gái Bình | Không có trong Bảng 2.9 |
| 44 | Hôn nhân | Vợ của chú của B | Thím | An là vợ của em trai cha Bình | Cháu |
| 45 | Hôn nhân | Vợ của cậu của B | Mợ | An là vợ của em trai mẹ Bình | Cháu |
| 46 | Hôn nhân | Chồng của cô của B | Dượng | An là chồng của em gái cha Bình | Cháu |
| 47 | Hôn nhân | Chồng của dì của B | Dượng | An là chồng của em gái mẹ Bình | Cháu |
| 48 | Hôn nhân | Vợ của bác của B | Bác gái | An là vợ của anh trai cha Bình | Cháu |
| 49 | 1, 0 | kind = ADOPTED | Con trai (nuôi) | An nam, được Bình nhận nuôi | Cha (nuôi) hoặc mẹ (nuôi) |
| 50 | 0, 1 | kind = ADOPTED, A nam | Cha (nuôi) | An nhận Bình làm con nuôi | Con trai (nuôi) hoặc con gái (nuôi) |
| 51 | 0, 1 | kind = STEP, A nữ | Mẹ (kế) | An là vợ sau của cha Bình, được ghi là mẹ kế | Con trai (kế) hoặc con gái (kế) |
| 52 | 1, 0 | kind = STEP | Con gái (kế) | An nữ, là con riêng của vợ Bình, được ghi là con kế | Cha (kế) |
| 53 | Không có | Không có | Chưa xác định được quan hệ | An và Bình không có đường huyết thống hoặc hôn nhân trong dữ liệu | Chưa xác định được quan hệ |

## Quy tắc chung

1. **Nội, ngoại:** đi qua cha của B là bên nội, đi qua mẹ của B là bên ngoại. Với con cháu (b = 0) thì xét người con trực tiếp của B trên đường đi: con trai là nội, con gái là ngoại.
2. **So tuổi:** anh, chị, em so ngày sinh của A và B; bác, chú so ngày sinh của A với cha của B. Chỉ có năm sinh thì so năm.
3. **Các cặp khác** (a và b đều từ 1, không có dòng riêng ở trên), tính theo hiệu số đời b − a:

| b − a | Cách gọi A |
|---|---|
| 3 | Cụ họ |
| 2 | Ông họ, bà họ |
| 1 | Bác họ, chú họ, cô họ (bên cha); cậu họ, dì họ (bên mẹ) |
| 0 | Anh họ, chị họ, em họ đời thứ n, với n = a = b |
| −1, −2 | Cháu họ |
| −3 | Chắt họ |

4. **Nuôi, kế:** khi trên đường đi có quan hệ con nuôi hoặc con kế (`parent_child.kind` là `ADOPTED` hoặc `STEP`) thì thêm nhãn "(nuôi)" hoặc "(kế)" sau cách gọi.
5. **Vừa có huyết thống vừa có hôn nhân:** ưu tiên đường huyết thống; riêng hai người đang kết hôn với nhau luôn trả vợ hoặc chồng.
6. **Thiếu dữ liệu:** không đủ tuổi hoặc giới tính để chọn một cách gọi thì ghi đủ các khả năng, ví dụ "Bác hoặc chú", "Anh hoặc em", vẫn trả `supported = true`. Hệ thống không đoán (FR-43).
7. **Không có trong Bảng 2.9** (ví dụ chị dâu, em rể, cha mẹ vợ): trả `supported = false` với câu "Chưa xác định được quan hệ".
8. SRS chọn một cách gọi phổ biến. Có vùng gọi khác, ví dụ gọi chị gái của cha hoặc anh trai của mẹ là bác; phiên bản này không xử lý.
