use std::path::{Path, PathBuf};
use std::time::{Duration, Instant};

use crate::alarm::{hold_wakelock, AlarmWait, HOLD_MS_CAP, TOKEN_FILE, TOKEN_SOCK};
use crate::common::{
    parse_secs, read_int, read_text, BatterySnapshot, TempDivisors, UeventSocket, EXIT_OK,
    EXIT_UNUSABLE, RECV_BUF, RECV_MIN_TIMEOUT, WAIT_FLOOR_DEFAULT, WAIT_MAX_CAP, WAIT_MAX_DEFAULT,
};
use crate::wake::{alarm_uevent_or_wake, poll_uevent_or_wake, WakeSource, WakeWatch};

/// watch 的阈值参数。None = 该项不参与判断
#[derive(Default, Debug, PartialEq)]
pub(crate) struct Thresholds {
    /// 停充电量（%）
    pub(crate) stop: Option<i64>,
    /// 「接近阈值」窗口（%）：电量 >= stop - near 就该叫醒 shell
    pub(crate) near: i64,
    /// 停充温度（°C）
    pub(crate) temp_stop: Option<i64>,
    /// 假 sysfs 根，仅测试用；线上为空
    pub(crate) root: String,
    /// 旁路唤醒文件（如 qsc_xp_viewer）；内容变化即叫醒
    pub(crate) wake_files: Vec<String>,
    /// 插电停充维持：稳态噪声不叫醒；超时若仍稳则写 .qscd_maintain_stable=1
    pub(crate) maintain: bool,
    /// power_switch 标记路径（maintain 用）
    pub(crate) marker: String,
    /// active_switch 文件路径（path,start=X,stop=Y）
    pub(crate) active_switch: String,
    /// 写 .qscd_maintain_stable 的目录
    pub(crate) datadir: String,
    /// maintain 恢复充电电量（%）：电量由高于它跌到 ≤ 它时叫醒 shell
    pub(crate) resume: Option<i64>,
    /// maintain 恢复充电温度（°C）：温度由高于它降到 ≤ 它时叫醒 shell
    pub(crate) resume_temp: Option<i64>,
    /// 近阈值：超时改用能把系统从休眠里叫醒的闹钟定时器
    pub(crate) alarm: bool,
    /// alarm 模式退出前挂的内核短锁时长（毫秒），0 = 不挂
    pub(crate) hold_ms: u64,
    /// 温度节点换算除数（启动时载入）
    pub(crate) temp_divisors: TempDivisors,
}

impl Thresholds {
    /// 没有任何阈值时退化成 wait-event：任何 power_supply 事件都叫醒 shell
    pub(crate) fn is_empty(&self) -> bool {
        !self.maintain && self.stop.is_none() && self.temp_stop.is_none()
    }

    fn snapshot(&self) -> BatterySnapshot {
        BatterySnapshot::read_with(&self.root, self.temp_divisors)
    }

    fn sys_path(&self, abs: &str) -> PathBuf {
        if self.root.is_empty() {
            PathBuf::from(abs)
        } else if let Some(rest) = abs.strip_prefix('/') {
            Path::new(&self.root).join(rest)
        } else {
            Path::new(&self.root).join(abs)
        }
    }

    /// 与 shell `qsc_charge_looks_stopped` 对齐的粗判。
    /// `current_now` 可能是 mA（|I|<10000）或 µA；小米充电多为负。
    /// MCA/K90U 充电中也常报 Not charging，负向大电流视为未停住。
    pub(crate) fn charge_looks_stopped(root: &str, status: Option<&str>) -> bool {
        let base = format!("{root}/sys/class/power_supply");
        let raw = ["battery", "bms", "soc"]
            .into_iter()
            .find_map(|n| read_int(&format!("{base}/{n}/current_now")));
        let (signed_ua, abs_ua) = match raw {
            Some(c) => {
                let abs = c.unsigned_abs();
                let abs_ua = if abs > 0 && abs < 10_000 {
                    abs.saturating_mul(1000)
                } else {
                    abs
                };
                let signed = if c < 0 {
                    -(abs_ua as i64)
                } else {
                    abs_ua as i64
                };
                (signed, abs_ua)
            }
            None => (0_i64, 0_u64),
        };
        match status.unwrap_or("") {
            "Discharging" | "discharging" => true,
            "Not charging" | "Notcharging" | "not_charging" | "Full" | "full" => {
                if abs_ua < 80_000 {
                    true
                } else if signed_ua <= -150_000 {
                    // 负向大电流：仍在从适配器取电
                    false
                } else {
                    // 正向大电流：多为停充后负载放电
                    true
                }
            }
            "Charging" | "charging" => abs_ua < 80_000,
            _ => abs_ua < 80_000,
        }
    }

    /// active_switch 节点是否仍停在 stop 值
    pub(crate) fn active_stop_node_holds(&self) -> bool {
        if self.active_switch.is_empty() {
            return false;
        }
        let Some(entry) = read_text(&self.active_switch) else {
            return false;
        };
        // path,start=X,stop=Y
        let Some((route, rest)) = entry.split_once(",start=") else {
            return false;
        };
        let Some((_start, stop)) = rest.split_once(",stop=") else {
            return false;
        };
        let stop = stop.replace('_', " ");
        if route.is_empty() || stop.is_empty() {
            return false;
        }
        let path = self.sys_path(route);
        let Some(cur) = read_text(&path.to_string_lossy()) else {
            return false;
        };
        cur == stop
    }

    /// 维持态是否仍稳：有标记、仍插电、节点 hold、看起来已停充
    pub(crate) fn is_maintain_stable(&self) -> bool {
        if !self.maintain || self.marker.is_empty() {
            return false;
        }
        if !Path::new(&self.marker).is_file() {
            return false;
        }
        let snap = self.snapshot();
        if !snap.plugged {
            return false;
        }
        if !self.active_stop_node_holds() {
            return false;
        }
        Self::charge_looks_stopped(&self.root, snap.status.as_deref())
    }

    /// 超时收尾：仍稳态则允许 shell 继续 lean。
    /// 恢复条件不在这里判：「满轮是否会恢复」由 shell 按 switch_apply 同口径判定。
    /// 这里若按阈值判，温度卡住、电量已低于恢复值时会反复退出 lean，满轮空转。
    /// 到点收工：maintain 写稳态标记，其余直接返回
    fn finish_timeout(&self) -> u8 {
        if self.maintain {
            self.finish_maintain();
        }
        EXIT_OK
    }

    fn finish_maintain(&self) {
        let stable = self.is_maintain_stable();
        self.write_maintain_stable(stable);
        eprintln!(
            "qscd: wake={}",
            if stable {
                "maintain_stable"
            } else {
                "maintain_need"
            }
        );
    }

    pub(crate) fn write_maintain_stable(&self, stable: bool) {
        if self.datadir.is_empty() {
            return;
        }
        let path = Path::new(&self.datadir).join(".qscd_maintain_stable");
        let _ = std::fs::create_dir_all(&self.datadir);
        let _ = std::fs::write(path, if stable { "1\n" } else { "0\n" });
    }

    fn resume_reached(&self, level: Option<i64>) -> bool {
        matches!((self.resume, level), (Some(r), Some(l)) if l <= r)
    }

    fn temp_resume_hit(&self, temp: Option<i64>) -> bool {
        matches!((self.resume_temp, temp), (Some(r), Some(t)) if t <= r)
    }

    #[cfg(test)]
    pub(crate) fn wake_reason(&self, plugged_at_start: bool) -> Option<&'static str> {
        self.wake_reason_since(plugged_at_start, None, None)
    }

    /// 命中 power_supply 事件且应叫醒 shell 时的原因；否则 None 表示继续等。
    /// 恢复电量/温度只在「由高跌破」时叫醒：起始就已低于恢复值（其它原因停充）时
    /// 若按电平叫醒，每个噪声事件都会把 shell 拉起来跑满轮。
    pub(crate) fn wake_reason_since(
        &self,
        plugged_at_start: bool,
        level_at_start: Option<i64>,
        temp_at_start: Option<i64>,
    ) -> Option<&'static str> {
        if self.maintain {
            if self.marker.is_empty() || !Path::new(&self.marker).is_file() {
                return Some("no_marker");
            }
            let snapshot = self.snapshot();
            if snapshot.plugged != plugged_at_start {
                return Some("plug_changed");
            }
            if self.resume_reached(snapshot.level) && !self.resume_reached(level_at_start) {
                return Some("resume_level");
            }
            if self.temp_resume_hit(snapshot.temp) && !self.temp_resume_hit(temp_at_start) {
                return Some("resume_temp");
            }
            if !self.is_maintain_stable() {
                return Some("unstable");
            }
            // 稳态：吞掉电流/温度噪声事件
            return None;
        }
        if self.is_empty() {
            return Some("event");
        }
        let snapshot = self.snapshot();
        if snapshot.plugged != plugged_at_start {
            return Some("plug_changed");
        }
        // 拔线保留停充：未插电时跌破恢复点就叫醒，让 shell 提前解除停充。
        // 否则再插电时节点仍停着，系统看不到充电器，没有事件能叫醒 shell
        if !snapshot.plugged
            && self.resume_reached(snapshot.level)
            && !self.resume_reached(level_at_start)
        {
            return Some("resume_level");
        }
        // 电量/温度阈值仅在「当前判为插电」时叫醒，避免未插电 DeepPark 被高电量误醒
        if snapshot.plugged {
            if let (Some(stop), Some(level)) = (self.stop, snapshot.level) {
                // 同一电量的重复事件（电流/温度噪声）不重复叫醒；电量真正变化才算
                if level >= stop - self.near && snapshot.level != level_at_start {
                    return Some("near_level");
                }
            }
            if let (Some(ts), Some(temp)) = (self.temp_stop, snapshot.temp) {
                if temp >= ts - 3 {
                    return Some("near_temp");
                }
            }
        }
        None
    }
}

/// 解析 watch 的命名参数。无法识别的参数一律忽略，便于旧二进制配新脚本
pub(crate) fn parse_watch_args(args: &[String]) -> (u64, u64, Thresholds) {
    let mut max = WAIT_MAX_DEFAULT;
    let mut floor = WAIT_FLOOR_DEFAULT;
    let mut th = Thresholds {
        near: 3,
        ..Default::default()
    };
    let mut i = 0;
    while i < args.len() {
        let key = args[i].as_str();
        let val = args.get(i + 1).map(String::as_str);
        match key {
            "--max" => max = parse_secs(val, WAIT_MAX_DEFAULT, WAIT_MAX_CAP),
            "--floor" => floor = parse_secs(val, WAIT_FLOOR_DEFAULT, WAIT_MAX_CAP),
            "--stop" => th.stop = val.and_then(|v| v.trim().parse::<i64>().ok()),
            "--near" => th.near = val.and_then(|v| v.trim().parse::<i64>().ok()).unwrap_or(3),
            "--temp-stop" => th.temp_stop = val.and_then(|v| v.trim().parse::<i64>().ok()),
            "--sysfs-root" => th.root = val.unwrap_or("").trim_end_matches('/').to_string(),
            "--wake-file" => {
                if let Some(v) = val {
                    let p = v.trim();
                    if !p.is_empty() {
                        th.wake_files.push(p.to_string());
                    }
                }
            }
            "--maintain" => {
                th.maintain = true;
                // 允许裸 flag 或 --maintain 1
                if val.is_some_and(|v| matches!(v.trim(), "0" | "1" | "true" | "false")) {
                    th.maintain = !matches!(val.unwrap().trim(), "0" | "false");
                    i += 2;
                    continue;
                }
                i += 1;
                continue;
            }
            "--alarm" => {
                th.alarm = true;
                i += 1;
                continue;
            }
            "--hold-ms" => {
                th.hold_ms = val
                    .and_then(|v| v.trim().parse::<u64>().ok())
                    .unwrap_or(0)
                    .min(HOLD_MS_CAP)
            }
            "--marker" => th.marker = val.unwrap_or("").trim().to_string(),
            "--active-switch" => th.active_switch = val.unwrap_or("").trim().to_string(),
            "--datadir" => th.datadir = val.unwrap_or("").trim().to_string(),
            "--resume" => {
                th.resume = val
                    .and_then(|v| v.trim().parse::<i64>().ok())
                    .filter(|r| (1..=100).contains(r))
            }
            "--resume-temp" => {
                th.resume_temp = val
                    .and_then(|v| v.trim().parse::<i64>().ok())
                    .filter(|r| (1..=100).contains(r))
            }
            _ => {
                i += 1;
                continue;
            }
        }
        i += 2;
    }
    // 阈值 >100 是 shell 侧表示「关闭电量停充」的约定，别参与判断
    if th.stop.is_some_and(|s| s > 100) {
        th.stop = None;
    }
    th.near = th.near.clamp(0, 20);
    (max, floor.min(max), th)
}

pub(crate) fn watch(max_secs: u64, floor_secs: u64, th: &Thresholds) -> u8 {
    let rc = watch_inner(max_secs, floor_secs, th);
    if th.alarm && rc == EXIT_OK {
        hold_wakelock(&th.root, th.hold_ms);
    }
    rc
}

fn watch_inner(max_secs: u64, floor_secs: u64, th: &Thresholds) -> u8 {
    // 闹钟要在 floor 之前就上弦：floor 期间进休眠同样会被拖住
    let mut alarm = if th.alarm && max_secs > 0 {
        AlarmWait::open(max_secs)
    } else {
        None
    };
    if th.alarm {
        eprintln!(
            "qscd: alarm={}",
            alarm.as_ref().map_or("off", AlarmWait::kind)
        );
    }
    if floor_secs > 0 {
        match &alarm {
            Some(a) => {
                if a.wait_timer(Duration::from_secs(floor_secs)) {
                    return th.finish_timeout();
                }
            }
            None => std::thread::sleep(Duration::from_secs(floor_secs)),
        }
    }
    let remaining = max_secs.saturating_sub(floor_secs);
    if remaining == 0 {
        return th.finish_timeout();
    }
    let Some(sock) = UeventSocket::open() else {
        eprintln!("qscd: reason=netlink_open");
        return EXIT_UNUSABLE;
    };
    let wake = WakeWatch::open(&th.wake_files);
    if let Some(a) = &alarm {
        let sock_ok = a.add(sock.raw_fd(), TOKEN_SOCK);
        let wake_ok = match &wake {
            Some(w) => a.add(w.raw_fd(), TOKEN_FILE),
            None => true,
        };
        if !sock_ok || !wake_ok {
            eprintln!("qscd: alarm=off");
            alarm = None;
        }
    }
    let start = th.snapshot();
    let deadline = Instant::now() + Duration::from_secs(remaining);
    let mut buf = [0u8; RECV_BUF];
    loop {
        let left = deadline.saturating_duration_since(Instant::now());
        if left < RECV_MIN_TIMEOUT {
            return th.finish_timeout();
        }
        let polled = match &alarm {
            Some(a) => alarm_uevent_or_wake(a, &sock, wake.as_ref(), &mut buf, left),
            None => poll_uevent_or_wake(&sock, wake.as_ref(), &mut buf, left),
        };
        match polled {
            Ok(WakeSource::Alarm) => return th.finish_timeout(),
            Ok(WakeSource::File { screen_only }) => {
                // 仅亮灭屏边沿：维持稳态不变，shell 下一步只重算屏幕相关的锁与间隔
                if th.maintain && !screen_only {
                    th.write_maintain_stable(false);
                }
                eprintln!("qscd: wake=file");
                return EXIT_OK;
            }
            Ok(WakeSource::Power) => {
                let reason = th.wake_reason_since(start.plugged, start.level, start.temp);
                if let Some(reason) = reason {
                    if sock.drain_event_burst(&mut buf).is_err() {
                        eprintln!("qscd: reason=event_drain");
                        return EXIT_UNUSABLE;
                    }
                    if th.maintain {
                        th.write_maintain_stable(false);
                    }
                    eprintln!("qscd: wake={reason}");
                    return EXIT_OK;
                }
                // maintain 稳态：吞事件继续睡
            }
            Ok(WakeSource::Timeout) => {}
            Err(_) => {
                eprintln!("qscd: reason=netlink_recv");
                return EXIT_UNUSABLE;
            }
        }
    }
}
