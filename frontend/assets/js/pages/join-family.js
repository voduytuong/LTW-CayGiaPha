// Trang tĩnh: khi có api.js sẽ gọi POST /families và POST /join-requests.
const status = document.querySelector('#status');
for (const form of document.querySelectorAll('form')) {
  form.addEventListener('submit', (e) => {
    e.preventDefault();
    status.textContent = 'Chức năng chưa nối máy chủ.';
  });
}
document.querySelector('[name=joinCode]').value =
  new URLSearchParams(location.search).get('joinCode') ?? '';
