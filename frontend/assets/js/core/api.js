/**
 * Nơi duy nhất gọi API. Trang không gọi fetch trực tiếp.
 *
 *   import { api, ApiError } from '../core/api.js';
 *
 *   const user = await api.get('/users/me');
 *   const posts = await api.getPage('/posts', { page: 0, size: 20 });   // { items, page, totalPages, ... }
 *   await api.post('/users', { fullName, email });
 *
 *   try { ... } catch (error) {
 *     // error.message: câu báo tiếng Việt; error.details: { tênTrường: câu báo } để hiện dưới từng ô
 *   }
 *
 * Access token hết hạn thì tự làm mới rồi gửi lại yêu cầu. Phiên hết hạn hoặc tài khoản bị khóa thì về trang đăng nhập.
 */

import { endSession, goToJoinFamily, refreshSession } from './auth.js';

const BASE_URL = '/api/v1';

/** Khóa localStorage của access token; auth.js ghi, api.js đọc. */
export const ACCESS_TOKEN_KEY = 'giapha.accessToken';

/** Lỗi của mọi lời gọi API. Mã lỗi theo Bảng 5.4 của SRS; mất mạng thì code là NETWORK, status là 0. */
export class ApiError extends Error {
  constructor({ status, code, message, details, retryAfterSeconds }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details ?? {};
    this.retryAfterSeconds = retryAfterSeconds ?? null;
  }
}

export const api = {
  /** Trả phần data của phản hồi. params: bỏ qua giá trị null, undefined và chuỗi rỗng. */
  get: async (path, params) => (await request('GET', path + toQuery(params))).data,

  /** Dùng cho danh sách có phân trang; page bắt đầu từ 0. */
  getPage: async (path, params) => {
    const { data, page, size, totalPages, totalElements } = await request(
      'GET',
      path + toQuery(params),
    );
    return { items: data, page, size, totalPages, totalElements };
  },

  /** body là đối tượng thường (gửi JSON) hoặc FormData (tải tệp). */
  post: async (path, body) => (await request('POST', path, body)).data,
  put: async (path, body) => (await request('PUT', path, body)).data,
  patch: async (path, body) => (await request('PATCH', path, body)).data,
  delete: async (path) => (await request('DELETE', path)).data,

  /**
   * Tải ảnh hoặc tệp phải đăng nhập mới xem được, trả Blob. Nhận cả url có sẵn /api/v1 trong dữ liệu API trả về.
   *
   *   image.src = URL.createObjectURL(await api.getBlob(media.url));
   *   // không dùng nữa thì URL.revokeObjectURL(image.src)
   */
  getBlob: (path) => request('GET', path.replace(/^\/api\/v1(?=\/)/, ''), undefined, readBlob),
};

async function request(method, path, body, readFile) {
  const token = localStorage.getItem(ACCESS_TOKEN_KEY);
  try {
    return await send(method, path, body, readFile);
  } catch (error) {
    if (error.code === 'AUTH_002' && path !== '/auth/refresh') {
      await refreshSession(token);
      return send(method, path, body, readFile);
    }
    if (error.code === 'AUTH_003' && path !== '/auth/login') {
      endSession('locked');
    }
    if (error.code === 'PERM_002') {
      goToJoinFamily();
    }
    throw error;
  }
}

async function send(method, path, body, readFile) {
  const headers = { Accept: 'application/json' };
  const accessToken = localStorage.getItem(ACCESS_TOKEN_KEY);
  if (accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }
  let payload = body;
  if (body !== undefined && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(BASE_URL + path, { method, headers, body: payload });
  } catch {
    throw networkError();
  }

  if (response.ok && readFile) {
    return readFile(response);
  }
  const result = await readJson(response);
  if (response.ok && result?.success) {
    return result;
  }
  throw toApiError(response, result);
}

async function readBlob(response) {
  try {
    return await response.blob();
  } catch {
    throw networkError();
  }
}

/** Trả null khi phản hồi không phải JSON, ví dụ trang lỗi 502 của Nginx. */
async function readJson(response) {
  try {
    return await response.json();
  } catch {
    return null;
  }
}

function networkError() {
  return new ApiError({
    status: 0,
    code: 'NETWORK',
    message: 'Không kết nối được máy chủ, hãy kiểm tra mạng rồi thử lại',
  });
}

function toApiError(response, result) {
  const retryAfter = Number(response.headers.get('Retry-After'));
  return new ApiError({
    status: response.status,
    code: result?.error?.code ?? 'SERVER_001',
    message: result?.error?.message ?? 'Đã xảy ra lỗi hệ thống, vui lòng thử lại sau',
    details: result?.error?.details,
    retryAfterSeconds: retryAfter > 0 ? retryAfter : null,
  });
}

function toQuery(params = {}) {
  const query = new URLSearchParams();
  for (const [name, value] of Object.entries(params)) {
    if (value !== null && value !== undefined && value !== '') {
      query.append(name, value);
    }
  }
  const text = query.toString();
  return text ? `?${text}` : '';
}
