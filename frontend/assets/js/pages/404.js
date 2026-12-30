import { renderPublicLayout } from '../core/layout.js';

renderPublicLayout();

const back = document.getElementById('back');
back.hidden = history.length < 2; // Mở thẳng bằng đường dẫn thì không có trang trước
back.addEventListener('click', () => history.back());
