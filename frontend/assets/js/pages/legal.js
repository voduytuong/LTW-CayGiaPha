/** Dùng chung cho terms.html và privacy.html: mục lục thu gọn trên điện thoại, đánh dấu mục đang đọc. */

import { renderPublicLayout } from '../core/layout.js';

const toc = document.querySelector('.toc');
const links = new Map([...toc.querySelectorAll('a')].map((link) => [link.hash.slice(1), link]));

renderPublicLayout();
toc.open = matchMedia('(min-width: 1024px)').matches;

const observer = new IntersectionObserver(
  (entries) => {
    const current = entries.find((entry) => entry.isIntersecting)?.target.id;
    if (!current) {
      return;
    }
    links.forEach((link, id) => link.toggleAttribute('aria-current', id === current));
  },
  { rootMargin: '-10% 0px -70% 0px' },
);
document.querySelectorAll('.legal-content section').forEach((section) => observer.observe(section));
