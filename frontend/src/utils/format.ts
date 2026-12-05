/**
 * 后端返回的 LocalDateTime 字符串转成展示用的时间。
 * 2026-11-14T16:15:00 -> 2026-11-14 16:15,withSeconds 为 true 时保留秒
 */
export function formatTime(value?: string, withSeconds = false) {
  if (!value) {
    return ''
  }
  return value.replace('T', ' ').slice(0, withSeconds ? 19 : 16)
}
