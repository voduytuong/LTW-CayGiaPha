/** Phần dùng chung của events.html và event.html: câu chữ, quyền sửa, biểu mẫu tạo và sửa (FR-54). */
import { api } from '../core/api.js';
import { showToast } from '../core/ui.js';

export const TYPE_NAMES = {
  ANNIVERSARY: 'Giỗ',
  MEETING: 'Họp họ',
  WEDDING: 'Cưới hỏi',
  OTHER: 'Khác',
};

const VIETNAM_HOURS = 7;
const timeZone = 'Asia/Ho_Chi_Minh';
const dayFormat = new Intl.DateTimeFormat('vi-VN', {
  weekday: 'long',
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  timeZone,
});
const timeFormat = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
  timeZone,
});

/** Quản trị viên không thuộc dòng họ nào nên không có danh sách chi. */
export async function loadBranches(membership) {
  if (!membership) return [];
  try {
    return await api.get(`/families/${membership.familyId}/branches`);
  } catch (error) {
    showToast(error.message, 'error');
    return [];
  }
}

function formatEventTime({ startAt, endAt, lunarDate }) {
  const start = new Date(startAt);
  let text = `${dayFormat.format(start)}, ${timeFormat.format(start)}`;
  if (endAt) {
    const end = new Date(endAt);
    const sameDay = dayFormat.format(start) === dayFormat.format(end);
    text += ` đến ${timeFormat.format(end)}${sameDay ? '' : ` ${dayFormat.format(end)}`}`;
  }
  if (lunarDate) {
    const { day, month, leap, canChi } = lunarDate;
    text += ` (âm lịch ${day}/${month}${leap ? ' nhuận' : ''} ${canChi})`;
  }
  return text;
}

/** Loại, phạm vi, thời gian, địa điểm trên một dòng. */
export function describeEvent(event, branches) {
  const scope = event.branchId
    ? (branches.find((branch) => branch.id === event.branchId)?.name ?? 'Một chi')
    : 'Cả dòng họ';
  return [TYPE_NAMES[event.eventType], scope, formatEventTime(event), event.location]
    .filter(Boolean)
    .join(' · ');
}

/** Người tạo, Trưởng họ, Trưởng chi với sự kiện của chi mình hoặc chi con. Quyền thật do máy chủ kiểm tra. */
export function canEdit(event, { user, membership }, branches) {
  if (!membership || membership.familyHead || event.createdBy === user.id) return true;
  if (membership.role !== 'BRANCH_ADMIN') return false;
  let id = event.branchId;
  while (id && id !== membership.branchId) {
    id = branches.find((branch) => branch.id === id)?.parentBranchId;
  }
  return Boolean(id);
}

/** Ô datetime-local không có múi giờ: luôn hiểu là giờ Việt Nam, dù máy người dùng đặt giờ nước khác. */
const toIso = (value) => (value ? new Date(`${value}:00+07:00`).toISOString() : null);
const toInput = (iso) =>
  iso ? new Date(Date.parse(iso) + VIETNAM_HOURS * 3600000).toISOString().slice(0, 16) : '';

function readForm(form) {
  const values = Object.fromEntries(new FormData(form));
  return {
    eventType: values.eventType,
    branchId: values.branchId || null,
    memorialPersonId: values.memorialPersonId || null,
    title: values.title.trim(),
    startAt: toIso(values.startAt),
    endAt: toIso(values.endAt),
    location: values.location.trim() || null,
    description: values.description.trim() || null,
  };
}

/** Người đã mất mà người đang đăng nhập được xem; máy chủ đã bỏ trẻ dưới 16 tuổi với Thành viên. */
async function loadDeceased(familyId) {
  const people = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const params = { isDeceased: true, page, size: 100 };
    const result = await api.getPage(`/families/${familyId}/persons`, params);
    people.push(...result.items);
    totalPages = result.totalPages;
    page += 1;
  }
  return people;
}

function select(field, value, label) {
  if (value && ![...field.options].some((option) => option.value === value)) {
    field.add(new Option(label, value));
  }
  field.value = value ?? '';
}

/**
 * Gắn biểu mẫu tạo, sửa. save(dữ liệu) gọi API rồi vẽ lại trang; ném lỗi thì câu lỗi hiện trong biểu mẫu.
 * Trả hàm mở biểu mẫu: open() để tạo, open(event) để sửa.
 */
export function initEventForm(dialog, { membership, branches, save }) {
  const form = dialog.querySelector('form');
  const fields = form.elements;
  const errorText = form.querySelector('.form-error');
  const submit = form.querySelector('[type=submit]');
  const memorialGroup = form.querySelector('[data-memorial]');
  let editing = null;
  let deceased = null;

  for (const branch of branches) fields.branchId.add(new Option(branch.name, branch.id));

  /** Tải danh sách một lần, ở lần đầu chọn loại Giỗ; tải lỗi thì lần chọn sau tải lại. */
  function fillDeceased() {
    deceased ??= loadDeceased(membership.familyId).then(
      (people) => {
        for (const { id, fullName, birthYear, deathDate } of people) {
          const years = `${birthYear ?? '?'}–${deathDate?.slice(0, 4) ?? '?'}`;
          fields.memorialPersonId.add(new Option(`${fullName} · ${years}`, id));
        }
      },
      (error) => {
        deceased = null;
        errorText.textContent = error.message;
      },
    );
    return deceased;
  }

  // Chỉ loại Giỗ mới có người được giỗ
  async function toggleMemorial() {
    const field = fields.memorialPersonId;
    const anniversary = fields.eventType.value === 'ANNIVERSARY';
    memorialGroup.hidden = !anniversary;
    field.disabled = !anniversary;
    if (!anniversary) return;
    if (membership) await fillDeceased();
    select(field, field.value || editing?.memorialPersonId, 'Giữ người hiện tại');
  }

  fields.eventType.addEventListener('change', toggleMemorial);
  form.querySelector('[data-close]').addEventListener('click', () => dialog.close());
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submit.disabled) return; // bấm Lưu hai lần chỉ gửi một lần
    submit.disabled = true;
    errorText.textContent = '';
    try {
      await save(readForm(form));
      dialog.close();
    } catch (error) {
      errorText.textContent = Object.values(error.details ?? {})[0] ?? error.message;
    } finally {
      submit.disabled = false;
    }
  });

  return (event = null) => {
    editing = event;
    form.reset();
    errorText.textContent = '';
    if (event) {
      for (const name of ['eventType', 'title', 'location', 'description']) {
        fields[name].value = event[name] ?? '';
      }
      fields.startAt.value = toInput(event.startAt);
      fields.endAt.value = toInput(event.endAt);
      select(fields.branchId, event.branchId, 'Giữ chi hiện tại');
    }
    dialog.showModal();
    toggleMemorial();
  };
}
