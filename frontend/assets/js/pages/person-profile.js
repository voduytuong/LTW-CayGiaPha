import { api } from '../core/api.js';
import { genderNames, initials, element, reportError } from './person-common.js';

const $ = (id) => document.getElementById(id);
const edit = document.querySelector('[data-edit="personal"]');
const remove = $('remove');
const profileEdits = document.querySelectorAll('[data-edit-profile]');
const relationshipActions = $('relationship-actions');
let photoUrl;
function releasePhoto() {
  if (photoUrl) URL.revokeObjectURL(photoUrl);
  photoUrl = null;
}
window.addEventListener('pagehide', (e) => {
  if (!e.persisted) releasePhoto();
});

async function photo(person, uploaded) {
  const target = $('initials');
  target.textContent = initials(person.fullName);
  releasePhoto();
  delete target.dataset.avatar;
  if (!person.avatarMediaId) return;
  const id = person.avatarMediaId;
  target.dataset.avatar = id;
  try {
    // GET hồ sơ chỉ có avatarMediaId. Dùng URL của PR 48 khi mở lại trang.
    const media =
      uploaded?.id === id
        ? uploaded
        : { url: '/api/v1/media/' + encodeURIComponent(id) + '/content' };
    const blob = await api.getBlob(media.url);
    if (target.dataset.avatar !== id) return;
    const img = element('img');
    img.alt = '';
    photoUrl = URL.createObjectURL(blob);
    img.src = photoUrl;
    target.replaceChildren(img);
  } catch (error) {
    reportError(error);
  }
}

function dateLabel(value) {
  return value?.split('-').reverse().join('/');
}

function lunarLabel(value) {
  if (value) return [value.day, value.month, value.year].join('/') + (value.leap ? ' (nhuận)' : '');
}

function fields(id, pairs) {
  const box = $(id);
  box.replaceChildren();
  for (const [key, value] of pairs) {
    if (value == null || value === '') continue;
    box.append(element('dt', key), element('dd', value));
  }
  if (!box.children.length)
    box.append(element('dt', 'Thông tin'), element('dd', 'Chưa có dữ liệu hiển thị'));
}

export function render(p, ctx, media) {
  document.title = p.fullName + ' · Hồ sơ thành viên';
  $('full-name').textContent = p.fullName;
  const dead = p.isDeceased || p.deathDate || p.burialPlace;
  $('status').hidden = !dead && p.isDeceased !== false;
  $('status').textContent = dead ? 'Đã mất' : 'Còn sống';
  $('status').classList.toggle('past', !!dead);
  $('meta').textContent = [
    ctx.byId.get(p.branchId)?.name,
    p.generation && 'Đời ' + p.generation,
    p.birthYear && 'Sinh năm ' + p.birthYear,
  ]
    .filter(Boolean)
    .join(' · ');
  photo(p, media);
  fields('personal', [
    ['Giới tính', genderNames[p.gender]],
    [p.birthDate ? 'Ngày sinh' : 'Năm sinh', dateLabel(p.birthDate) || p.birthYear],
    ['Ngày sinh âm', lunarLabel(p.birthLunarDate)],
    ['Nơi sinh', p.birthplace],
    ['Tỉnh/thành', p.currentProvince],
    ['Địa chỉ', p.currentAddress],
    ['Điện thoại', p.phone],
    ['Email', p.email],
    ['Ngày mất', dateLabel(p.deathDate)],
    ['Ngày mất âm', lunarLabel(p.deathLunarDate)],
    ['Giờ mất', p.deathTime],
    ['Nơi an táng', p.burialPlace],
    [
      'Ngày giỗ âm lịch',
      p.anniversary &&
        [p.anniversary.deathLunarDay, p.anniversary.deathLunarMonth].join('/') +
          (p.anniversary.deathLunarLeap ? ' (nhuận)' : ''),
    ],
    ['Tổ chức giỗ', p.holdAnniversary == null ? null : p.holdAnniversary ? 'Có' : 'Không'],
    ['Ghi chú', p.note],
  ]);
  fields('job', [
    ['Nghề nghiệp', p.profession],
    ['Chức danh', p.jobTitle],
    ['Nơi làm việc', p.workplace],
    ['Lĩnh vực', p.field],
  ]);
  fields('study', [
    ['Trường học', p.school],
    ['Chuyên ngành', p.major],
    ['Bằng cấp', p.degree],
    ['Năm tốt nghiệp', p.graduationYear],
  ]);
  const managed = !!p.id && typeof p.isDeceased === 'boolean' && ctx.manages(p.branchId);
  const list = $('relatives');
  list.replaceChildren();
  for (const rel of p.relationships || []) {
    const li = element('li');
    const link = element('a', rel.fullName);
    link.href = ctx.profileLink(rel.personId);
    li.append(element('span', rel.relationship), link);
    if (rel.marriageStatus)
      li.append(
        element(
          'small',
          { MARRIED: 'Kết hôn', WIDOWED: 'Góa', DIVORCED: 'Ly hôn' }[rel.marriageStatus],
        ),
      );
    if (managed) {
      if (rel.marriageId) {
        if (rel.marriageStatus === 'MARRIED') {
          const divorce = element('button', 'Ghi ly hôn', 'link');
          divorce.type = 'button';
          divorce.dataset.divorce = rel.marriageId;
          li.append(divorce);
        }
        const unlink = element('button', 'Gỡ liên kết', 'link');
        unlink.type = 'button';
        unlink.dataset.unlinkMarriage = rel.marriageId;
        li.append(unlink);
      } else if (rel.relationship?.startsWith('Cha') || rel.relationship?.startsWith('Mẹ')) {
        const unlink = element('button', 'Gỡ liên kết', 'link');
        unlink.type = 'button';
        unlink.dataset.unlinkParent = rel.personId;
        unlink.dataset.parentSide = 'child';
        li.append(unlink);
      } else if (rel.relationship?.startsWith('Con')) {
        const unlink = element('button', 'Gỡ liên kết', 'link');
        unlink.type = 'button';
        unlink.dataset.unlinkParent = rel.personId;
        unlink.dataset.parentSide = 'parent';
        li.append(unlink);
      }
    }
    list.append(li);
  }
  if (!list.children.length) list.append(element('li', 'Chưa có quan hệ hiển thị.'));
  const canEdit = ctx.owns(p) || (managed && !p.email);
  edit.hidden = !canEdit;
  profileEdits.forEach((button) => {
    button.hidden = !canEdit;
  });
  remove.hidden = !managed;
  remove.disabled = !!p.relationships?.length;
  $('blocked').hidden = !managed || !remove.disabled;
  relationshipActions.hidden = !managed;
  document.querySelector('[data-add-marriage]').hidden = p.isDeceased === true;
  $('mark-death').hidden = !managed || p.isDeceased !== false;
  $('clear-death').hidden = !managed || p.isDeceased !== true;
  $('profile').hidden = false;
}
