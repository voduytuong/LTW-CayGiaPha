export const TYPE_NAMES = {
  ANNIVERSARY: 'Giỗ',
  MEETING: 'Họp họ',
  WEDDING: 'Cưới hỏi',
  OTHER: 'Khác',
};

const solarFormat = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
});

export function formatEventTime(event) {
  const lunar = event.lunarDate;
  const lunarText = lunar
    ? ` (âm lịch ${lunar.day}/${lunar.month}${lunar.leap ? ' nhuận' : ''} ${lunar.canChi})`
    : '';
  return solarFormat.format(new Date(event.startAt)) + lunarText;
}

/** Ô datetime-local hiểu theo giờ máy người dùng; gửi lên máy chủ theo UTC. */
const toIso = (value) => (value ? new Date(value).toISOString() : null);

export function readEventForm(form) {
  const values = Object.fromEntries(new FormData(form));
  return {
    eventType: values.eventType,
    title: values.title.trim(),
    startAt: toIso(values.startAt),
    endAt: toIso(values.endAt),
    location: values.location?.trim() || null,
    description: values.description?.trim() || null,
  };
}
