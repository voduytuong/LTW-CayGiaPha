import { api } from '../core/api.js';
import { requireManager } from '../core/guard.js';
import { renderLayout } from '../core/layout.js';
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

/** Xóa câu lỗi cũ, khóa nút, chạy thao tác; lỗi theo ô hiện dưới ô, lỗi khác hiện ở đầu trang. */
async function run(button, action, form) {
  status.textContent = '';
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
    if (!shown) status.textContent = error.message;
  } finally {
    if (button) button.disabled = false;
  }
}

/** Mã các chi người này được sửa: Trưởng họ mọi chi, Trưởng chi chi mình và chi con. */
function manageableIds(branches) {
  if (membership.familyHead) return new Set(branches.map((b) => b.id));
  const ids = new Set(membership.branchId ? [membership.branchId] : []);
  let size;
  do {
    size = ids.size;
    for (const b of branches) if (ids.has(b.parentBranchId)) ids.add(b.id);
  } while (ids.size > size);
  return ids;
}

function parentOptions(current) {
  const options = all.filter((b) => manageable.has(b.id) || b.id === current);
  const root = membership.familyHead || (editing && !editing.parentBranchId);
  branchForm.elements.parentBranchId.replaceChildren(
    ...(root ? [new Option('Không có (chi gốc)', '')] : []),
    ...options.filter((b) => b.id !== editing?.id).map((b) => new Option(b.name, b.id)),
  );
  if (current) branchForm.elements.parentBranchId.value = current;
}

function button(text, onClick) {
  const btn = document.createElement('button');
  btn.type = 'button';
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
  manageable = manageableIds(branches);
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
    const actions = tr.insertCell();
    actions.append(button('Sao chép mã', (btn) => copy(btn, b.id)));
    if (!manageable.has(b.id)) continue;
    actions.append(
      button('Sửa', () => {
        editing = b;
        $('#branch-title').textContent = `Sửa ${b.name}`;
        branchForm.elements.name.value = b.name;
        parentOptions(b.parentBranchId);
        branchForm.elements.name.focus();
      }),
      button('Xóa', async (btn) => {
        if (!(await showConfirm(`Xóa ${b.name}?`, 'Xóa chi', 'Xóa'))) return;
        run(btn, async () => {
          await api.delete(`/branches/${b.id}`);
          resetBranchForm();
          await loadBranches();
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
      if (editing) {
        const body = {};
        if (name !== editing.name) body.name = name;
        if (parent !== (editing.parentBranchId ?? null)) body.parentBranchId = parent;
        if (Object.keys(body).length) await api.patch(`/branches/${editing.id}`, body);
      } else {
        await api.post(`/families/${familyId}/branches`, { name, parentBranchId: parent });
      }
      resetBranchForm();
      await loadBranches();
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

const session = await requireManager();
membership = session.membership;
renderLayout(session);
if (!membership) {
  status.textContent = 'Quản trị viên không thuộc dòng họ nào.';
} else {
  run(null, async () => {
    familyId = membership.familyId;
    original = await api.get(`/families/${familyId}`);
    familyForm.elements.name.value = original.name;
    familyForm.elements.description.value = original.description ?? '';
    for (const field of familyForm.elements) field.disabled = !membership.familyHead;
    $('#code').textContent = familyId;
    await loadBranches();
    $('#content').hidden = false;
  });
}
