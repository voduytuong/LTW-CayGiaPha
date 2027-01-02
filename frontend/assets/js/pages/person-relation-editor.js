import { api } from '../core/api.js';
import { showConfirm, showToast } from '../core/ui.js';

function field(labelText, input) {
  const label = document.createElement('label');
  label.append(document.createTextNode(labelText), input);
  return label;
}

function option(value, text) {
  const item = document.createElement('option');
  item.value = value;
  item.textContent = text;
  return item;
}

function personOption(person) {
  const item = option(
    person.id,
    `${person.fullName}${person.birthYear ? ' · ' + person.birthYear : ''} · ${person.id.slice(0, 8)}`,
  );
  item.dataset.birthDate = person.birthDate || '';
  item.dataset.birthYear = person.birthYear ?? '';
  return item;
}

function makeDialog(type) {
  const dialog = document.createElement('dialog');
  const form = document.createElement('form');
  form.noValidate = true;
  const title = document.createElement('h2');
  title.id = type + '-relation-title';
  title.textContent = type === 'parent' ? 'Thêm cha hoặc mẹ' : 'Thêm hôn nhân';
  dialog.setAttribute('aria-labelledby', title.id);
  const body = document.createElement('div');
  body.id = 'panel-body';
  const query = document.createElement('input');
  query.type = 'search';
  query.maxLength = 100;
  query.autocomplete = 'off';
  const matches = document.createElement('select');
  matches.name = 'personId';
  matches.required = true;
  matches.append(option('', 'Chọn thành viên'));
  body.append(field('Tìm thành viên', query), field('Kết quả', matches));
  const inputs = { query, matches };

  if (type === 'parent') {
    const role = document.createElement('select');
    role.name = 'parentRole';
    role.required = true;
    role.append(option('', 'Chọn vai trò'), option('FATHER', 'Cha'), option('MOTHER', 'Mẹ'));
    const kind = document.createElement('select');
    kind.name = 'kind';
    kind.append(option('BIOLOGICAL', 'Ruột'), option('ADOPTED', 'Nuôi'), option('STEP', 'Kế'));
    body.append(field('Vai trò *', role), field('Quan hệ', kind));
    inputs.role = role;
    inputs.kind = kind;
  } else {
    const date = document.createElement('input');
    date.type = 'date';
    date.name = 'startDate';
    body.append(field('Ngày bắt đầu (nếu biết)', date));
    inputs.startDate = date;
  }

  const searchStatus = document.createElement('p');
  searchStatus.setAttribute('role', 'status');
  const error = document.createElement('p');
  error.setAttribute('role', 'alert');
  error.hidden = true;
  const actions = document.createElement('div');
  actions.className = 'choices';
  const cancel = document.createElement('button');
  cancel.type = 'button';
  cancel.textContent = 'Hủy';
  cancel.addEventListener('click', () => dialog.close());
  const submit = document.createElement('button');
  submit.type = 'submit';
  submit.className = 'primary';
  submit.textContent = 'Lưu';
  actions.append(cancel, submit);
  form.append(title, body, searchStatus, error, actions);
  dialog.append(form);
  document.body.append(dialog);
  return { dialog, form, inputs, searchStatus, error, submit };
}

function ageYears(older, younger) {
  if (older.birthDate && younger.birthDate) {
    const a = new Date(older.birthDate + 'T00:00:00');
    const b = new Date(younger.birthDate + 'T00:00:00');
    let years = b.getFullYear() - a.getFullYear();
    if (
      b.getMonth() < a.getMonth() ||
      (b.getMonth() === a.getMonth() && b.getDate() < a.getDate())
    ) {
      years--;
    }
    return years;
  }
  if (older.birthYear != null && younger.birthYear != null) {
    return younger.birthYear - older.birthYear;
  }
  return null;
}

export function relationEditor(type, ctx, onSaved) {
  const { dialog, form, inputs, searchStatus, error, submit } = makeDialog(type);
  let person;
  let timer;
  let sequence = 0;
  dialog.addEventListener('cancel', (event) => {
    if (submit.disabled) event.preventDefault();
  });
  inputs.query.addEventListener('input', () => {
    clearTimeout(timer);
    const current = ++sequence;
    timer = setTimeout(async () => {
      searchStatus.textContent = 'Đang tìm…';
      inputs.matches.replaceChildren(option('', 'Chọn thành viên'));
      try {
        const page = await api.getPage(ctx.path + '/persons', {
          q: inputs.query.value.trim(),
          page: 0,
          size: 20,
        });
        if (current !== sequence) return;
        const choices = page.items.filter((p) => p.id && p.id !== person.id);
        inputs.matches.replaceChildren(
          option('', choices.length ? 'Chọn thành viên' : 'Không có kết quả'),
          ...choices.map(personOption),
        );
        searchStatus.textContent = choices.length
          ? `${choices.length} kết quả. Nhập tên để tìm thêm.`
          : 'Không tìm thấy thành viên phù hợp.';
      } catch (e) {
        if (current !== sequence) return;
        searchStatus.textContent = e.message;
      }
    }, 250);
  });

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!form.reportValidity() || submit.disabled) return;
    error.hidden = true;
    const selected = inputs.matches.selectedOptions[0];
    if (type === 'parent') {
      const match = ageYears(
        {
          birthDate: selected.dataset.birthDate,
          birthYear: Number(selected.dataset.birthYear) || null,
        },
        person,
      );
      if (match != null && match >= 0 && match < 15) {
        const confirmed = await showConfirm(
          'Cha hoặc mẹ và con cách nhau dưới 15 năm. Bạn đã xác minh ngày sinh chưa?',
          'Xác nhận chênh lệch tuổi',
          'Tiếp tục',
        );
        if (!confirmed) return;
      }
    }
    const body =
      type === 'parent'
        ? { parentId: inputs.matches.value, parentRole: inputs.role.value, kind: inputs.kind.value }
        : { person1Id: person.id, person2Id: inputs.matches.value };
    if (type === 'marriage' && inputs.startDate.value) body.startDate = inputs.startDate.value;
    submit.disabled = true;
    submit.textContent = 'Đang lưu…';
    try {
      if (type === 'parent') {
        await api.post('/persons/' + encodeURIComponent(person.id) + '/parents', body);
      } else {
        await api.post('/marriages', body);
      }
      dialog.close();
      showToast(type === 'parent' ? 'Đã thêm quan hệ.' : 'Đã ghi hôn nhân.');
      onSaved().catch((e) => showToast(e.message || 'Không thể tải lại hồ sơ.', 'error'));
    } catch (e) {
      const detail = Object.entries(e.details || {})[0];
      error.textContent = detail?.[1] || e.message;
      error.hidden = false;
      if (detail) inputs[detail[0]]?.focus();
    } finally {
      submit.disabled = false;
      submit.textContent = 'Lưu';
    }
  });

  return (value) => {
    person = value;
    clearTimeout(timer);
    sequence++;
    form.reset();
    inputs.matches.replaceChildren(option('', 'Chọn thành viên'));
    searchStatus.textContent = '';
    error.hidden = true;
    if (type === 'parent') inputs.kind.value = 'BIOLOGICAL';
    if (type === 'marriage') {
      inputs.startDate.max = new Intl.DateTimeFormat('sv-SE', {
        timeZone: 'Asia/Ho_Chi_Minh',
      }).format(new Date());
    }
    dialog.showModal();
    inputs.query.dispatchEvent(new Event('input'));
  };
}

export function relationActionHandlers(onReload) {
  return async (event, person) => {
    const divorceId = event.target.closest('[data-divorce]')?.dataset.divorce;
    const marriageId = event.target.closest('[data-unlink-marriage]')?.dataset.unlinkMarriage;
    const parentButton = event.target.closest('[data-unlink-parent]');
    if (divorceId) {
      if (!(await showConfirm('Hôn nhân sẽ được lưu là đã ly hôn.', 'Ghi nhận ly hôn', 'Xác nhận')))
        return;
      const endDate = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(
        new Date(),
      );
      await api.patch('/marriages/' + encodeURIComponent(divorceId), {
        status: 'DIVORCED',
        endDate,
      });
      showToast('Đã ghi nhận ly hôn.');
    } else if (marriageId) {
      if (!(await showConfirm('Liên kết hôn nhân sẽ bị gỡ.', 'Gỡ liên kết', 'Gỡ'))) return;
      await api.delete('/marriages/' + encodeURIComponent(marriageId));
      showToast('Đã gỡ liên kết.');
    } else if (parentButton) {
      const otherId = parentButton.dataset.unlinkParent;
      const childId = parentButton.dataset.parentSide === 'child' ? person.id : otherId;
      const parentId = parentButton.dataset.parentSide === 'child' ? otherId : person.id;
      if (!(await showConfirm('Liên kết cha mẹ – con sẽ bị gỡ.', 'Gỡ liên kết', 'Gỡ'))) return;
      await api.delete(
        '/persons/' + encodeURIComponent(childId) + '/parents/' + encodeURIComponent(parentId),
      );
      showToast('Đã gỡ liên kết.');
    } else {
      return;
    }
    await onReload();
  };
}
