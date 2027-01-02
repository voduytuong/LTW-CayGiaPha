import { api } from '../core/api.js';
import { mountDialog } from './person-dialog.js';
import { showToast } from '../core/ui.js';

function setBounds(fields) {
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(
    new Date(),
  );
  fields.birthDate.max = today;
  fields.birthYear.max = today.slice(0, 4);
  fields.year.max = String(Math.min(2199, Number(today.slice(0, 4))));
}

function calendarMode(form) {
  const { life, calendar } = form.elements;
  const year = calendar.querySelector('[value=year]');
  year.hidden = year.disabled = life.value === 'alive';
  if (year.disabled && calendar.value === 'year') calendar.value = 'solar';
  for (const group of form.querySelectorAll('[data-mode]')) {
    group.hidden = group.dataset.mode !== calendar.value;
    for (const input of group.querySelectorAll('input')) {
      input.disabled = group.hidden;
      if (input.disabled) input.setCustomValidity('');
    }
  }
}

function bodyFor(f, profile) {
  const payload = { fullName: f.fullName.value.trim(), gender: f.gender.value };
  for (const k of ['currentProvince', 'currentAddress', 'birthplace', 'note']) {
    const text = f[k].value;
    if (text.trim()) payload[k] = text;
  }
  if (!profile) payload.isDeceased = f.life.value === 'deceased';
  if (
    !f.branchId.disabled &&
    (profile ? f.branchId.value !== (profile.branchId ?? '') : f.branchId.value)
  ) {
    payload.branchId = f.branchId.value || null;
  }
  if (f.calendar.value === 'solar') payload.birthDate = f.birthDate.value;
  else if (f.calendar.value === 'year') payload.birthYear = f.birthYear.valueAsNumber;
  else
    payload.birthLunarDate = {
      day: f.day.valueAsNumber,
      month: f.month.valueAsNumber,
      year: f.year.valueAsNumber,
      leap: f.leap.checked,
    };
  if (profile?.avatarMediaId) {
    payload.avatarMediaId = f.removeAvatar.checked ? null : profile.avatarMediaId;
  }
  return payload;
}

export function editor(ctx, onSaved) {
  const dialog = mountDialog();
  const form = dialog.querySelector('form');
  const f = form.elements;
  const error = form.querySelector('[role=alert]');
  const submit = form.querySelector('[type=submit]');
  let profile;
  let upload;
  dialog.querySelectorAll('[data-close]').forEach((button) =>
    button.addEventListener('click', () => {
      if (!submit.disabled) dialog.close();
    }),
  );
  dialog.addEventListener('cancel', (event) => {
    if (submit.disabled) event.preventDefault();
  });
  form.addEventListener('change', () => calendarMode(form));
  form.addEventListener('input', (event) => {
    event.target.setCustomValidity('');
    if (event.target === f.avatar) upload = null;
    if (event.target === f.avatar && f.avatar.files.length) f.removeAvatar.checked = false;
  });
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submit.disabled) return;
    error.hidden = true;
    setBounds(f);
    for (const name of ['birthDate', 'birthYear', 'year']) {
      const field = f[name];
      field.setCustomValidity(
        !field.disabled && field.validity.rangeOverflow
          ? name === 'birthDate'
            ? 'Ngày sinh không được sau hôm nay.'
            : 'Năm sinh không được sau năm hiện tại.'
          : '',
      );
    }
    f.fullName.setCustomValidity(f.fullName.value.trim() ? '' : 'Vui lòng nhập họ và tên.');
    if (!form.reportValidity()) return;
    const payload = bodyFor(f, profile);
    const file = f.avatar.files[0];
    submit.disabled = true;
    submit.textContent = 'Đang lưu…';
    try {
      if (file) {
        if (!upload) {
          const data = new FormData();
          data.append('file', file);
          data.append('purpose', 'AVATAR');
          data.append('familyId', ctx.familyId);
          upload = await api.post('/media', data);
        }
        payload.avatarMediaId = upload.id;
      }
      const saved = profile
        ? await api.put('/persons/' + profile.id, payload)
        : await api.post(ctx.path + '/persons', payload);
      dialog.close();
      showToast(profile ? 'Đã cập nhật hồ sơ.' : 'Đã thêm thành viên.');
      onSaved(saved, upload);
    } catch (e) {
      const detail = Object.entries(e.details || {})[0];
      error.textContent = detail?.[1] || e.message;
      error.hidden = false;
      if (detail) f.namedItem(detail[0])?.focus();
      error.scrollIntoView({ block: 'nearest' });
    } finally {
      submit.disabled = false;
      submit.textContent = 'Lưu hồ sơ';
    }
  });
  return (person = null) => {
    profile = person;
    form.reset();
    upload = null;
    error.hidden = true;
    for (const field of f) field.setCustomValidity?.('');
    setBounds(f);
    dialog.querySelector('h2').textContent = person ? 'Sửa hồ sơ' : 'Thêm thành viên';
    f.life.value = person?.isDeceased ? 'deceased' : 'alive';
    f.life.disabled = !!person;
    const removeAvatar = form.querySelector('[data-remove-avatar]');
    removeAvatar.hidden = !person?.avatarMediaId;
    f.removeAvatar.checked = false;
    f.calendar.value = person && !person.birthDate && person.birthYear ? 'year' : 'solar';
    for (const k of [
      'fullName',
      'gender',
      'birthDate',
      'birthYear',
      'birthplace',
      'currentProvince',
      'currentAddress',
      'note',
    ]) {
      f[k].value = person?.[k] ?? '';
    }
    const movable = person ? ctx.manages(person.branchId) : ctx.manager;
    f.branchId.replaceChildren();
    if (ctx.head || !movable) f.branchId.add(new Option('Chưa có chi', ''));
    for (const b of ctx.branches) {
      if (ctx.manages(b.id) || b.id === person?.branchId) f.branchId.add(new Option(b.name, b.id));
    }
    f.branchId.disabled = !movable;
    f.branchId.required = movable && !ctx.head;
    f.branchId.value = person ? person.branchId || '' : f.branchId.options[0]?.value || '';
    calendarMode(form);
    dialog.showModal();
    dialog.scrollTop = 0;
  };
}
