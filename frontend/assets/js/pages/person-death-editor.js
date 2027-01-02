import { api } from '../core/api.js';
import { showConfirm, showToast } from '../core/ui.js';

function makeDialog() {
  const dialog = document.createElement('dialog');
  dialog.innerHTML = `<form novalidate>
      <h2 id="death-editor-title">Đánh dấu đã mất</h2>
      <label>Cách nhập ngày mất
        <select name="mode">
          <option value="solar">Dương lịch</option>
          <option value="lunar">Âm lịch đầy đủ</option>
          <option value="anniversary">Chỉ biết ngày giỗ âm</option>
        </select>
      </label>
      <div id="panel-body">
        <label data-death-mode="solar">Ngày mất *<input name="deathDate" type="date" required></label>
        <div data-death-mode="lunar" hidden>
          <label>Ngày âm *<input name="day" type="number" min="1" max="30" required></label>
          <label>Tháng âm *<input name="month" type="number" min="1" max="12" required></label>
          <label>Năm âm *<input name="year" type="number" min="1800" max="2199" required></label>
          <label><input name="leap" type="checkbox"> Tháng nhuận</label>
        </div>
        <div data-death-mode="anniversary" hidden>
          <label>Ngày giỗ âm *<input name="deathLunarDay" type="number" min="1" max="30" required></label>
          <label>Tháng giỗ âm *<input name="deathLunarMonth" type="number" min="1" max="12" required></label>
          <label><input name="deathLunarLeap" type="checkbox"> Tháng nhuận</label>
        </div>
        <label>Giờ mất (nếu biết)<input name="deathTime" type="time"></label>
        <label>Nơi an táng<input name="burialPlace" maxlength="255"></label>
      </div>
      <p role="alert" hidden></p>
      <div class="choices">
        <button type="button" data-cancel>Hủy</button>
        <button type="submit" class="primary">Lưu</button>
      </div>
    </form>`;
  dialog.setAttribute('aria-labelledby', 'death-editor-title');
  const form = dialog.querySelector('form');
  const error = form.querySelector('[role=alert]');
  const submit = form.querySelector('[type=submit]');
  form.elements.mode.addEventListener('change', () => setMode(form));
  form.querySelector('[data-cancel]').addEventListener('click', () => dialog.close());
  document.body.append(dialog);
  return { dialog, form, error, submit };
}

function setMode(form) {
  for (const group of form.querySelectorAll('[data-death-mode]')) {
    const hidden = group.dataset.deathMode !== form.elements.mode.value;
    group.hidden = hidden;
    for (const input of group.querySelectorAll('input')) {
      input.disabled = hidden;
      if (hidden) input.setCustomValidity('');
    }
  }
}

export function deathEditor(onReload) {
  const { dialog, form, error, submit } = makeDialog();
  let person;
  dialog.addEventListener('cancel', (event) => {
    if (submit.disabled) event.preventDefault();
  });
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!form.reportValidity() || submit.disabled) return;
    error.hidden = true;
    const payload = {};
    if (form.elements.mode.value === 'solar') {
      payload.deathDate = form.elements.deathDate.value;
    } else if (form.elements.mode.value === 'lunar') {
      payload.deathLunarDate = {
        day: form.elements.day.valueAsNumber,
        month: form.elements.month.valueAsNumber,
        year: form.elements.year.valueAsNumber,
        leap: form.elements.leap.checked,
      };
    } else {
      payload.anniversary = {
        deathLunarDay: form.elements.deathLunarDay.valueAsNumber,
        deathLunarMonth: form.elements.deathLunarMonth.valueAsNumber,
        deathLunarLeap: form.elements.deathLunarLeap.checked,
      };
    }
    if (form.elements.deathTime.value) payload.deathTime = form.elements.deathTime.value + ':00';
    if (form.elements.burialPlace.value.trim())
      payload.burialPlace = form.elements.burialPlace.value.trim();
    if (
      !(await showConfirm(
        'Thông tin ngày mất sẽ được lưu và tài khoản gắn với hồ sơ có thể bị khóa.',
        'Đánh dấu đã mất',
        'Xác nhận',
      ))
    )
      return;
    submit.disabled = true;
    submit.textContent = 'Đang lưu…';
    try {
      await api.put('/persons/' + encodeURIComponent(person.id) + '/death', payload);
      dialog.close();
      showToast('Đã cập nhật ngày mất.');
      onReload().catch((e) => showToast(e.message || 'Không thể tải lại hồ sơ.', 'error'));
    } catch (e) {
      const detail = Object.entries(e.details || {})[0];
      error.textContent = detail?.[1] || e.message;
      error.hidden = false;
      if (detail) form.elements.namedItem(detail[0])?.focus();
    } finally {
      submit.disabled = false;
      submit.textContent = 'Lưu';
    }
  });

  return (value) => {
    person = value;
    form.reset();
    error.hidden = true;
    form.elements.deathDate.max = new Intl.DateTimeFormat('sv-SE', {
      timeZone: 'Asia/Ho_Chi_Minh',
    }).format(new Date());
    if (value.birthDate) form.elements.deathDate.min = value.birthDate;
    else form.elements.deathDate.removeAttribute('min');
    setMode(form);
    dialog.showModal();
  };
}

export async function clearMistakenDeath(person, onReload) {
  if (
    !(await showConfirm(
      'Ngày mất sẽ bị xóa. Thao tác này không tự mở khóa tài khoản.',
      'Gỡ đánh dấu mất nhầm',
      'Gỡ đánh dấu',
    ))
  )
    return;
  try {
    await api.put('/persons/' + encodeURIComponent(person.id), {
      isDeceased: false,
      deathDate: null,
    });
    showToast('Đã gỡ đánh dấu mất nhầm.');
  } catch (e) {
    showToast(e.message || 'Không thể gỡ đánh dấu mất nhầm.', 'error');
    return;
  }
  try {
    await onReload();
  } catch (e) {
    showToast(e.message || 'Đã lưu nhưng không thể tải lại hồ sơ.', 'error');
  }
}
