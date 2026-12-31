import { initMemberLayout } from '../core/layout.js';
import { api } from '../core/api.js';
import { familyContext, genderNames, initials, element, reportError } from './person-common.js';
import { editor } from './person-form.js';

const filters = document.querySelector('#filters');
const summary = document.querySelector('#summary');
const results = document.querySelector('#results');
const empty = document.querySelector('#empty');
const add = document.querySelector('#open-add');
const [prev, next] = document.querySelectorAll('.members .pager button');

function memberRow(p, ctx) {
  const row = document.createElement('tr');
  function cell(text, label) {
    const td = element('td', text);
    if (label) td.dataset.label = label;
    row.append(td);
    return td;
  }
  const name = element('div', null, 'name');
  const badge = element('span', initials(p.fullName), 'initials');
  badge.setAttribute('aria-hidden', 'true');
  name.append(badge, element('strong', p.fullName));
  cell().append(name);
  cell(p.birthYear ?? '—', 'Năm sinh');
  cell(ctx.byId.get(p.branchId)?.name ?? '—', 'Chi');
  cell(p.generation ?? '—', 'Đời');
  cell(genderNames[p.gender] ?? '—', 'Giới tính');
  const status = cell();
  // Không suy đoán tình trạng khi máy chủ đã che thông tin.
  if (typeof p.isDeceased === 'boolean' || p.deathDate || p.burialPlace) {
    const past = p.isDeceased || p.deathDate || p.burialPlace;
    status.append(element('span', past ? 'Đã mất' : 'Còn sống', past ? 'badge past' : 'badge'));
  } else status.textContent = '—';
  const view = cell();
  if (p.id) {
    const link = element('a', 'Xem', 'view');
    link.href = ctx.profileLink(p.id);
    link.setAttribute('aria-label', 'Xem hồ sơ ' + p.fullName);
    view.append(link);
  } else {
    // Hồ sơ trẻ em chỉ có ba trường và không có mã để tải thêm.
    const details = element('details');
    details.append(element('summary', 'Quan hệ'));
    for (const rel of p.relationships || [])
      details.append(element('p', rel.relationship + ' · ' + rel.fullName));
    if (!p.relationships?.length) details.append(element('p', 'Chưa có quan hệ.'));
    view.append(details);
  }
  return row;
}

async function start() {
  const { user, membership } = await initMemberLayout();
  const ctx = await familyContext(user, membership);
  for (const b of ctx.branches) filters.elements.branchId.add(new Option(b.name, b.id));
  let page = 0;
  let sequence = 0;
  let timer;
  async function load(index = 0) {
    clearTimeout(timer);
    const id = ++sequence;
    const params = Object.fromEntries(new FormData(filters));
    params.q = params.q.trim();
    document.querySelector('#reset').hidden = !Object.values(params).some(Boolean);
    prev.disabled = next.disabled = true;
    empty.hidden = true;
    results.replaceChildren();
    summary.textContent = 'Đang tải danh sách…';
    results.setAttribute('aria-busy', 'true');
    try {
      const data = await api.getPage(ctx.path + '/persons', { ...params, page: index, size: 20 });
      if (id !== sequence) return;
      page = data.page;
      results.replaceChildren(...data.items.map((p) => memberRow(p, ctx)));
      prev.disabled = page === 0;
      next.disabled = page + 1 >= data.totalPages;
      empty.hidden = !!data.items.length;
      const offset = page * data.size;
      summary.textContent = data.items.length
        ? offset +
          1 +
          '–' +
          (offset + data.items.length) +
          ' trong ' +
          data.totalElements +
          ' hồ sơ'
        : '0 hồ sơ';
    } catch (error) {
      if (id !== sequence) return;
      summary.textContent = 'Không tải được danh sách. Nhấn Lọc để thử lại.';
      reportError(error);
    } finally {
      if (id === sequence) results.removeAttribute('aria-busy');
    }
  }
  prev.addEventListener('click', () => load(page - 1));
  next.addEventListener('click', () => load(page + 1));
  filters.addEventListener('submit', (event) => {
    event.preventDefault();
    load();
  });
  filters.addEventListener('reset', () => requestAnimationFrame(() => load()));
  filters.elements.q.addEventListener('input', () => {
    clearTimeout(timer);
    timer = setTimeout(() => filters.requestSubmit(), 300);
  });
  if (ctx.manager) {
    const open = editor(ctx, (saved) => location.assign(ctx.profileLink(saved.id)));
    add.hidden = false;
    add.addEventListener('click', () => open());
  }
  await load();
}

start().catch((error) => {
  summary.textContent = 'Không tải được danh sách.';
  reportError(error);
});
