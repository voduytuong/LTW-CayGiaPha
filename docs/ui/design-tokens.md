# Bộ màu và cỡ chữ

Theo SRS Bảng 4.1. Mã màu cụ thể là đề xuất để nhóm duyệt. Khai báo một lần trong `tokens.css` ở tuần 2.

| Biến CSS | Giá trị |
|---|---|
| `--primary` | `#8B2929` |
| `--secondary` | `#65452F` |
| `--accent` | `#E6C77B` |
| `--background` | `#FFF9EF` |
| `--surface` | `#FFFFFF` |
| `--text` | `#292929` |
| `--muted` | `#555555` |
| `--success` | `#23653C` |
| `--warning` | `#805300` |
| `--error` | `#A12626` |

## Tương phản chữ / nền

| Chữ | Nền | Tỉ lệ |
|---|---|---|
| text | surface | 14.55:1 |
| text | background | 13.89:1 |
| muted | surface | 7.46:1 |
| muted | background | 7.12:1 |
| surface | primary | 8.58:1 |
| surface | secondary | 8.59:1 |
| text | accent | 8.88:1 |
| success | surface | 7.00:1 |
| warning | surface | 6.66:1 |
| error | surface | 7.45:1 |
| primary | background | 8.19:1 |

Inter lưu nội bộ; nội dung 16px, tiêu đề 28–32px, phụ 13px trở lên, line-height 1.5. Khoảng cách 8/16/24/32px; bo góc 8px; bóng nhẹ. Nút điện thoại cao tối thiểu 44px. Lucide SVG kèm chữ; focus rõ; không chỉ dùng màu để phân biệt trạng thái.
