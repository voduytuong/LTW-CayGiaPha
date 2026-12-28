/**
 * Trang Bảng tin dòng họ (feed.html) – FR-65, FR-66, FR-68.
 * Giai đoạn đầu tuần 2: dùng dữ liệu mẫu khớp schema PostResponse của community-events.yaml.
 * Khi core/api.js sẵn sàng, chỉ cần thay hàm trong khối feedStore để gọi qua api.js.
 * Chỉ tạo phần tử DOM và gán textContent nhằm phòng chống XSS (tiêu chí tuần 2).
 */

const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
const ALLOWED_IMAGE_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp']);

const AUDIENCE_LABELS = {
  FAMILY: 'Cả dòng họ',
  BRANCH: 'Chi của tôi',
  DESCENDANTS: 'Con cháu của tôi',
};

const REACTIONS = [
  { type: 'LIKE', label: 'Thích' },
  { type: 'LOVE', label: 'Yêu thích' },
  { type: 'HAHA', label: 'Haha' },
  { type: 'SAD', label: 'Buồn' },
];

// Dữ liệu mẫu theo đúng cấu trúc phản hồi OpenAPI (PostResponse)
const SAMPLE_POSTS = [
  {
    id: 'a1000001-0000-4000-8000-000000000001',
    authorId: 'u1000001-0000-4000-8000-000000000001',
    authorName: 'Nguyễn Văn An',
    postType: 'NEWS',
    audience: 'FAMILY',
    content:
      'Kính mời bà con dòng họ Nguyễn thu xếp thời gian về dự lễ họp họ đầu năm Xuân 2027 tại nhà thờ tổ.',
    media: [
      {
        id: 'm1000001-0000-4000-8000-000000000001',
        url: '/api/v1/media/m1000001-0000-4000-8000-000000000001/content',
        originalName: 'nha-tho-ho-nguyen.jpg',
        mimeType: 'image/jpeg',
      },
    ],
    commentCount: 4,
    reactionCount: 12,
    myReaction: 'LIKE',
    canDelete: false,
    createdAt: '2026-12-26T02:30:00Z',
  },
  {
    id: 'a1000001-0000-4000-8000-000000000002',
    authorId: 'u1000001-0000-4000-8000-000000000002',
    authorName: 'Trần Thị Bình',
    postType: 'NORMAL',
    audience: 'BRANCH',
    content:
      'Chúc mừng gia đình cháu Minh thi đỗ đại học! Mong các cháu chi 1 tiếp tục giữ vững truyền thống hiếu học.',
    media: [],
    commentCount: 2,
    reactionCount: 8,
    myReaction: null,
    canDelete: true,
    createdAt: '2026-12-25T14:15:00Z',
  },
];

const SAMPLE_PINNED = [
  { title: 'Họp họ đầu năm Xuân 2027', date: '10/01/2027' },
  { title: 'Thông báo đóng góp quỹ khuyến học', date: '20/12/2026' },
];

const state = {
  posts: SAMPLE_POSTS.map((p) => ({ ...p })),
  activeFilter: 'ALL',
  searchQuery: '',
  selectedFile: null,
  selectedPreviewUrl: null,
  pendingDeleteId: null,
};

const els = {
  sidebar: document.getElementById('appSidebar'),
  mobileMenuBtn: document.getElementById('mobileMenuBtn'),
  globalSearch: document.getElementById('globalSearch'),
  postForm: document.getElementById('postForm'),
  postContent: document.getElementById('postContent'),
  postContentError: document.getElementById('postContentError'),
  postType: document.getElementById('postType'),
  postAudience: document.getElementById('postAudience'),
  postImage: document.getElementById('postImage'),
  postFileError: document.getElementById('postFileError'),
  imagePreviewBox: document.getElementById('imagePreviewBox'),
  imagePreviewName: document.getElementById('imagePreviewName'),
  clearImageBtn: document.getElementById('clearImageBtn'),
  filterButtons: document.querySelectorAll('.filter-chip'),
  feedLoading: document.getElementById('feedLoading'),
  feedError: document.getElementById('feedError'),
  feedEmpty: document.getElementById('feedEmpty'),
  feedList: document.getElementById('feedList'),
  feedPagination: document.getElementById('feedPagination'),
  retryFeedBtn: document.getElementById('retryFeedBtn'),
  pageIndicator: document.getElementById('pageIndicator'),
  pinnedAnnouncements: document.getElementById('pinnedAnnouncements'),
  deleteDialog: document.getElementById('deleteDialog'),
  cancelDeleteBtn: document.getElementById('cancelDeleteBtn'),
  confirmDeleteBtn: document.getElementById('confirmDeleteBtn'),
  toastRegion: document.getElementById('toastRegion'),
};

function showToast(message, isError = false) {
  const toast = document.createElement('div');
  toast.className = isError ? 'toast toast-error' : 'toast';
  toast.textContent = message;
  els.toastRegion.appendChild(toast);
  window.setTimeout(() => {
    toast.remove();
  }, 4000);
}

function getInitials(name) {
  const parts = String(name || 'TV')
    .trim()
    .split(/\s+/);
  const lastTwo = parts.slice(-2);
  return lastTwo.map((p) => p.charAt(0).toUpperCase()).join('');
}

function formatDateTime(isoString) {
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return date.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function clearElement(node) {
  while (node.firstChild) {
    node.removeChild(node.firstChild);
  }
}

function renderPinnedAnnouncements() {
  clearElement(els.pinnedAnnouncements);
  for (const item of SAMPLE_PINNED) {
    const li = document.createElement('li');
    li.className = 'pinned-item';

    const title = document.createElement('span');
    title.className = 'pinned-title';
    title.textContent = item.title;

    const date = document.createElement('span');
    date.className = 'pinned-date';
    date.textContent = item.date;

    li.append(title, date);
    els.pinnedAnnouncements.appendChild(li);
  }
}

function getFilteredPosts() {
  const query = state.searchQuery.trim().toLowerCase();
  return state.posts.filter((post) => {
    if (state.activeFilter === 'NEWS' && post.postType !== 'NEWS') {
      return false;
    }
    if (
      state.activeFilter !== 'ALL' &&
      state.activeFilter !== 'NEWS' &&
      post.audience !== state.activeFilter
    ) {
      return false;
    }
    if (query) {
      const hay = `${post.authorName} ${post.content}`.toLowerCase();
      return hay.includes(query);
    }
    return true;
  });
}

function toggleReaction(postId, reactionType) {
  const post = state.posts.find((p) => p.id === postId);
  if (!post) {
    return;
  }
  // Bấm lại đúng cảm xúc đang chọn thì bỏ cảm xúc, không tạo trùng (FR-68)
  if (post.myReaction === reactionType) {
    post.myReaction = null;
    post.reactionCount = Math.max(0, post.reactionCount - 1);
  } else {
    if (!post.myReaction) {
      post.reactionCount += 1;
    }
    post.myReaction = reactionType;
  }
  renderPosts();
  els.feedList.querySelector(`[data-key="${postId}-${reactionType}"]`)?.focus();
}

function createPostElement(post) {
  const article = document.createElement('article');
  article.className = 'card post-card';

  const header = document.createElement('div');
  header.className = 'post-header';

  const authorRow = document.createElement('div');
  authorRow.className = 'post-author-row';

  const avatar = document.createElement('span');
  avatar.className = 'post-avatar';
  avatar.setAttribute('aria-hidden', 'true');
  avatar.textContent = getInitials(post.authorName);

  const info = document.createElement('div');
  const authorName = document.createElement('div');
  authorName.className = 'post-author';
  authorName.textContent = post.authorName;

  const meta = document.createElement('div');
  meta.className = 'post-meta';

  const time = document.createElement('span');
  time.textContent = formatDateTime(post.createdAt);
  meta.appendChild(time);

  const audienceBadge = document.createElement('span');
  audienceBadge.className = 'badge badge-audience';
  audienceBadge.textContent = AUDIENCE_LABELS[post.audience] || post.audience;
  meta.appendChild(audienceBadge);

  if (post.postType === 'NEWS') {
    const newsBadge = document.createElement('span');
    newsBadge.className = 'badge badge-news';
    newsBadge.textContent = 'Tin tức';
    meta.appendChild(newsBadge);
  }

  info.append(authorName, meta);
  authorRow.append(avatar, info);
  header.appendChild(authorRow);

  if (post.canDelete) {
    const delBtn = document.createElement('button');
    delBtn.type = 'button';
    delBtn.className = 'btn btn-ghost btn-sm';
    delBtn.textContent = 'Xóa';
    delBtn.addEventListener('click', () => openDeleteDialog(post.id));
    header.appendChild(delBtn);
  }

  // Luôn dùng textContent để bảo đảm chuỗi như <script>alert(1)</script> hiện nguyên văn
  const content = document.createElement('p');
  content.className = 'post-content';
  content.textContent = post.content;

  article.append(header, content);

  if (Array.isArray(post.media) && post.media.length > 0) {
    post.media.forEach((item, index) => {
      if (item.previewObjectUrl) {
        const img = document.createElement('img');
        img.className = 'post-media-img';
        img.src = item.previewObjectUrl;
        img.alt = item.originalName || `Ảnh ${index + 1}`;
        article.appendChild(img);
      } else {
        const mediaBox = document.createElement('div');
        mediaBox.className = 'post-media-box';
        mediaBox.textContent = `Ảnh ${index + 1}`;
        article.appendChild(mediaBox);
      }
    });
  }

  const stats = document.createElement('div');
  stats.className = 'post-stats';
  const reactStat = document.createElement('span');
  reactStat.textContent = `${post.reactionCount} cảm xúc`;
  const cmtStat = document.createElement('span');
  cmtStat.textContent = `${post.commentCount} bình luận`;
  stats.append(reactStat, cmtStat);

  const reactionBar = document.createElement('div');
  reactionBar.className = 'reaction-bar';
  for (const r of REACTIONS) {
    const btn = document.createElement('button');
    btn.type = 'button';
    const selected = post.myReaction === r.type;
    btn.className = selected ? 'reaction-btn is-selected' : 'reaction-btn';
    btn.dataset.key = `${post.id}-${r.type}`;
    btn.setAttribute('aria-pressed', String(selected));
    btn.textContent = r.label;
    btn.addEventListener('click', () => toggleReaction(post.id, r.type));
    reactionBar.appendChild(btn);
  }

  article.append(stats, reactionBar);
  return article;
}

function renderPosts() {
  els.feedLoading.hidden = true;
  els.feedError.hidden = true;
  clearElement(els.feedList);

  const filtered = getFilteredPosts();
  els.feedEmpty.hidden = filtered.length > 0;
  els.feedPagination.hidden = filtered.length === 0;
  els.pageIndicator.textContent = 'Trang 1 / 1';

  for (const post of filtered) {
    els.feedList.appendChild(createPostElement(post));
  }
}

function resetSelectedImage() {
  if (state.selectedPreviewUrl) {
    URL.revokeObjectURL(state.selectedPreviewUrl);
  }
  state.selectedFile = null;
  state.selectedPreviewUrl = null;
  els.postImage.value = '';
  els.imagePreviewBox.hidden = true;
  els.postFileError.hidden = true;
  els.postFileError.textContent = '';
}

function handleFileChange() {
  els.postFileError.hidden = true;
  els.postFileError.textContent = '';

  const file = els.postImage.files && els.postImage.files[0];
  if (!file) {
    resetSelectedImage();
    return;
  }
  if (!ALLOWED_IMAGE_TYPES.has(file.type)) {
    resetSelectedImage();
    els.postFileError.textContent = 'Chỉ chấp nhận ảnh JPG, PNG hoặc WebP.';
    els.postFileError.hidden = false;
    return;
  }
  if (file.size > MAX_IMAGE_BYTES) {
    resetSelectedImage();
    els.postFileError.textContent = 'Ảnh vượt quá dung lượng tối đa 5 MB.';
    els.postFileError.hidden = false;
    return;
  }
  if (state.selectedPreviewUrl) {
    URL.revokeObjectURL(state.selectedPreviewUrl);
  }
  state.selectedFile = file;
  state.selectedPreviewUrl = URL.createObjectURL(file);
  els.imagePreviewName.textContent = `${file.name} (${(file.size / 1024).toFixed(0)} KB)`;
  els.imagePreviewBox.hidden = false;
}

function handlePostSubmit(event) {
  event.preventDefault();
  els.postContentError.hidden = true;
  els.postContentError.textContent = '';

  const content = els.postContent.value.trim();
  if (!content) {
    els.postContentError.textContent = 'Nội dung bài viết không được để trống.';
    els.postContentError.hidden = false;
    els.postContent.focus();
    return;
  }

  const attachedMedia = [];
  if (state.selectedFile) {
    attachedMedia.push({
      id: `local-${Date.now()}`,
      url: `/api/v1/media/local-${Date.now()}/content`,
      originalName: state.selectedFile.name,
      mimeType: state.selectedFile.type,
      previewObjectUrl: state.selectedPreviewUrl,
    });
    // Giữ object URL cho bài vừa đăng, chỉ xóa trạng thái chọn ở biểu mẫu
    state.selectedFile = null;
    state.selectedPreviewUrl = null;
    els.postImage.value = '';
    els.imagePreviewBox.hidden = true;
  }

  const newPost = {
    id: `post-${Date.now()}`,
    authorId: 'current-user',
    authorName: 'Thái Sơn',
    postType: els.postType.value,
    audience: els.postAudience.value,
    content,
    media: attachedMedia,
    commentCount: 0,
    reactionCount: 0,
    myReaction: null,
    canDelete: true,
    createdAt: new Date().toISOString(),
  };

  state.posts.unshift(newPost);
  els.postContent.value = '';
  els.postType.value = 'NORMAL';
  els.postAudience.value = 'FAMILY';
  setActiveFilter('ALL');
  renderPosts();
  showToast('Đã đăng bài viết mới');
}

function setActiveFilter(filterValue) {
  state.activeFilter = filterValue;
  els.filterButtons.forEach((b) => {
    const active = (b.dataset.filter || 'ALL') === filterValue;
    b.classList.toggle('is-active', active);
    b.setAttribute('aria-selected', String(active));
  });
}

function openDeleteDialog(postId) {
  state.pendingDeleteId = postId;
  els.deleteDialog.showModal();
}

function closeDeleteDialog() {
  state.pendingDeleteId = null;
  if (els.deleteDialog.open) {
    els.deleteDialog.close();
  }
}

function confirmDelete() {
  if (!state.pendingDeleteId) {
    return;
  }
  const targetPost = state.posts.find((p) => p.id === state.pendingDeleteId);
  if (targetPost && Array.isArray(targetPost.media)) {
    for (const item of targetPost.media) {
      if (item.previewObjectUrl) {
        URL.revokeObjectURL(item.previewObjectUrl);
      }
    }
  }
  state.posts = state.posts.filter((p) => p.id !== state.pendingDeleteId);
  closeDeleteDialog();
  renderPosts();
  showToast('Đã xóa bài viết');
}

function bindEvents() {
  els.mobileMenuBtn.addEventListener('click', () => {
    const opened = els.sidebar.classList.toggle('is-open');
    els.mobileMenuBtn.setAttribute('aria-expanded', String(opened));
  });

  els.globalSearch.addEventListener('input', (e) => {
    state.searchQuery = e.target.value;
    renderPosts();
  });

  els.postImage.addEventListener('change', handleFileChange);
  els.clearImageBtn.addEventListener('click', resetSelectedImage);
  els.postForm.addEventListener('submit', handlePostSubmit);

  els.filterButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      setActiveFilter(btn.dataset.filter || 'ALL');
      renderPosts();
    });
  });

  els.retryFeedBtn.addEventListener('click', renderPosts);
  els.cancelDeleteBtn.addEventListener('click', closeDeleteDialog);
  els.confirmDeleteBtn.addEventListener('click', confirmDelete);
  els.deleteDialog.addEventListener('close', () => {
    state.pendingDeleteId = null;
  });
}

renderPinnedAnnouncements();
bindEvents();
renderPosts();
