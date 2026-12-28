// Dữ liệu giả; khi có API chỉ đổi nguồn dữ liệu.
const sample = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Họ Nguyễn (mẫu)',
  description: 'Dòng họ dùng để dựng giao diện.',
  branches: [
    { id: 'a1b2c3d4-e5f6-4789-8abc-123456789001', name: 'Chi 1', parentBranchId: null },
    { id: 'a1b2c3d4-e5f6-4789-8abc-123456789002', name: 'Chi 2', parentBranchId: null },
    {
      id: 'a1b2c3d4-e5f6-4789-8abc-123456789003',
      name: 'Nhánh 1.1',
      parentBranchId: 'a1b2c3d4-e5f6-4789-8abc-123456789001',
    },
  ],
};
const $ = (s) => document.querySelector(s);

const byId = new Map(sample.branches.map((b) => [b.id, b]));
for (const b of sample.branches) {
  const tr = $('#branches').insertRow();
  // Người lập chi, trưởng chi, số thành viên: chờ API.
  for (const text of [b.name, byId.get(b.parentBranchId)?.name ?? '—', '—', '—', '—']) {
    tr.insertCell().textContent = text;
  }
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.textContent = 'Sao chép mã';
  btn.addEventListener('click', () => copy(btn, b.id));
  tr.insertCell().append(btn);
}
async function copy(btn, text) {
  const label = btn.textContent;
  try {
    await navigator.clipboard.writeText(text);
  } catch {
    window.prompt('Trình duyệt chưa cho chép tự động. Hãy chép mã này:', text);
    return;
  }
  btn.textContent = 'Đã chép';
  btn.disabled = true;
  setTimeout(() => {
    btn.textContent = label;
    btn.disabled = false;
  }, 2000);
}
$('#family').elements.name.value = sample.name;
$('#family').elements.description.value = sample.description;
$('#family').addEventListener('submit', (e) => e.preventDefault());
$('#code').textContent = sample.id;
$('#count').textContent = `Danh sách chi (${sample.branches.length})`;
$('#copy').addEventListener('click', (e) => copy(e.target, sample.id));
$('#copy-link').addEventListener('click', (e) => {
  copy(e.target, new URL(`join-family.html?joinCode=${sample.id}`, location.href).href);
});
$('#status').hidden = true;
$('#content').hidden = false;
