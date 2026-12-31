import { api } from '../core/api.js';
import { requireManager } from '../core/guard.js';
import { refreshUnreadCount, renderLayout } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';

const $ = (s) => document.querySelector(s);
const status = $('#status');
const familyForm = $('#family');
const branchForm = $('#branch');
let familyId;
let membership;
let original;
let editing = null;
let all = [];
let manageable = new Set();

async function copy(btn, text) {
  const label = btn.textContent;
  try {
    await navigator.clipboard.writeText(text);
  } catch {
    window.prompt('Trình duyệt chưa cho chép tự động. Hãy chép nội dung này:', text);
    return;
  }
  btn.textContent = 'Đã chép';
  btn.disabled = true;
  setTimeout(() => {
    btn.textContent = label;
    btn.disabled = false;
  }, 2000);
}

/** Xóa câu lỗi cũ, khóa nút, chạy thao tác; lỗi theo ô hiện dưới ô, lỗi khác hiện bằng toast để cuộn tới đâu cũng thấy. */
async function run(button, action, form) {
  const slots = [...(form?.querySelectorAll('.error') ?? [])];
  for (const slot of slots) slot.textContent = '';
  if (button) button.disabled = true;
  try {
    await action();
  } catch (error) {
    let shown = false;
    for (const slot of slots) {
      const message = error.details?.[slot.dataset.for];
      if (message) {
        slot.textContent = message;
        shown = true;
      }
    }
    if (!shown) showToast(error.message, 'error');
  } finally {
    if (button) button.disabled = false;
  }
}

/** Các chi trong ids cùng mọi chi con, cháu của chúng. */
function withDescendants(ids) {
  const found = new Set(ids);
  let size;
  do {
    size = found.size;
    for (const b of all) if (found.has(b.parentBranchId)) found.add(b.id);
  } while (found.size > size);
  return found;
}

/** Mã các chi người này được sửa: Trưởng họ mọi chi, Trưởng chi chi mình và chi con. */
function manageableIds() {
  if (membership.familyHead) return new Set(all.map((b) => b.id));
  return withDescendants(membership.branchId ? [membership.branchId] : []);
}

function parentOptions(current) {
  // Chi con, cháu không làm chi cha được (FR-18), nên không đưa vào danh sách
  const excluded = withDescendants(editing ? [editing.id] : []);
  const options = all.filter(
    (b) => (manageable.has(b.id) || b.id === current) && !excluded.has(b.id),
  );
  const root = membership.familyHead || (editing && !editing.parentBranchId);
  branchForm.elements.parentBranchId.replaceChildren(
    ...(root ? [new Option('Không có (chi gốc)', '')] : []),
    ...options.map((b) => new Option(b.name, b.id)),
  );
  if (current) branchForm.elements.parentBranchId.value = current;
}

function button(text, onClick) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'btn btn-outline';
  btn.textContent = text;
  btn.addEventListener('click', () => onClick(btn));
  return btn;
}

function resetBranchForm() {
  editing = null;
  branchForm.reset();
}

async function loadBranches() {
  const branches = await api.get(`/families/${familyId}/branches`);
  const names = new Map(branches.map((b) => [b.id, b.name]));
  all = branches;
  manageable = manageableIds();
  parentOptions();
  $('#count').textContent = `Danh sách chi (${branches.length})`;
  $('#branches').replaceChildren();
  for (const b of branches) {
    const head = b.headPersonName
      ? `${b.headPersonName} (${b.headHasAccount ? 'đã' : 'chưa'} có tài khoản)`
      : '—';
    const tr = $('#branches').insertRow();
    const cells = [
      ['Tên chi', b.name],
      ['Chi cha', names.get(b.parentBranchId) ?? '—'],
      ['Người lập chi', b.originPersonName ?? '—'],
      ['Trưởng chi', head],
      ['Thành viên', b.memberCount],
    ];
    for (const [label, value] of cells) {
      const td = tr.insertCell();
      td.dataset.label = label;
      td.textContent = value;
    }
    const actions = document.createElement('div');
    actions.className = 'btn-group';
    tr.insertCell().append(actions);
    actions.append(button('Sao chép mã', (btn) => copy(btn, b.id)));
    if (!manageable.has(b.id)) continue;
    actions.append(
      button('Sửa', () => {
        editing = b;
        $('#branch-title').textContent = `Sửa ${b.name}`;
        branchForm.elements.name.value = b.name;
        branchForm.elements.description.value = b.description ?? '';
        parentOptions(b.parentBranchId);
        branchForm.elements.name.focus();
      }),
      button('Xóa', async (btn) => {
        if (!(await showConfirm(`Xóa ${b.name}?`, 'Xóa chi', 'Xóa'))) return;
        run(btn, async () => {
          await api.delete(`/branches/${b.id}`);
          resetBranchForm();
          await loadBranches();
          showToast(`Đã xóa ${b.name}.`);
        });
      }),
    );
  }
}

familyForm.addEventListener('submit', (e) => {
  e.preventDefault();
  run(
    e.submitter,
    async () => {
      const name = familyForm.elements.name.value.trim();
      const description = familyForm.elements.description.value;
      const body = {};
      if (name !== original.name) body.name = name;
      if (description !== (original.description ?? '')) body.description = description;
      if (Object.keys(body).length) original = await api.patch(`/families/${familyId}`, body);
      const sidebarTitle = $('.sidebar-title');
      if (sidebarTitle) sidebarTitle.textContent = original.name;
      showToast('Đã lưu.');
    },
    familyForm,
  );
});

branchForm.addEventListener('submit', (e) => {
  e.preventDefault();
  run(
    e.submitter,
    async () => {
      const parent = branchForm.elements.parentBranchId.value || null;
      const name = branchForm.elements.name.value.trim();
      const description = branchForm.elements.description.value.trim();
      if (editing) {
        const body = {};
        if (name !== editing.name) body.name = name;
        if (parent !== (editing.parentBranchId ?? null)) body.parentBranchId = parent;
        if (description !== (editing.description ?? '')) body.description = description || null;
        if (Object.keys(body).length) await api.patch(`/branches/${editing.id}`, body);
      } else {
        await api.post(`/families/${familyId}/branches`, {
          name,
          parentBranchId: parent,
          description: description || null,
        });
      }
      resetBranchForm();
      await loadBranches();
      showToast(`Đã lưu ${name}.`);
    },
    branchForm,
  );
});
branchForm.addEventListener('reset', () => {
  editing = null;
  $('#branch-title').textContent = 'Tạo chi';
  // Đợi trình duyệt trả các ô về mặc định rồi mới dựng lại danh sách chi cha.
  setTimeout(() => parentOptions());
});
$('#copy').addEventListener('click', (e) => copy(e.target, familyId));
$('#copy-link').addEventListener('click', (e) => {
  const link = new URL(`join-family.html?joinCode=${familyId}`, location.href);
  copy(e.target, link.href);
});

async function start() {
  const session = await requireManager();
  membership = session.membership;
  renderLayout(session);
  refreshUnreadCount();
  if (!membership) {
    status.textContent = 'Quản trị viên không thuộc dòng họ nào.';
    return;
  }
  familyId = membership.familyId;
  original = await api.get(`/families/${familyId}`);
  familyForm.elements.name.value = original.name;
  familyForm.elements.description.value = original.description ?? '';
  for (const field of familyForm.elements) field.disabled = !membership.familyHead;
  $('#code').textContent = familyId;
  await loadBranches();
  status.textContent = '';
  $('#content').hidden = false;
}

start().catch((error) => {
  status.className = 'form-error';
  status.textContent = error.message;
});
