import { api } from '../core/api.js';
import { initMemberLayout } from '../core/layout.js';
import { showToast } from '../core/ui.js';
import { describeEvent, initEventForm, loadBranches } from './event-common.js';

const { membership } = await initMemberLayout();
const branches = await loadBranches(membership);

const list = document.querySelector('#list');
const notice = document.querySelector('#notice');
const type = document.querySelector('#type');
const prev = document.querySelector('#prev');
const next = document.querySelector('#next');
let page = 0;

async function load() {
  notice.textContent = 'Đang tải…';
  try {
    const result = await api.getPage('/events', { type: type.value, page, size: 20 });
    list.replaceChildren(...result.items.map(toItem));
    notice.textContent = result.items.length ? '' : 'Chưa có sự kiện nào.';
    prev.disabled = page === 0;
    next.disabled = page + 1 >= result.totalPages;
  } catch (error) {
    list.replaceChildren();
    notice.textContent = error.message;
  }
}

function toItem(event) {
  const item = document.createElement('li');
  item.className = 'card';
  const link = document.createElement('a');
  link.href = `event.html?id=${encodeURIComponent(event.id)}`;
  link.textContent = event.title;
  const info = document.createElement('p');
  info.textContent = describeEvent(event, branches);
  item.append(link, info);
  return item;
}

const openForm = initEventForm(document.querySelector('#dialog'), {
  membership,
  branches,
  save: async (data) => {
    await api.post('/events', data);
    showToast('Đã tạo sự kiện');
    page = 0;
    await load();
  },
});

type.addEventListener('change', () => {
  page = 0;
  load();
});
prev.addEventListener('click', () => {
  page -= 1;
  load();
});
next.addEventListener('click', () => {
  page += 1;
  load();
});
document.querySelector('#open-form').addEventListener('click', () => openForm());

load();
