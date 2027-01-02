// Chỉ chứa cấu trúc cố định, dữ liệu hồ sơ được gán qua thuộc tính value.
export function mountDialog() {
  const host = document.createElement('div');
  host.className = 'members form-host';
  host.innerHTML = `<dialog id="add" aria-labelledby="add-title">
      <form id="add-form" novalidate>
        <div class="form-title"><h2 id="add-title">Thêm thành viên</h2>
          <button type="button" aria-label="Đóng" class="text-action" data-close><svg aria-hidden="true" class="lucide lucide-x" xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" > <path d="M18 6 6 18" /> <path d="m6 6 12 12" /> </svg></button>
        </div>
        <p class="hint">Các trường có dấu * là bắt buộc.</p>
        <div class="member-fields">
          <label class="wide">Họ và tên *
            <input name="fullName" required maxlength="150" autocomplete="off" autofocus>
          </label>
          <label>Giới tính *
            <select name="gender" required><option value="">Chọn giới tính</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="OTHER">Khác</option></select>
          </label>
          <label>Chi<select name="branchId"><option value="">Chưa có chi</option></select></label>
          <label>Tình trạng<select name="life"><option value="alive">Còn sống</option><option value="deceased">Đã mất</option></select></label>
          <label>Cách nhập ngày sinh
            <select name="calendar"><option value="solar">Dương lịch</option><option value="lunar">Âm lịch</option><option value="year" hidden disabled>Chỉ năm sinh</option></select>
          </label>
          <label class="wide" data-mode="solar">Ngày sinh *<input type="date" min="1000-01-01" name="birthDate" required></label>
          <div class="wide lunar" data-mode="lunar" hidden>
            <label>Ngày âm *<input name="day" type="number" min="1" max="30" required></label>
            <label>Tháng âm *<input name="month" type="number" min="1" max="12" required></label>
            <label>Năm âm *<input name="year" type="number" min="1800" max="2199" required></label>
            <label class="wide leap"><input type="checkbox" name="leap"> Tháng nhuận</label>
          </div>
          <label class="wide" data-mode="year" hidden>Năm sinh *<input name="birthYear" type="number" min="1" required></label>
          <label>Nơi sinh<input name="birthplace" maxlength="255"></label>
          <label>Tỉnh/thành đang ở<input name="currentProvince" maxlength="100"></label>
          <label class="wide">Địa chỉ hiện tại<input name="currentAddress" maxlength="255"></label>
          <label class="wide">Ảnh đại diện<input type="file" name="avatar" accept="image/jpeg,image/png,image/webp"></label>
          <label class="wide" data-remove-avatar hidden><input type="checkbox" name="removeAvatar"> Bỏ ảnh đại diện hiện tại</label>
          <label class="wide">Ghi chú<textarea name="note" maxlength="2000" rows="2"></textarea></label>
        </div>
        <p role="alert" class="form-error" hidden></p>
        <div class="form-actions">
          <button type="button" data-close>Hủy</button>
          <button type="submit" class="primary">Lưu hồ sơ</button>
        </div>
      </form>
    </dialog>`;
  document.body.append(host);
  return host.querySelector('dialog');
}
