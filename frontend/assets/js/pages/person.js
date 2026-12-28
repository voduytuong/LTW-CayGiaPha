// Dữ liệu minh họa của persons.html. Trưởng chi 1 đang xem hồ sơ trong chi.
const prefix = '11111111-2222-4333-8444-00000000000';
const id = new URLSearchParams(location.search).get('id');
const profiles = [
  {
    name: 'Lâm An',
    gender: 'Nữ',
    generation: 4,
    birth: '1996-01-18',
    linked: true,
    profession: 'Kiến trúc sư',
    relations: [
      ['Mẹ ruột', 2],
      ['Con ruột', 3],
    ],
  },
  {
    name: 'Lâm Thảo',
    gender: 'Nữ',
    generation: 3,
    birth: '1970-04-16',
    birthplace: 'Huế',
    profession: 'Giáo viên',
    jobTitle: 'Tổ trưởng',
    workplace: 'Trường An Bình',
    field: 'Giáo dục',
    school: 'Đại học An Bình',
    major: 'Sư phạm',
    degree: 'Cử nhân',
    graduationYear: '1992',
    relations: [
      ['Cha ruột', 4],
      ['Con ruột', 1],
    ],
  },
  {
    name: 'Lâm Bảo',
    gender: 'Nam',
    generation: 5,
    birth: '2016-05-12',
    relations: [['Mẹ ruột', 1]],
  },
  {
    name: 'Lâm Hồng Sơn',
    gender: 'Nam',
    generation: 2,
    birth: '1940',
    deceased: true,
    relations: [['Con ruột', 2]],
  },
];
const person = id === null ? profiles[1] : profiles.find((_, i) => prefix + (i + 1) === id);
// Mở trực tiếp để xem tình huống báo nhầm trong wireframe. Khi đi từ danh sách giữ đúng trạng thái ở đó.
if (id === null) {
  person.deceased = true;
  person.deathDate = '2026-12-20';
}

const root = document.querySelector('#person');
const byId = (key) => root.querySelector('#' + key);
const dialog = byId('panel');
const body = byId('panel-body');
const confirm = byId('confirm');
const form = byId('panel-form');
const fields = {
  personal: [
    ['name', 'Họ và tên', 150],
    ['gender', 'Giới tính'],
    ['birth', 'Ngày sinh'],
    ['birthplace', 'Nơi sinh', 255],
  ],
  job: [
    ['profession', 'Nghề nghiệp', 150],
    ['jobTitle', 'Chức danh', 150],
    ['workplace', 'Nơi làm việc', 255],
    ['field', 'Lĩnh vực', 150],
  ],
  study: [
    ['school', 'Trường học', 255],
    ['major', 'Chuyên ngành', 150],
    ['degree', 'Bằng cấp', 100],
    ['graduationYear', 'Năm tốt nghiệp'],
  ],
};
function element(tag, text) {
  const el = document.createElement(tag);
  el.textContent = text;
  return el;
}
// Tổ tiên có thể chỉ ghi năm sinh hoặc chưa ghi.
function yearOnly() {
  return person.birth?.length === 4;
}
function dateText(value) {
  return value?.split('-').reverse().join('/');
}
function details(key, pairs) {
  const list = byId(key);
  list.replaceChildren();
  for (const [label, value] of pairs) {
    const group = document.createElement('div');
    group.append(element('dt', label), element('dd', value || 'Chưa ghi'));
    list.append(group);
  }
}
function render() {
  document.title = person.name + ' · Hồ sơ thành viên';
  byId('profile').hidden = false;
  byId('full-name').textContent = person.name;
  byId('initials').textContent = person.name
    .split(/\s+/)
    .slice(-2)
    .map((word) => word[0])
    .join('')
    .toUpperCase();
  byId('status').textContent = person.deceased ? 'Đã mất' : 'Còn sống';
  byId('status').classList.toggle('past', Boolean(person.deceased));
  byId('meta').textContent =
    'Chi 1 · Đời ' +
    person.generation +
    (person.linked ? ' · Đã gắn tài khoản' : ' · Chưa gắn tài khoản');
  root.querySelectorAll('[data-edit]').forEach((button) => {
    button.hidden = Boolean(person.linked);
  });
  const personal = [
    ['Giới tính', person.gender],
    [yearOnly() ? 'Năm sinh' : 'Ngày sinh', dateText(person.birth)],
    ['Nơi sinh', person.birthplace],
  ];
  if (person.deceased)
    personal.push(
      ['Ngày mất', dateText(person.deathDate)],
      ['Giờ mất', person.deathTime],
      ['Nơi an táng', person.burialPlace],
    );
  details('personal', personal);
  for (const key of ['job', 'study'])
    details(
      key,
      fields[key].map(([name, label]) => [label, person[name]]),
    );
  const list = byId('relatives');
  list.replaceChildren();
  for (const [role, index] of person.relations) {
    const relative = profiles[index - 1];
    const row = document.createElement('li');
    const link = element('a', relative.name);
    link.href = 'person.html?id=' + prefix + index;
    row.append(element('span', role), link);
    if (relative.deceased) row.append(element('small', 'Đã mất'));
    list.append(row);
  }
  const hasLinks = person.relations.length > 0;
  if (!hasLinks) list.append(element('li', 'Chưa có quan hệ.'));
  byId('view-relations').hidden = byId('unlink').hidden = !hasLinks;
  byId('remove').disabled = hasLinks;
  byId('blocked').hidden = !hasLinks;
  byId('toggle-death').textContent = person.deceased ? 'Bỏ đánh dấu đã mất' : 'Đánh dấu đã mất';
}
let timer;
function notify(message) {
  const notice = byId('notice');
  clearTimeout(timer);
  notice.textContent = message;
  notice.hidden = false;
  timer = setTimeout(() => {
    notice.hidden = true;
  }, 4000);
}
function openPanel(title, action, onConfirm) {
  byId('panel-title').textContent = title;
  body.replaceChildren();
  confirm.hidden = !action;
  confirm.textContent = action;
  byId('cancel').textContent = action ? 'Hủy' : 'Đóng';
  form.onsubmit = (event) => {
    event.preventDefault();
    if (action && onConfirm(new FormData(form)) === false) return;
    dialog.close();
  };
}
function inputFor(name, label, type = 'text', options = []) {
  const wrapper = element('label', label);
  const input = document.createElement(options.length ? 'select' : 'input');
  input.name = name;
  for (const [value, text] of options) input.add(new Option(text, value));
  if (!options.length) input.type = type;
  wrapper.append(input);
  body.append(wrapper);
  return input;
}
function today() {
  const now = new Date();
  return [
    now.getFullYear(),
    String(now.getMonth() + 1).padStart(2, '0'),
    String(now.getDate()).padStart(2, '0'),
  ].join('-');
}
function edit(key, title) {
  if (person.linked) return;
  openPanel(title, 'Xem thử thay đổi', (data) => {
    for (const [name, value] of data) person[name] = value.trim();
    render();
    notify('Đã cập nhật bản xem thử.');
  });
  for (const [name, label, length] of fields[key]) {
    const birthYear = name === 'birth' && yearOnly();
    const type =
      birthYear || name === 'graduationYear' ? 'number' : name === 'birth' ? 'date' : 'text';
    const options = name === 'gender' ? ['Nam', 'Nữ', 'Khác'].map((g) => [g, g]) : [];
    const field = inputFor(name, birthYear ? 'Năm sinh' : label, type, options);
    field.required = ['name', 'gender', 'birth', 'profession', 'school'].includes(name);
    if (length) field.maxLength = length;
    if (type === 'text' && field.required) field.pattern = '.*\\S.*';
    if (type === 'date') field.max = person.deathDate || today();
    if (type === 'number') {
      field.min = '1';
      field.max = today().slice(0, 4);
    }
    field.value = person[name] || '';
  }
  dialog.showModal();
}
byId('cancel').onclick = () => dialog.close();
root.querySelectorAll('[data-edit]').forEach((button) => {
  button.onclick = () => edit(button.dataset.edit, button.textContent.trim());
});
byId('view-relations').onclick = () => {
  openPanel('Quan hệ của ' + person.name);
  for (const [role, index] of person.relations) {
    body.append(element('p', role + ': ' + profiles[index - 1].name));
  }
  dialog.showModal();
};
byId('unlink').onclick = () => {
  openPanel('Gỡ quan hệ của ' + person.name + '?', 'Xác nhận gỡ', (data) => {
    person.relations.splice(Number(data.get('relation')), 1);
    render();
    notify('Đã gỡ quan hệ trong bản xem thử.');
  });
  inputFor(
    'relation',
    'Chọn quan hệ cần gỡ',
    'text',
    person.relations.map(([role, index], i) => [i, role + ' · ' + profiles[index - 1].name]),
  );
  body.append(element('p', 'Gỡ liên kết sẽ không xóa hồ sơ của hai người.'));
  dialog.showModal();
};
byId('toggle-death').onclick = () => {
  const undo = person.deceased;
  openPanel(
    (undo ? 'Bỏ đánh dấu đã mất cho ' : 'Đánh dấu đã mất cho ') + person.name + '?',
    undo ? 'Xác nhận bỏ đánh dấu' : 'Xác nhận đánh dấu',
    (data) => {
      person.deceased = !undo;
      person.deathDate = undo ? null : data.get('deathDate');
      person.deathTime = undo ? null : data.get('deathTime');
      person.burialPlace = undo ? null : data.get('burialPlace').trim();
      render();
      notify('Đã cập nhật tình trạng trong bản xem thử.');
    },
  );
  if (undo) {
    body.append(
      element(
        'p',
        'Hồ sơ sẽ trở lại trạng thái còn sống. Ngày, giờ mất, nơi an táng và ngày giỗ âm sẽ được xóa. Hệ thống sẽ ghi nhật ký thay đổi.',
      ),
    );
    body.append(
      element('p', 'Nếu tài khoản bị khóa, chỉ Quản trị viên có thể mở lại tại trang quản trị.'),
    );
    if (!person.birth || yearOnly()) {
      body.append(
        element('p', 'Cần có đủ ngày, tháng và năm sinh để chuyển hồ sơ về trạng thái còn sống.'),
      );
      confirm.hidden = true;
    }
  } else {
    const date = inputFor('deathDate', 'Ngày mất', 'date');
    date.required = true;
    date.min = yearOnly() ? person.birth + '-01-01' : person.birth || '';
    date.max = today();
    inputFor('deathTime', 'Giờ mất (nếu biết)', 'time');
    inputFor('burialPlace', 'Nơi an táng').maxLength = 255;
  }
  dialog.showModal();
};
byId('remove').onclick = () => {
  if (person.relations.length) return;
  openPanel('Xóa hồ sơ ' + person.name + '?', 'Xác nhận xóa', () => {
    byId('profile').hidden = true;
    byId('missing').hidden = false;
    notify('Đã ẩn hồ sơ trong bản xem thử.');
  });
  body.append(
    element(
      'p',
      'Hồ sơ sẽ không còn xuất hiện trong danh sách. Thao tác này chỉ mô phỏng việc xóa mềm.',
    ),
  );
  dialog.showModal();
};
if (person) render();
else byId('missing').hidden = false;
