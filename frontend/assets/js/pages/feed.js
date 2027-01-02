/**
 * Trang Bảng tin dòng họ (feed.html) – FR-65, FR-68, NFR-20.
 * Dùng khung giao diện chung (layout.js, ui.js) và gọi API /posts, /media, /reactions qua core/api.js.
 * Chỉ tạo phần tử DOM và gán textContent để phòng chống XSS.
 */

import { api } from '../core/api.js';
import { initMemberLayout } from '../core/layout.js';
import { showConfirm, showToast } from '../core/ui.js';

const PAGE_SIZE = 20;
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
const MAX_IMAGES_PER_POST = 10;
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

const state = {
  user: null,
  membership: null,
  canPostNews: false,
  canDeleteAnyPost: false,
  posts: [],
  activeFilter: 'ALL',
  page: 0,
  totalPages: 0,
  selectedFiles: [], // [{ file, previewUrl, mediaId }], mediaId có sau khi tải lên xong
  editingPost: null,
  editKeptMediaIds: [],
  editMediaChanged: false,
  submitting: false,
  savingEdit: false,
};

const renderedImageUrls = new Set();
const pendingReactions = new Set();
let latestLoad = 0;

const els = {
  pageTitle: document.getElementById('pageTitle'),
  postForm: document.getElementById('postForm'),
  postContent: document.getElementById('postContent'),
  postContentError: document.getElementById('postContentError'),
  postTypeControl: document.getElementById('postTypeControl'),
  postType: document.getElementById('postType'),
  newsPostOption: document.getElementById('newsPostOption'),
  postAudience: document.getElementById('postAudience'),
  postImage: document.getElementById('postImage'),
  postFileError: document.getElementById('postFileError'),
  imagePreviewList: document.getElementById('imagePreviewList'),
  submitPostBtn: document.getElementById('submitPostBtn'),
  filterBar: document.querySelector('.filter-bar'),
  filterButtons: document.querySelectorAll('.filter-chip'),
  feedLoading: document.getElementById('feedLoading'),
  feedError: document.getElementById('feedError'),
  feedErrorText: document.getElementById('feedErrorText'),
  feedEmpty: document.getElementById('feedEmpty'),
  feedList: document.getElementById('feedList'),
  feedPagination: document.getElementById('feedPagination'),
  retryFeedBtn: document.getElementById('retryFeedBtn'),
  prevPageBtn: document.getElementById('prevPageBtn'),
  nextPageBtn: document.getElementById('nextPageBtn'),
  pageIndicator: document.getElementById('pageIndicator'),
  editPostDialog: document.getElementById('editPostDialog'),
  editPostForm: document.getElementById('editPostForm'),
  editPostContent: document.getElementById('editPostContent'),
  editContentError: document.getElementById('editContentError'),
  editPostTypeControl: document.getElementById('editPostTypeControl'),
  editPostType: document.getElementById('editPostType'),
  editNewsOption: document.getElementById('editNewsOption'),
  editMediaGroup: document.getElementById('editMediaGroup'),
  editMediaList: document.getElementById('editMediaList'),
  cancelEditBtn: document.getElementById('cancelEditBtn'),
  saveEditBtn: document.getElementById('saveEditBtn'),
};

function clearElement(node) {
  while (node.firstChild) {
    node.removeChild(node.firstChild);
  }
}

function revokeRenderedImageUrls() {
  for (const url of renderedImageUrls) {
    URL.revokeObjectURL(url);
  }
  renderedImageUrls.clear();
}

function clearSelectedFiles() {
  for (const item of state.selectedFiles) {
    URL.revokeObjectURL(item.previewUrl);
  }
  state.selectedFiles = [];
  els.postImage.value = '';
  renderSelectedFilePreviews();
}

function getInitials(name) {
  const parts = String(name || 'TV')
    .trim()
    .split(/\s+/);
  return parts
    .slice(-2)
    .map((p) => p.charAt(0).toUpperCase())
    .join('');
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

function setLoading(loading) {
  els.feedLoading.hidden = !loading;
  if (loading) {
    els.feedError.hidden = true;
    els.feedEmpty.hidden = true;
    els.feedPagination.hidden = true;
    revokeRenderedImageUrls();
    clearElement(els.feedList);
  }
}

async function loadPosts({ keepList = false } = {}) {
  const load = ++latestLoad;
  if (!keepList) {
    setLoading(true);
  }
  try {
    const params = { page: state.page, size: PAGE_SIZE };
    if (state.activeFilter === 'NEWS') {
      params.postType = 'NEWS';
    }
    const result = await api.getPage('/posts', params);
    if (load !== latestLoad) {
      return;
    }
    state.posts = Array.isArray(result.items) ? result.items : [];
    state.page = result.page ?? 0;
    state.totalPages = result.totalPages ?? 0;
    if (state.posts.length === 0 && state.page > 0) {
      state.page = Math.max(0, state.totalPages - 1);
      await loadPosts({ keepList });
      return;
    }
    setLoading(false);
    renderPosts(load);
  } catch (error) {
    if (load !== latestLoad) {
      return;
    }
    setLoading(false);
    els.feedErrorText.textContent =
      error?.message || 'Không thể tải bảng tin lúc này. Vui lòng thử lại.';
    els.feedError.hidden = false;
  }
}

function formatReactionLabel(baseLabel, count) {
  const total = Number(count) || 0;
  return total > 0 ? `${baseLabel} (${total})` : baseLabel;
}

function updatePostReactionDom(article, post) {
  const reactStat = article.querySelector('.post-reaction-stat');
  if (reactStat) {
    reactStat.textContent = `${post.reactionCount ?? 0} cảm xúc`;
  }
  const counts = post.reactionCounts || {};
  for (const r of REACTIONS) {
    const btn = article.querySelector(`[data-key="${post.id}-${r.type}"]`);
    if (!btn) {
      continue;
    }
    const selected = post.myReaction === r.type;
    btn.classList.toggle('is-selected', selected);
    btn.setAttribute('aria-pressed', String(selected));
    btn.textContent = formatReactionLabel(r.label, counts[r.type]);
  }
}

async function handleReactionClick(post, reactionType, article) {
  if (pendingReactions.has(post.id)) {
    return;
  }
  pendingReactions.add(post.id);
  // Không dùng disabled: nút sẽ mất tiêu điểm, trả lại tiêu điểm thì giật con trỏ của người đang gõ ở ô khác
  const buttons = article.querySelectorAll('.reaction-btn');
  buttons.forEach((b) => b.setAttribute('aria-disabled', 'true'));

  try {
    if (post.myReaction === reactionType) {
      // Bấm lại đúng cảm xúc đang chọn thì bỏ cảm xúc (FR-68)
      await api.delete(`/posts/${encodeURIComponent(post.id)}/reactions`);
      const prevCounts = { LIKE: 0, LOVE: 0, HAHA: 0, SAD: 0, ...(post.reactionCounts || {}) };
      prevCounts[reactionType] = Math.max(0, (Number(prevCounts[reactionType]) || 0) - 1);
      post.myReaction = null;
      post.reactionCounts = prevCounts;
      post.reactionCount = Object.values(prevCounts).reduce((sum, n) => sum + (Number(n) || 0), 0);
    } else {
      const summary = await api.put(`/posts/${encodeURIComponent(post.id)}/reactions`, {
        reactionType,
      });
      post.myReaction = summary?.myReaction ?? reactionType;
      post.reactionCount = summary?.total ?? post.reactionCount;
      if (summary?.reactionCounts) {
        post.reactionCounts = summary.reactionCounts;
      }
    }
    updatePostReactionDom(article, post);
  } catch (error) {
    showToast(error?.message || 'Không thể cập nhật cảm xúc', 'error');
  } finally {
    pendingReactions.delete(post.id);
    buttons.forEach((b) => b.removeAttribute('aria-disabled'));
  }
}

async function loadProtectedImage(media, container, loadToken) {
  const placeholder = document.createElement('div');
  placeholder.className = 'post-media-placeholder';
  placeholder.textContent = 'Đang tải ảnh...';
  container.appendChild(placeholder);

  try {
    const blob = await api.getBlob(media.url);
    if (loadToken !== latestLoad) {
      return;
    }
    const objectUrl = URL.createObjectURL(blob);
    renderedImageUrls.add(objectUrl);

    const img = document.createElement('img');
    img.className = 'post-media-img';
    img.src = objectUrl;
    img.alt = media.originalName || 'Ảnh bài viết';
    placeholder.replaceWith(img);
  } catch {
    if (loadToken === latestLoad) {
      placeholder.textContent = 'Không tải được ảnh.';
    }
  }
}

function createPostElement(post, loadToken) {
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
  authorName.textContent = post.authorName || 'Thành viên';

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

  const isAuthor = state.user && post.authorId === state.user.id;
  const canDelete = isAuthor || state.canDeleteAnyPost;
  if (isAuthor || canDelete) {
    const actions = document.createElement('div');
    actions.className = 'post-actions';

    if (isAuthor) {
      const editBtn = document.createElement('button');
      editBtn.type = 'button';
      editBtn.className = 'btn btn-ghost';
      editBtn.textContent = 'Sửa';
      editBtn.addEventListener('click', () => openEditDialog(post));
      actions.appendChild(editBtn);
    }

    if (canDelete) {
      const delBtn = document.createElement('button');
      delBtn.type = 'button';
      delBtn.className = 'btn btn-ghost';
      delBtn.textContent = 'Xóa';
      delBtn.addEventListener('click', () => handleDeletePost(post));
      actions.appendChild(delBtn);
    }

    header.appendChild(actions);
  }

  // Luôn dùng textContent để chuỗi như <script>alert(1)</script> hiện nguyên văn
  const content = document.createElement('p');
  content.className = 'post-content';
  content.textContent = post.content;

  article.append(header, content);

  if (Array.isArray(post.media) && post.media.length > 0) {
    const mediaGrid = document.createElement('div');
    mediaGrid.className = 'post-media-grid';
    for (const item of post.media) {
      loadProtectedImage(item, mediaGrid, loadToken);
    }
    article.appendChild(mediaGrid);
  }

  const stats = document.createElement('div');
  stats.className = 'post-stats';
  const reactStat = document.createElement('span');
  reactStat.className = 'post-reaction-stat';
  reactStat.textContent = `${post.reactionCount ?? 0} cảm xúc`;
  const cmtToggle = document.createElement('button');
  cmtToggle.type = 'button';
  cmtToggle.className = 'post-comment-toggle';
  cmtToggle.setAttribute('aria-expanded', 'false');
  cmtToggle.textContent = `${post.commentCount ?? 0} bình luận`;
  stats.append(reactStat, cmtToggle);

  const reactionBar = document.createElement('div');
  reactionBar.className = 'reaction-bar';
  const counts = post.reactionCounts || {};
  for (const r of REACTIONS) {
    const btn = document.createElement('button');
    btn.type = 'button';
    const selected = post.myReaction === r.type;
    btn.className = selected ? 'reaction-btn is-selected' : 'reaction-btn';
    btn.dataset.key = `${post.id}-${r.type}`;
    btn.setAttribute('aria-pressed', String(selected));
    btn.textContent = formatReactionLabel(r.label, counts[r.type]);
    btn.addEventListener('click', () => handleReactionClick(post, r.type, article));
    reactionBar.appendChild(btn);
  }

  const commentsBox = createCommentsSection(post, cmtToggle);
  article.append(stats, reactionBar, commentsBox);
  return article;
}

function createCommentsSection(post, toggleBtn) {
  const section = document.createElement('section');
  section.className = 'comments-section';
  section.hidden = true;
  section.setAttribute('aria-label', 'Bình luận bài viết');

  const statusText = document.createElement('p');
  statusText.className = 'comments-status';
  statusText.hidden = true;

  const list = document.createElement('ul');
  list.className = 'comment-list';

  const form = document.createElement('form');
  form.className = 'comment-form';
  const input = document.createElement('input');
  input.type = 'text';
  input.className = 'form-control';
  input.maxLength = 2000;
  input.placeholder = 'Viết bình luận...';
  input.setAttribute('aria-label', 'Nội dung bình luận');
  const submitBtn = document.createElement('button');
  submitBtn.type = 'submit';
  submitBtn.className = 'btn btn-primary';
  submitBtn.textContent = 'Gửi';
  form.append(input, submitBtn);

  section.append(statusText, list, form);

  let loaded = false;
  let items = [];

  function syncCount(nextCount) {
    post.commentCount = Math.max(0, nextCount);
    toggleBtn.textContent = `${post.commentCount} bình luận`;
  }

  function renderList() {
    clearElement(list);
    if (items.length === 0) {
      statusText.textContent = 'Chưa có bình luận nào. Hãy là người đầu tiên bình luận.';
      statusText.hidden = false;
      return;
    }
    statusText.hidden = true;

    const roots = [];
    const repliesByParent = new Map();
    for (const c of items) {
      if (c.parentCommentId) {
        if (!repliesByParent.has(c.parentCommentId)) {
          repliesByParent.set(c.parentCommentId, []);
        }
        repliesByParent.get(c.parentCommentId).push(c);
      } else {
        roots.push(c);
      }
    }

    for (const root of roots) {
      const li = buildCommentItem(root, false);
      const replies = repliesByParent.get(root.id) || [];
      if (replies.length > 0) {
        const replyList = document.createElement('ul');
        replyList.className = 'comment-replies';
        for (const reply of replies) {
          replyList.appendChild(buildCommentItem(reply, true));
        }
        li.appendChild(replyList);
      }
      list.appendChild(li);
    }
  }

  function buildCommentItem(comment, isReply) {
    const li = document.createElement('li');
    li.className = isReply ? 'comment-item is-reply' : 'comment-item';

    const meta = document.createElement('div');
    meta.className = 'comment-meta';
    const author = document.createElement('strong');
    author.textContent = comment.authorName || 'Thành viên';
    const time = document.createElement('span');
    time.className = 'comment-time';
    time.textContent = formatDateTime(comment.createdAt);
    meta.append(author, time);

    const body = document.createElement('p');
    body.className = 'comment-body';
    body.textContent = comment.content;

    const actions = document.createElement('div');
    actions.className = 'comment-actions';

    // Chỉ bình luận gốc mới có nút Trả lời (trả lời 1 cấp – SRS-30)
    if (!isReply) {
      const replyBtn = document.createElement('button');
      replyBtn.type = 'button';
      replyBtn.className = 'btn btn-ghost comment-action-btn';
      replyBtn.textContent = 'Trả lời';
      replyBtn.addEventListener('click', () => openReplyForm(li, comment.id));
      actions.appendChild(replyBtn);
    }

    const canDelete =
      comment.authorId === state.user?.id ||
      state.canDeleteAnyPost ||
      (state.canPostNews && Boolean(post.branchId) && post.branchId === state.membership?.branchId);
    if (canDelete) {
      const delBtn = document.createElement('button');
      delBtn.type = 'button';
      delBtn.className = 'btn btn-ghost comment-action-btn';
      delBtn.textContent = 'Xóa';
      delBtn.addEventListener('click', async () => {
        const ok = await showConfirm(
          'Bình luận này sẽ bị xóa khỏi bài viết.',
          'Xóa bình luận?',
          'Xóa',
        );
        if (!ok) return;
        try {
          await api.delete(`/comments/${encodeURIComponent(comment.id)}`);
          await loadComments();
          showToast('Đã xóa bình luận');
        } catch (error) {
          showToast(error?.message || 'Không thể xóa bình luận', 'error');
        }
      });
      actions.appendChild(delBtn);
    }

    li.append(meta, body, actions);
    return li;
  }

  function openReplyForm(parentLi, parentCommentId) {
    const existing = parentLi.querySelector(':scope > .reply-form');
    if (existing) {
      existing.querySelector('input')?.focus();
      return;
    }
    const rForm = document.createElement('form');
    rForm.className = 'comment-form reply-form';
    const rInput = document.createElement('input');
    rInput.type = 'text';
    rInput.className = 'form-control';
    rInput.maxLength = 2000;
    rInput.placeholder = 'Viết trả lời...';
    rInput.setAttribute('aria-label', 'Nội dung trả lời bình luận');
    const rSend = document.createElement('button');
    rSend.type = 'submit';
    rSend.className = 'btn btn-primary';
    rSend.textContent = 'Gửi';
    const rCancel = document.createElement('button');
    rCancel.type = 'button';
    rCancel.className = 'btn btn-ghost';
    rCancel.textContent = 'Hủy';
    rCancel.addEventListener('click', () => rForm.remove());
    rForm.append(rInput, rSend, rCancel);

    rForm.addEventListener('submit', async (event) => {
      event.preventDefault();
      const text = rInput.value.trim();
      if (!text || rSend.disabled) return;
      rSend.disabled = true;
      try {
        await api.post(`/posts/${encodeURIComponent(post.id)}/comments`, {
          parentCommentId,
          content: text,
        });
        rForm.remove();
        await loadComments();
      } catch (error) {
        showToast(error?.message || 'Không thể gửi trả lời', 'error');
      } finally {
        rSend.disabled = false;
      }
    });

    parentLi.appendChild(rForm);
    rInput.focus();
  }

  async function loadComments() {
    statusText.textContent = 'Đang tải bình luận...';
    statusText.hidden = false;
    try {
      const page = await api.getPage(`/posts/${encodeURIComponent(post.id)}/comments`, {
        page: 0,
        size: 100,
      });
      items = page.items || [];
      loaded = true;
      syncCount(page.totalElements ?? items.length);
      renderList();
    } catch (error) {
      statusText.textContent = error?.message || 'Không tải được bình luận.';
      statusText.hidden = false;
    }
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const text = input.value.trim();
    if (!text || submitBtn.disabled) return;
    submitBtn.disabled = true;
    try {
      await api.post(`/posts/${encodeURIComponent(post.id)}/comments`, {
        parentCommentId: null,
        content: text,
      });
      input.value = '';
      await loadComments();
    } catch (error) {
      showToast(error?.message || 'Không thể gửi bình luận', 'error');
    } finally {
      submitBtn.disabled = false;
    }
  });

  toggleBtn.addEventListener('click', () => {
    const opening = section.hidden;
    section.hidden = !opening;
    toggleBtn.setAttribute('aria-expanded', String(opening));
    if (opening && !loaded) {
      loadComments();
    }
  });

  const targetPostId = new URLSearchParams(location.search).get('postId');
  if (targetPostId && targetPostId === post.id) {
    section.hidden = false;
    toggleBtn.setAttribute('aria-expanded', 'true');
    loadComments();
  }

  return section;
}

function renderPosts(loadToken) {
  els.feedError.hidden = true;
  revokeRenderedImageUrls();
  clearElement(els.feedList);

  const isEmpty = state.posts.length === 0;
  els.feedEmpty.hidden = !isEmpty;
  els.feedPagination.hidden = isEmpty || state.totalPages <= 1;

  const displayTotalPages = Math.max(1, state.totalPages);
  els.pageIndicator.textContent = `Trang ${state.page + 1} / ${displayTotalPages}`;
  els.prevPageBtn.disabled = state.page <= 0;
  els.nextPageBtn.disabled = state.page + 1 >= displayTotalPages;

  for (const post of state.posts) {
    els.feedList.appendChild(createPostElement(post, loadToken));
  }
}

function renderSelectedFilePreviews() {
  clearElement(els.imagePreviewList);
  els.imagePreviewList.hidden = state.selectedFiles.length === 0;

  state.selectedFiles.forEach((item, index) => {
    const li = document.createElement('li');
    li.className = 'image-preview-item';

    const info = document.createElement('div');
    info.className = 'preview-info';

    const img = document.createElement('img');
    img.className = 'preview-thumb';
    img.src = item.previewUrl;
    img.alt = item.file.name;

    const name = document.createElement('span');
    name.className = 'preview-name';
    name.textContent = `${item.file.name} (${Math.max(1, Math.round(item.file.size / 1024))} KB)`;

    info.append(img, name);

    const removeBtn = document.createElement('button');
    removeBtn.type = 'button';
    removeBtn.className = 'btn btn-ghost';
    removeBtn.textContent = 'Gỡ ảnh';
    removeBtn.addEventListener('click', () => {
      URL.revokeObjectURL(item.previewUrl);
      state.selectedFiles.splice(index, 1);
      els.postImage.value = '';
      renderSelectedFilePreviews();
    });

    li.append(info, removeBtn);
    els.imagePreviewList.appendChild(li);
  });
}

function handleFileChange() {
  els.postFileError.hidden = true;
  els.postFileError.textContent = '';

  const picked = Array.from(els.postImage.files || []);
  if (picked.length === 0) {
    return;
  }

  for (const file of picked) {
    if (state.selectedFiles.length >= MAX_IMAGES_PER_POST) {
      els.postFileError.textContent = `Mỗi bài viết đính kèm tối đa ${MAX_IMAGES_PER_POST} ảnh.`;
      els.postFileError.hidden = false;
      break;
    }
    if (!ALLOWED_IMAGE_TYPES.has(file.type)) {
      els.postFileError.textContent = 'Chỉ chấp nhận ảnh JPG, PNG hoặc WebP.';
      els.postFileError.hidden = false;
      continue;
    }
    if (file.size > MAX_IMAGE_BYTES) {
      els.postFileError.textContent = 'Ảnh vượt quá dung lượng tối đa 5 MB.';
      els.postFileError.hidden = false;
      continue;
    }
    state.selectedFiles.push({ file, previewUrl: URL.createObjectURL(file) });
  }

  els.postImage.value = '';
  renderSelectedFilePreviews();
}

function setActiveFilter(filterValue) {
  state.activeFilter = filterValue;
  els.filterButtons.forEach((b) => {
    const active = (b.dataset.filter || 'ALL') === filterValue;
    b.classList.toggle('is-active', active);
    b.setAttribute('aria-selected', String(active));
  });
}

/** Khóa cả biểu mẫu, gồm nút Gỡ ảnh: đổi ảnh hay nội dung giữa chừng thì bài đăng khác với những gì đang thấy. */
function setSubmitting(submitting) {
  state.submitting = submitting;
  for (const control of els.postForm.elements) {
    control.disabled = submitting;
  }
  els.submitPostBtn.textContent = submitting ? 'Đang đăng...' : 'Đăng bài';
}

function showFileError(message) {
  els.postFileError.textContent = message;
  els.postFileError.hidden = false;
}

async function handlePostSubmit(event) {
  event.preventDefault();
  if (state.submitting) {
    return;
  }
  els.postContentError.hidden = true;
  els.postContentError.textContent = '';
  els.postFileError.hidden = true;
  els.postFileError.textContent = '';

  const content = els.postContent.value.trim();
  if (!content) {
    els.postContentError.textContent = 'Nội dung bài viết không được để trống.';
    els.postContentError.hidden = false;
    els.postContent.focus();
    return;
  }

  setSubmitting(true);

  try {
    const mediaIds = [];
    for (const item of state.selectedFiles) {
      // Lần đăng trước bị lỗi thì dùng lại ảnh đã tải lên, không tải thêm bản nữa
      if (!item.mediaId) {
        const formData = new FormData();
        formData.append('file', item.file);
        formData.append('purpose', 'POST');
        item.mediaId = (await api.post('/media', formData)).id;
      }
      mediaIds.push(item.mediaId);
    }

    const postType = state.canPostNews ? els.postType.value : 'NORMAL';
    await api.post('/posts', {
      postType,
      audience: els.postAudience.value || 'FAMILY',
      content,
      mediaIds,
    });

    els.postContent.value = '';
    els.postType.value = 'NORMAL';
    els.postAudience.value = 'FAMILY';
    clearSelectedFiles();
    setActiveFilter('ALL');
    state.page = 0;
    await loadPosts();
    showToast('Đã đăng bài viết mới');
  } catch (error) {
    if (error?.details?.content) {
      els.postContentError.textContent = error.details.content;
      els.postContentError.hidden = false;
    } else if (error?.code === 'FILE_001' || error?.code === 'FILE_002' || error?.details?.file) {
      showFileError(error.details?.file || error.message);
    } else if (error?.details?.mediaIds) {
      // Thường do lần gửi trước đã đăng được nhưng mất phản hồi: tải lại danh sách để thấy bài đó
      state.selectedFiles.forEach((item) => {
        item.mediaId = null;
      });
      showFileError(`${error.details.mediaIds}. Hãy xem bài đã có trên bảng tin chưa.`);
      await loadPosts({ keepList: true });
    } else {
      showToast(error?.message || 'Không thể đăng bài viết', 'error');
    }
  } finally {
    setSubmitting(false);
  }
}

function renderEditMediaList() {
  clearElement(els.editMediaList);
  const currentMedia = (state.editingPost?.media || []).filter((m) =>
    state.editKeptMediaIds.includes(m.id),
  );
  els.editMediaGroup.hidden = currentMedia.length === 0;

  for (const media of currentMedia) {
    const li = document.createElement('li');
    li.className = 'image-preview-item';

    const name = document.createElement('span');
    name.className = 'preview-name';
    name.textContent = media.originalName || 'Ảnh đính kèm';

    const removeBtn = document.createElement('button');
    removeBtn.type = 'button';
    removeBtn.className = 'btn btn-ghost';
    removeBtn.textContent = 'Gỡ ảnh';
    removeBtn.addEventListener('click', () => {
      state.editKeptMediaIds = state.editKeptMediaIds.filter((id) => id !== media.id);
      state.editMediaChanged = true;
      renderEditMediaList();
    });

    li.append(name, removeBtn);
    els.editMediaList.appendChild(li);
  }
}

function openEditDialog(post) {
  state.editingPost = post;
  state.editKeptMediaIds = (post.media || []).map((m) => m.id);
  state.editMediaChanged = false;

  els.editContentError.hidden = true;
  els.editContentError.textContent = '';
  els.editPostContent.value = post.content || '';
  els.editPostType.value = post.postType || 'NORMAL';
  els.editPostTypeControl.hidden = !state.canPostNews;

  renderEditMediaList();
  els.editPostDialog.showModal();
  els.editPostContent.focus();
}

function closeEditDialog() {
  state.editingPost = null;
  if (els.editPostDialog.open) {
    els.editPostDialog.close();
  }
}

async function handleEditSubmit(event) {
  event.preventDefault();
  if (!state.editingPost || state.savingEdit) {
    return;
  }
  els.editContentError.hidden = true;
  els.editContentError.textContent = '';

  const content = els.editPostContent.value.trim();
  if (!content) {
    els.editContentError.textContent = 'Nội dung bài viết không được để trống.';
    els.editContentError.hidden = false;
    els.editPostContent.focus();
    return;
  }

  const payload = {
    postType: state.canPostNews ? els.editPostType.value : 'NORMAL',
    audience: state.editingPost.audience || 'FAMILY',
    content,
  };
  // Chỉ gửi mediaIds khi người dùng có gỡ ảnh; không gửi thì máy chủ giữ nguyên ảnh cũ
  if (state.editMediaChanged) {
    payload.mediaIds = state.editKeptMediaIds;
  }

  state.savingEdit = true;
  els.saveEditBtn.disabled = true;
  try {
    await api.patch(`/posts/${encodeURIComponent(state.editingPost.id)}`, payload);
    closeEditDialog();
    await loadPosts({ keepList: true });
    showToast('Đã cập nhật bài viết');
  } catch (error) {
    if (error?.details?.content) {
      els.editContentError.textContent = error.details.content;
      els.editContentError.hidden = false;
    } else {
      showToast(error?.message || 'Không thể cập nhật bài viết', 'error');
    }
  } finally {
    state.savingEdit = false;
    els.saveEditBtn.disabled = false;
  }
}

async function handleDeletePost(post) {
  const confirmed = await showConfirm(
    'Bài viết và ảnh đính kèm sẽ bị xóa khỏi bảng tin, không khôi phục được.',
    'Xóa bài viết?',
    'Xóa bài',
  );
  if (!confirmed) {
    return;
  }
  try {
    await api.delete(`/posts/${encodeURIComponent(post.id)}`);
    showToast('Đã xóa bài viết');
    await loadPosts({ keepList: true });
    els.pageTitle.focus();
  } catch (error) {
    showToast(error?.message || 'Không thể xóa bài viết', 'error');
  }
}

function configureRoleOptions() {
  const isAdmin = state.user?.roles?.includes('SYSTEM_ADMIN') ?? false;
  state.canPostNews = state.membership?.role === 'BRANCH_ADMIN' || isAdmin;
  state.canDeleteAnyPost = Boolean(state.membership?.familyHead) || isAdmin;

  if (state.canPostNews) {
    els.postTypeControl.hidden = false;
  } else {
    els.postTypeControl.hidden = true;
    els.newsPostOption?.remove();
    els.editNewsOption?.remove();
  }
}

/** Danh sách dài hàng nghìn px, nên sang trang xong phải đưa người xem về đầu danh sách. */
async function goToPage(page) {
  state.page = page;
  await loadPosts();
  els.filterBar.scrollIntoView();
}

function bindEvents() {
  els.postImage.addEventListener('change', handleFileChange);
  els.postForm.addEventListener('submit', handlePostSubmit);
  els.retryFeedBtn.addEventListener('click', () => loadPosts());

  els.filterButtons.forEach((btn) => {
    btn.addEventListener('click', () => {
      const nextFilter = btn.dataset.filter || 'ALL';
      if (nextFilter === state.activeFilter) {
        return;
      }
      setActiveFilter(nextFilter);
      state.page = 0;
      loadPosts();
    });
  });

  els.prevPageBtn.addEventListener('click', () => {
    if (state.page > 0) {
      goToPage(state.page - 1);
    }
  });

  els.nextPageBtn.addEventListener('click', () => {
    if (state.page + 1 < state.totalPages) {
      goToPage(state.page + 1);
    }
  });

  els.editPostForm.addEventListener('submit', handleEditSubmit);
  els.cancelEditBtn.addEventListener('click', closeEditDialog);
  els.editPostDialog.addEventListener('close', () => {
    state.editingPost = null;
  });

  window.addEventListener('beforeunload', () => {
    revokeRenderedImageUrls();
    clearSelectedFiles();
  });
}

async function init() {
  const session = await initMemberLayout();
  if (!session) {
    return;
  }
  state.user = session.user;
  state.membership = session.membership;
  configureRoleOptions();
  bindEvents();
  await loadPosts();
}

init();
