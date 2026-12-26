// Dữ liệu giả; khi có API chỉ đổi nguồn dữ liệu.
const sample = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Họ Nguyễn (mẫu)',
  description: 'Dòng họ dùng để dựng giao diện.',
  branches: [
    { id: 'b1', name: 'Chi 1', parentBranchId: null },
    { id: 'b2', name: 'Chi 2', parentBranchId: null },
    { id: 'b3', name: 'Nhánh 1.1', parentBranchId: 'b1' },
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
  await navigator.clipboard.writeText(text);
  btn.textContent = 'Đã chép';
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
