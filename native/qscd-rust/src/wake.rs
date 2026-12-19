//! 旁路唤醒：与 netlink 一起 poll inotify，让 shell 不必再挂 inotifywait 竞速。
//! 典型用途：`--wake-file /data/system/qsc_xp_viewer`（管理器 enter/leave）。

use std::ffi::CString;
use std::path::Path;
use std::time::Duration;

use crate::alarm::{AlarmWait, TOKEN_FILE, TOKEN_SOCK, TOKEN_TIMER};
use crate::common::{UeventSocket, RECV_MIN_TIMEOUT};

/// 亮灭屏旁路文件名。停充维持中它只需让 shell 重新读一次屏幕状态，不必作废稳态
const SCREEN_WAKE_FILE: &str = "qsc_xp_screen";

/// 是否为亮灭屏旁路文件（按文件名判断）
pub(crate) fn is_screen_wake(path: &str) -> bool {
    Path::new(path).file_name().and_then(|s| s.to_str()) == Some(SCREEN_WAKE_FILE)
}

pub(crate) struct WakeWatch {
    fd: libc::c_int,
    /// inotify watch descriptor → 被监视的文件路径
    watched: Vec<(libc::c_int, String)>,
}

impl WakeWatch {
    pub(crate) fn open(files: &[String]) -> Option<Self> {
        if files.is_empty() {
            return None;
        }
        // SAFETY: inotify_init1 无指针参数
        let fd = unsafe { libc::inotify_init1(libc::IN_CLOEXEC | libc::IN_NONBLOCK) };
        if fd < 0 {
            return None;
        }
        let mut watch = Self {
            fd,
            watched: Vec::new(),
        };
        for path in files {
            if let Some(wd) = watch.add_path(path) {
                watch.watched.push((wd, path.clone()));
            }
        }
        if watch.watched.is_empty() {
            return None;
        }
        Some(watch)
    }

    fn add_path(&self, path: &str) -> Option<libc::c_int> {
        let p = Path::new(path);
        // 文件可能尚不存在：先 touch 创建，失败则放弃该路径
        if let Some(parent) = p.parent() {
            if !parent.as_os_str().is_empty() && !p.exists() {
                let _ = std::fs::OpenOptions::new()
                    .create(true)
                    .append(true)
                    .open(p);
            }
        }
        let c = CString::new(path.as_bytes()).ok()?;
        let mask = libc::IN_MODIFY
            | libc::IN_ATTRIB
            | libc::IN_CLOSE_WRITE
            | libc::IN_CREATE
            | libc::IN_MOVED_TO
            | libc::IN_DELETE_SELF
            | libc::IN_MOVE_SELF;
        // SAFETY: c 在调用期间有效
        let wd = unsafe { libc::inotify_add_watch(self.fd, c.as_ptr(), mask) };
        if wd >= 0 {
            Some(wd)
        } else {
            None
        }
    }

    pub(crate) fn raw_fd(&self) -> libc::c_int {
        self.fd
    }

    fn is_screen_wd(&self, wd: libc::c_int) -> bool {
        self.watched
            .iter()
            .any(|(w, p)| *w == wd && is_screen_wake(p))
    }

    /// 读走全部 inotify 事件。返回值：本次触发的文件全部是亮灭屏文件。
    /// 无事件或混有其它文件时返回 false（调用方按原逻辑处理）
    fn drain_screen_only(&self) -> bool {
        let mut buf = [0u8; 4096];
        let mut any = false;
        let mut only_screen = true;
        loop {
            // SAFETY: buf 有效
            let n =
                unsafe { libc::read(self.fd, buf.as_mut_ptr() as *mut libc::c_void, buf.len()) };
            if n <= 0 {
                break;
            }
            let n = n as usize;
            let mut off = 0usize;
            // struct inotify_event { int wd; u32 mask; u32 cookie; u32 len; char name[]; }
            while off + 16 <= n {
                let hdr = &buf[off..off + 16];
                let wd = i32::from_ne_bytes([hdr[0], hdr[1], hdr[2], hdr[3]]);
                let len = u32::from_ne_bytes([hdr[12], hdr[13], hdr[14], hdr[15]]) as usize;
                any = true;
                if !self.is_screen_wd(wd) {
                    only_screen = false;
                }
                off += 16 + len;
            }
        }
        any && only_screen
    }
}

impl Drop for WakeWatch {
    fn drop(&mut self) {
        // SAFETY: fd 由本类型独占
        unsafe { libc::close(self.fd) };
    }
}

/// 同时等 netlink 与可选 inotify。返回：
/// - Ok(WakeSource::Power) 命中供电事件（调用方再做阈值过滤）
/// - Ok(WakeSource::File { screen_only }) 命中旁路文件；screen_only 表示只来自亮灭屏文件
/// - Ok(WakeSource::Timeout) 本轮超时
/// - Err 套接字不可用
/// - Ok(WakeSource::Alarm) 近阈值闹钟到期（休眠期间也计时）
#[derive(Debug, PartialEq, Eq)]
pub(crate) enum WakeSource {
    Power,
    File { screen_only: bool },
    Timeout,
    Alarm,
}

/// 与 poll_uevent_or_wake 同口径，改由 AlarmWait 的 epoll 等待（fd 须已注册）
pub(crate) fn alarm_uevent_or_wake(
    alarm: &AlarmWait,
    sock: &UeventSocket,
    wake: Option<&WakeWatch>,
    buf: &mut [u8],
    timeout: Duration,
) -> std::io::Result<WakeSource> {
    if timeout < RECV_MIN_TIMEOUT {
        return Ok(WakeSource::Timeout);
    }
    let ready = alarm.wait(timeout)?;
    if let Some(w) = wake {
        if ready.contains(&TOKEN_FILE) {
            return Ok(WakeSource::File {
                screen_only: w.drain_screen_only(),
            });
        }
    }
    if ready.contains(&TOKEN_SOCK) {
        if let Some(true) = sock.recv_nonblock(buf)? {
            return Ok(WakeSource::Power);
        }
    }
    if ready.contains(&TOKEN_TIMER) && alarm.fired() {
        return Ok(WakeSource::Alarm);
    }
    Ok(WakeSource::Timeout)
}

pub(crate) fn poll_uevent_or_wake(
    sock: &UeventSocket,
    wake: Option<&WakeWatch>,
    buf: &mut [u8],
    timeout: Duration,
) -> std::io::Result<WakeSource> {
    if timeout < RECV_MIN_TIMEOUT {
        return Ok(WakeSource::Timeout);
    }
    let timeout_ms = timeout.as_millis().clamp(1, i32::MAX as u128) as libc::c_int;
    let mut fds = [
        libc::pollfd {
            fd: sock.raw_fd(),
            events: libc::POLLIN,
            revents: 0,
        },
        libc::pollfd {
            fd: wake.map(|w| w.fd).unwrap_or(-1),
            events: libc::POLLIN,
            revents: 0,
        },
    ];
    let nfds: libc::nfds_t = if wake.is_some() { 2 } else { 1 };
    // SAFETY: fds 前 nfds 个有效
    let ready = unsafe { libc::poll(fds.as_mut_ptr(), nfds, timeout_ms) };
    if ready == 0 {
        return Ok(WakeSource::Timeout);
    }
    if ready < 0 {
        let err = std::io::Error::last_os_error();
        return if err.raw_os_error() == Some(libc::EINTR) {
            Ok(WakeSource::Timeout)
        } else {
            Err(err)
        };
    }
    if let Some(w) = wake {
        if fds[1].revents != 0 {
            return Ok(WakeSource::File {
                screen_only: w.drain_screen_only(),
            });
        }
    }
    if fds[0].revents != 0 {
        match sock.recv_nonblock(buf)? {
            Some(true) => return Ok(WakeSource::Power),
            Some(false) | None => return Ok(WakeSource::Timeout),
        }
    }
    Ok(WakeSource::Timeout)
}
