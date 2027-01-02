import { api } from '../core/api.js';
import { showToast } from '../core/ui.js';
import { reportError } from './person-common.js';

const fields = {
  profession: [
    { name: 'profession', label: 'Nghề nghiệp', required: true, maxLength: 150 },
    { name: 'jobTitle', label: 'Chức danh', maxLength: 150 },
    { name: 'workplace', label: 'Nơi làm việc', maxLength: 255 },
    { name: 'field', label: 'Lĩnh vực', maxLength: 150 },
  ],
  education: [
    { name: 'school', label: 'Trường học', required: true, maxLength: 255 },
    { name: 'major', label: 'Chuyên ngành', maxLength: 150 },
    { name: 'degree', label: 'Bằng cấp', maxLength: 100 },
    { name: 'graduationYear', label: 'Năm tốt nghiệp', type: 'number', min: 1, max: 32767 },
  ],
};

function makeDialog(type) {
  const dialog = document.createElement('dialog');
  const titleId = type + '-editor-title';
  dialog.setAttribute('aria-labelledby', titleId);
  const form = document.createElement('form');
  form.noValidate = true;
  const title = document.createElement('h2');
  title.id = titleId;
  title.textContent = type === 'profession' ? 'Sửa nghề nghiệp' : 'Sửa học vấn';
  form.append(title);
  const body = document.createElement('div');
  body.id = 'panel-body';
  const controls = new Map();
  for (const field of fields[type]) {
    const label = document.createElement('label');
    label.textContent = field.label + (field.required ? ' *' : '');
    const input = document.createElement('input');
    input.name = field.name;
    input.type = field.type || 'text';
    if (field.required) input.required = true;
    if (field.maxLength) input.maxLength = field.maxLength;
    if (field.min != null) input.min = String(field.min);
    if (field.max != null) input.max = String(field.max);
    label.append(input);
    body.append(label);
    controls.set(field.name, input);
  }
  const error = document.createElement('p');
  error.setAttribute('role', 'alert');
  error.hidden = true;
  const actions = document.createElement('div');
  actions.className = 'choices';
  const cancel = document.createElement('button');
  cancel.type = 'button';
  cancel.textContent = 'Hủy';
  cancel.addEventListener('click', () => dialog.close());
  const save = document.createElement('button');
  save.type = 'submit';
  save.className = 'primary';
  save.textContent = 'Lưu';
  actions.append(cancel, save);
  form.append(body, error, actions);
  dialog.append(form);
  document.body.append(dialog);
  return { dialog, form, controls, error, save };
}

export function profileEditor(type, onSaved) {
  const { dialog, form, controls, error, save } = makeDialog(type);
  const path = type === 'profession' ? 'profession-profile' : 'education-profile';
  let person;
  dialog.addEventListener('cancel', (event) => {
    if (save.disabled) event.preventDefault();
  });
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!form.reportValidity() || save.disabled) return;
    error.hidden = true;
    const body = {};
    for (const [name, input] of controls) {
      body[name] =
        input.type === 'number' ? (input.value ? input.valueAsNumber : null) : input.value.trim();
    }
    save.disabled = true;
    save.textContent = 'Đang lưu…';
    try {
      await api.put('/directory/members/' + encodeURIComponent(person.id) + '/' + path, body);
      dialog.close();
      showToast('Đã cập nhật hồ sơ.');
      onSaved().catch(reportError);
    } catch (e) {
      const detail = Object.entries(e.details || {})[0];
      error.textContent = detail?.[1] || e.message;
      error.hidden = false;
      if (detail) controls.get(detail[0])?.focus();
      error.scrollIntoView({ block: 'nearest' });
    } finally {
      save.disabled = false;
      save.textContent = 'Lưu';
    }
  });
  return (value) => {
    person = value;
    const names =
      type === 'profession'
        ? ['profession', 'jobTitle', 'workplace', 'field']
        : ['school', 'major', 'degree', 'graduationYear'];
    names.forEach((name) => {
      controls.get(name).value = value[name] ?? '';
    });
    error.hidden = true;
    dialog.showModal();
  };
}
