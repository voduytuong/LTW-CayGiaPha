// Bản tĩnh theo wireframe persons.html. Chỉ thao tác trên dữ liệu mẫu.
const root = document.querySelector('#persons');
const filters = root.querySelector('#filters');
const rows = [...root.querySelectorAll('#results tr')];
const dialog = root.querySelector('#add');
const addForm = root.querySelector('#add-form');
const notice = root.querySelector('#notice');
let noticeTimer;

function showNotice(message) {
  clearTimeout(noticeTimer);
  notice.textContent = message;
  notice.hidden = false;
  noticeTimer = setTimeout(() => { notice.hidden = true; }, 4000);
}

function normalize(value) {
  return value.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd')
    .trim().replace(/\s+/g, ' ');
}

function applyFilters() {
  const { q, branch, generation, gender, status } = Object.fromEntries(new FormData(filters));
  let count = 0;
  for (const row of rows) {
    const name = row.querySelector('strong').textContent;
    const values = [branch, generation, gender, status];
    row.hidden = !normalize(name).includes(normalize(q)) ||
      values.some((v, i) => v && row.cells[i + 2].textContent.trim() !== v);
    if (!row.hidden) count++;
  }
  root.querySelector('#reset').hidden = !count || ![q, branch, generation, gender, status].some(Boolean);
  root.querySelector('#empty').hidden = count !== 0;
  root.querySelector('#summary').textContent =
    (count ? '1–' + count + ' trong ' : '') + count + ' hồ sơ · 20 mỗi trang';
}

filters.addEventListener('submit', event => {
  event.preventDefault();
  applyFilters();
});
filters.addEventListener('reset', () => requestAnimationFrame(applyFilters));
filters.elements.q.addEventListener('input', applyFilters);

function updateCalendar() {
  const { life, calendar } = addForm.elements;
  const year = calendar.querySelector('[value=year]');
  year.disabled = year.hidden = life.value === 'alive';
  if (year.disabled && calendar.value === 'year') calendar.value = 'solar';
  for (const group of addForm.querySelectorAll('[data-mode]')) {
    group.hidden = group.dataset.mode !== calendar.value;
    for (const field of group.querySelectorAll('input')) {
      field.disabled = group.hidden;
      if (field.disabled) clearError(field);
    }
  }
}

function clearError(input) {
  input.removeAttribute('aria-invalid');
  input.removeAttribute('aria-describedby');
  input.parentElement.querySelector('small')?.remove();
}

function checkField(input) {
  clearError(input);
  if (input.disabled) return true;
  let message = '';
  if (input.required && !input.value.trim()) {
    message = input.type === 'date' ? 'Vui lòng nhập đủ ngày, tháng và năm sinh.' :
      'Vui lòng điền ' + input.parentElement.firstChild.textContent.split('*')[0].trim().toLowerCase() + '.';
  } else if (!input.validity.valid) {
    message = input.type === 'number' ? 'Nhập số nguyên từ ' + input.min + ' đến ' + input.max + '.' :
      'Vui lòng kiểm tra lại thông tin.';
  }
  if (!message) return true;
  const hint = document.createElement('small');
  hint.textContent = message;
  hint.id = 'error-' + input.name;
  input.setAttribute('aria-invalid', 'true');
  input.setAttribute('aria-describedby', hint.id);
  input.after(hint);
  return false;
}

addForm.addEventListener('change', updateCalendar);
addForm.addEventListener('input', event => clearError(event.target));
root.querySelector('#open-add').addEventListener('click', () => {
  addForm.reset();
  addForm.querySelectorAll('[aria-invalid]').forEach(clearError);
  updateCalendar();
  dialog.showModal();
  dialog.scrollTop = 0;
});
dialog.querySelectorAll('[data-close]').forEach(button =>
  button.addEventListener('click', () => dialog.close()));
addForm.addEventListener('submit', event => {
  event.preventDefault();
  const invalid = [...addForm.querySelectorAll('input, select')].filter(input => !checkField(input));
  if (invalid.length) return invalid[0].focus();
  dialog.close();
  showNotice('Đã kiểm tra biểu mẫu. Bản tĩnh không lưu dữ liệu.');
});
