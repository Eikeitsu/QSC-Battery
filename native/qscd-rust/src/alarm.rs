//! 近阈值闹钟等待：`poll` 超时与 `Instant` 都走单调时钟，系统休眠期间不计时，
//! 息屏充电时「3 秒后再看」会被拖到下一次电量 uevent。
//! CLOCK_BOOTTIME_ALARM 定时器能把系统从休眠里叫醒；fd 以 EPOLLWAKEUP 注册，
//! 就绪到下一次 epoll_wait 之间内核不会再进休眠，交给 shell 前再挂一把带超时的短锁。

use std::io::Write;
use std::path::Path;
use std::time::Duration;

pub(crate) const TOKEN_TIMER: u64 = 0;
pub(crate) const TOKEN_SOCK: u64 = 1;
pub(crate) const TOKEN_FILE: u64 = 2;

/// 交接锁的上限：只覆盖 shell 跑完一轮，绝不长持
pub(crate) const HOLD_MS_CAP: u64 = 30_000;
const HOLD_LOCK_NAME: &str = "qscd_hold";

pub(crate) struct AlarmWait {
    epoll: libc::c_int,
    timer: libc::c_int,
    kind: &'static str,
}

impl AlarmWait {
    /// 建一个 secs 秒后到期的定时器。无 CAP_WAKE_ALARM 时退到 CLOCK_BOOTTIME：
    /// 休眠期间照样计时（醒来即到期），只是不会主动叫醒系统
    pub(crate) fn open(secs: u64) -> Option<Self> {
        let flags = libc::TFD_CLOEXEC | libc::TFD_NONBLOCK;
        let mut kind = "boottime_alarm";
        // SAFETY: timerfd_create 只接收常量参数
        let mut timer = unsafe { libc::timerfd_create(libc::CLOCK_BOOTTIME_ALARM, flags) };
        if timer < 0 {
            kind = "boottime";
            // SAFETY: 同上
            timer = unsafe { libc::timerfd_create(libc::CLOCK_BOOTTIME, flags) };
        }
        if timer < 0 {
            return None;
        }
        // SAFETY: epoll_create1 只接收常量参数
        let epoll = unsafe { libc::epoll_create1(libc::EPOLL_CLOEXEC) };
        if epoll < 0 {
            // SAFETY: timer 由本函数刚创建
            unsafe { libc::close(timer) };
            return None;
        }
        let aw = Self { epoll, timer, kind };
        // SAFETY: itimerspec 是纯 POD，全零即「不重复」
        let mut spec: libc::itimerspec = unsafe { std::mem::zeroed() };
        // 0 会解除定时器，至少 1 秒
        spec.it_value.tv_sec = secs.clamp(1, i32::MAX as u64) as libc::time_t;
        // SAFETY: spec 已完全初始化；old_value 允许为空
        let rc = unsafe { libc::timerfd_settime(aw.timer, 0, &spec, std::ptr::null_mut()) };
        if rc < 0 || !aw.add(aw.timer, TOKEN_TIMER) {
            return None;
        }
        Some(aw)
    }

    pub(crate) fn kind(&self) -> &'static str {
        self.kind
    }

    pub(crate) fn add(&self, fd: libc::c_int, token: u64) -> bool {
        let mut ev = libc::epoll_event {
            events: (libc::EPOLLIN | libc::EPOLLWAKEUP) as u32,
            u64: token,
        };
        // SAFETY: ev 有效，fd 由调用方持有
        unsafe { libc::epoll_ctl(self.epoll, libc::EPOLL_CTL_ADD, fd, &mut ev) == 0 }
    }

    /// 等任一 fd 就绪，返回就绪 token；超时或被信号打断返回空
    pub(crate) fn wait(&self, timeout: Duration) -> std::io::Result<Vec<u64>> {
        let timeout_ms = timeout.as_millis().clamp(1, i32::MAX as u128) as libc::c_int;
        // SAFETY: epoll_event 是纯 POD
        let mut evs: [libc::epoll_event; 4] = unsafe { std::mem::zeroed() };
        // SAFETY: evs 在调用期间有效，长度与 maxevents 一致
        let n = unsafe {
            libc::epoll_wait(
                self.epoll,
                evs.as_mut_ptr(),
                evs.len() as libc::c_int,
                timeout_ms,
            )
        };
        if n < 0 {
            let err = std::io::Error::last_os_error();
            return if err.raw_os_error() == Some(libc::EINTR) {
                Ok(Vec::new())
            } else {
                Err(err)
            };
        }
        Ok(evs[..n as usize].iter().map(|e| e.u64).collect())
    }

    /// 定时器是否已到期（读走计数，避免水平触发反复返回）
    pub(crate) fn fired(&self) -> bool {
        let mut count: u64 = 0;
        // SAFETY: count 为 8 字节，与 timerfd 读取长度一致
        let n = unsafe {
            libc::read(
                self.timer,
                &mut count as *mut u64 as *mut libc::c_void,
                std::mem::size_of::<u64>(),
            )
        };
        n == std::mem::size_of::<u64>() as isize && count > 0
    }

    /// 只等定时器（floor 阶段）。返回 true = 等待期间定时器已到期
    pub(crate) fn wait_timer(&self, timeout: Duration) -> bool {
        match self.wait(timeout) {
            Ok(ready) => ready.contains(&TOKEN_TIMER) && self.fired(),
            Err(_) => false,
        }
    }
}

impl Drop for AlarmWait {
    fn drop(&mut self) {
        // SAFETY: 两个 fd 均由本类型独占
        unsafe {
            libc::close(self.epoll);
            libc::close(self.timer);
        }
    }
}

/// 退出前挂一把带超时的内核短锁：进程退出后 EPOLLWAKEUP 随 epoll 关闭失效，
/// 留出时间让 shell 接手这一轮。超时由内核自动释放，进程被杀也不会残留
pub(crate) fn hold_wakelock(root: &str, ms: u64) -> bool {
    let ms = ms.min(HOLD_MS_CAP);
    if ms == 0 {
        return false;
    }
    let path = if root.is_empty() {
        Path::new("/sys/power/wake_lock").to_path_buf()
    } else {
        Path::new(root).join("sys/power/wake_lock")
    };
    let Ok(mut f) = std::fs::OpenOptions::new().write(true).open(path) else {
        return false;
    };
    let ns = ms.saturating_mul(1_000_000);
    f.write_all(format!("{HOLD_LOCK_NAME} {ns}\n").as_bytes())
        .is_ok()
}
