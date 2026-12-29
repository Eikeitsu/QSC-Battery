use std::path::Path;
use std::sync::OnceLock;
use std::time::{Duration, Instant};

pub(crate) const NETLINK_KOBJECT_UEVENT: libc::c_int = 15;
pub(crate) const RECV_BUF: usize = 8192;
/// 剩余时间不足这么点就直接收工，避免极短的 poll 超时造成忙等。
pub(crate) const RECV_MIN_TIMEOUT: Duration = Duration::from_millis(1);

pub(crate) const EXIT_OK: u8 = 0;
pub(crate) const EXIT_UNUSABLE: u8 = 2;
pub(crate) const EXIT_NO_HIT: u8 = 1;

/// DeepPark v2：允许小时级未插电超时（与 shell deep_idle_sec 上限 14400 对齐）
pub(crate) const WAIT_MAX_CAP: u64 = 14400;
pub(crate) const WAIT_MAX_DEFAULT: u64 = 30;
pub(crate) const WAIT_FLOOR_DEFAULT: u64 = 3;

/// 内核 uevent 组播套接字。Drop 时关闭 fd。
pub(crate) struct UeventSocket {
    fd: libc::c_int,
}

impl UeventSocket {
    pub(crate) fn open() -> Option<Self> {
        // SAFETY: 仅以常量参数调用 socket(2)，不涉及指针；失败返回 -1。
        let fd = unsafe {
            libc::socket(
                libc::AF_NETLINK,
                libc::SOCK_DGRAM | libc::SOCK_CLOEXEC,
                NETLINK_KOBJECT_UEVENT,
            )
        };
        if fd < 0 {
            return None;
        }
        // 提前建好，后续任何早退都会经 Drop 关闭 fd
        let sock = Self { fd };

        // SAFETY: sockaddr_nl 是纯 POD，全零是合法初值。
        let mut addr: libc::sockaddr_nl = unsafe { std::mem::zeroed() };
        addr.nl_family = libc::AF_NETLINK as u16;
        addr.nl_pid = 0; // 交给内核分配，避免与其它监听者冲突
        addr.nl_groups = 1; // 组 1 = kobject uevent 广播

        let addr_ptr = &addr as *const libc::sockaddr_nl as *const libc::sockaddr;
        let addr_len = std::mem::size_of::<libc::sockaddr_nl>() as libc::socklen_t;
        // SAFETY: addr 已完全初始化，长度取自其自身类型。
        let rc = unsafe { libc::bind(sock.fd, addr_ptr, addr_len) };
        if rc < 0 {
            return None;
        }

        // wait/watch 通过 poll 按剩余时间控制阻塞，这里不预设 socket 超时
        Some(sock)
    }

    pub(crate) fn raw_fd(&self) -> libc::c_int {
        self.fd
    }

    pub(crate) fn set_recv_timeout(&self, dur: Duration) -> Option<()> {
        let tv = libc::timeval {
            tv_sec: dur.as_secs() as libc::time_t,
            tv_usec: dur.subsec_micros() as libc::suseconds_t,
        };
        let tv_ptr = &tv as *const libc::timeval as *const libc::c_void;
        let tv_len = std::mem::size_of::<libc::timeval>() as libc::socklen_t;
        // SAFETY: tv 已完全初始化，长度取自其自身类型。
        let rc = unsafe {
            libc::setsockopt(self.fd, libc::SOL_SOCKET, libc::SO_RCVTIMEO, tv_ptr, tv_len)
        };
        if rc < 0 {
            None
        } else {
            Some(())
        }
    }

    /// 非阻塞收一包：Some(true)=power_supply；Some(false)=其它；None=暂无数据
    pub(crate) fn recv_nonblock(&self, buf: &mut [u8]) -> std::io::Result<Option<bool>> {
        let ptr = buf.as_mut_ptr() as *mut libc::c_void;
        // SAFETY: ptr 与长度来自同一 buf
        let n = unsafe { libc::recv(self.fd, ptr, buf.len(), libc::MSG_DONTWAIT) };
        if n > 0 {
            return Ok(Some(is_power_supply_event(&buf[..n as usize])));
        }
        if n == 0 {
            return Ok(Some(false));
        }
        let err = std::io::Error::last_os_error();
        match err.raw_os_error() {
            Some(libc::EAGAIN) | Some(libc::EINTR) => Ok(None),
            _ => Err(err),
        }
    }

    /// 先用 poll 明确控制超时，再接收一个 uevent。
    ///
    /// Android 部分内核对 netlink socket 的 SO_RCVTIMEO 行为并不稳定，
    /// 不能只依赖 recv 自身超时，否则 service 可能永远卡在第一轮。
    /// Ok(Some(true))=命中 power_supply 事件；Ok(Some(false))=其它事件；
    /// Ok(None)=接收超时或被信号打断；Err=套接字不可用
    pub(crate) fn poll_once(
        &self,
        buf: &mut [u8],
        timeout: Duration,
    ) -> std::io::Result<Option<bool>> {
        let timeout_ms = timeout.as_millis().clamp(1, i32::MAX as u128) as libc::c_int;
        let mut descriptor = libc::pollfd {
            fd: self.fd,
            events: libc::POLLIN,
            revents: 0,
        };
        // SAFETY: descriptor 指向一个有效的 pollfd，数量为 1。
        let ready = unsafe { libc::poll(&mut descriptor, 1, timeout_ms) };
        if ready == 0 {
            return Ok(None);
        }
        if ready < 0 {
            let err = std::io::Error::last_os_error();
            return if err.raw_os_error() == Some(libc::EINTR) {
                Ok(None)
            } else {
                Err(err)
            };
        }
        self.recv_nonblock(buf)
    }

    /// 命中一个事件后短暂排空同一波事件，避免充电器一次状态变化唤醒多轮 shell。
    pub(crate) fn drain_event_burst(&self, buf: &mut [u8]) -> std::io::Result<()> {
        let deadline = Instant::now() + Duration::from_millis(50);
        loop {
            let left = deadline.saturating_duration_since(Instant::now());
            if left < RECV_MIN_TIMEOUT {
                return Ok(());
            }
            match self.poll_once(buf, left)? {
                Some(_) => {}
                None => return Ok(()),
            }
        }
    }
}

impl Drop for UeventSocket {
    fn drop(&mut self) {
        // SAFETY: fd 由本类型独占，Drop 只会执行一次。
        unsafe { libc::close(self.fd) };
    }
}

pub(crate) fn contains(haystack: &[u8], needle: &[u8]) -> bool {
    if needle.is_empty() || haystack.len() < needle.len() {
        return false;
    }
    haystack.windows(needle.len()).any(|w| w == needle)
}

pub(crate) fn is_power_supply_event(payload: &[u8]) -> bool {
    let mut subsystem = false;
    let mut power_path = false;
    let mut supply_name = false;

    for field in payload.split(|byte| *byte == 0) {
        if field == b"SUBSYSTEM=power_supply" {
            subsystem = true;
        } else if let Some(path) = field.strip_prefix(b"DEVPATH=") {
            power_path = contains(path, b"/power_supply/");
        } else if let Some(name) = field.strip_prefix(b"POWER_SUPPLY_NAME=") {
            supply_name = !name.is_empty();
        }
    }

    subsystem && (power_path || supply_name)
}

#[cfg(test)]
pub(crate) fn wait_event(max_secs: u64, floor_secs: u64) -> u8 {
    wait_event_with_wake(max_secs, floor_secs, &[])
}

pub(crate) fn wait_event_with_wake(max_secs: u64, floor_secs: u64, wake_files: &[String]) -> u8 {
    use crate::wake::{poll_uevent_or_wake, WakeSource, WakeWatch};

    let floor = floor_secs.min(max_secs);
    if floor > 0 {
        std::thread::sleep(Duration::from_secs(floor));
    }
    let remaining = max_secs.saturating_sub(floor);
    if remaining == 0 {
        return EXIT_OK;
    }

    let Some(sock) = UeventSocket::open() else {
        eprintln!("qscd: reason=netlink_open");
        return EXIT_UNUSABLE;
    };
    let wake = WakeWatch::open(wake_files);

    let deadline = Instant::now() + Duration::from_secs(remaining);
    let mut buf = [0u8; RECV_BUF];
    loop {
        let left = deadline.saturating_duration_since(Instant::now());
        if left < RECV_MIN_TIMEOUT {
            return EXIT_OK;
        }
        match poll_uevent_or_wake(&sock, wake.as_ref(), &mut buf, left) {
            Ok(WakeSource::File { .. }) | Ok(WakeSource::Power) => {
                if sock.drain_event_burst(&mut buf).is_err() {
                    eprintln!("qscd: reason=event_drain");
                    return EXIT_UNUSABLE;
                }
                return EXIT_OK;
            }
            Ok(WakeSource::Timeout) | Ok(WakeSource::Alarm) => {
                if std::env::var_os("QSCD_DEBUG").is_some() {
                    eprintln!("qscd: wake=timeout 等待超时，继续监听供电事件");
                }
            }
            Err(_) => {
                eprintln!("qscd: reason=netlink_recv");
                return EXIT_UNUSABLE;
            }
        }
    }
}

/// 单行 sysfs 读取；读不到返回 None，并去掉首尾空白
pub(crate) fn read_text(path: &str) -> Option<String> {
    Some(std::fs::read_to_string(path).ok()?.trim().to_string())
}

pub(crate) fn read_int(path: &str) -> Option<i64> {
    read_text(path)?.parse::<i64>().ok()
}

/// 温度节点（相对 power_supply）与 shell 侧记录除数用的键，顺序即读取优先级
pub(crate) const TEMP_NODES: [(&str, &str); 3] = [
    ("battery/temp", "battery"),
    ("bms/temp", "bms"),
    ("battery/batt_temp", "batt_temp"),
];

/// 各温度节点的换算除数，由 shell 对照 dumpsys battery 校准后写入
/// `<data>/temp_div_<键>`。None = 尚未校准
#[derive(Debug, Default, Clone, Copy, PartialEq, Eq)]
pub(crate) struct TempDivisors {
    pub(crate) values: [Option<i64>; 3],
}

impl TempDivisors {
    pub(crate) fn load(datadir: &Path) -> Self {
        let mut values = [None; 3];
        for (slot, (_, key)) in values.iter_mut().zip(TEMP_NODES) {
            *slot = std::fs::read_to_string(datadir.join(format!("temp_div_{key}")))
                .ok()
                .and_then(|v| v.trim().parse::<i64>().ok())
                .filter(|d| matches!(d, 1 | 10 | 100 | 1000));
        }
        Self { values }
    }

    /// 守护装在 `<模块>/bin/qscd`，数据在同级的 `<模块>/data`。
    /// 假 sysfs 不读宿主机上的校准结果。
    pub(crate) fn installed(root: &str) -> Self {
        static CACHE: OnceLock<TempDivisors> = OnceLock::new();
        if !root.is_empty() {
            return Self::default();
        }
        *CACHE.get_or_init(|| {
            let Ok(exe) = std::env::current_exe() else {
                return Self::default();
            };
            match exe.parent().and_then(Path::parent) {
                Some(module) => Self::load(&module.join("data")),
                None => Self::default(),
            }
        })
    }
}

/// 温度归一化：与 shell 侧 qsc_temp_convert 同一套换算。
/// 有校准除数就固定用它；否则 <1000 按内核标准 0.1°C，
/// 不能把 raw<100 当成整数摄氏度（#59：9.7°C 被读成 97°C）。
pub(crate) fn normalize_temp(raw: i64, divisor: Option<i64>) -> Option<i64> {
    let abs = raw.unsigned_abs();
    if abs > 9_999_999 {
        return None;
    }
    let div = divisor.unwrap_or(if abs >= 10_000 {
        1000
    } else if abs >= 1000 {
        100
    } else {
        10
    });
    let v = raw / div;
    if (-20..=100).contains(&v) {
        Some(v)
    } else {
        None
    }
}

#[derive(Debug, PartialEq, Eq)]
pub(crate) enum SnapshotSource {
    Battery,
    Bms,
    Soc,
    Missing,
}

#[derive(Debug, PartialEq, Eq)]
pub(crate) enum SnapshotFailure {
    None,
    LevelMissing,
    TemperatureMissing,
    StatusMissing,
}

#[derive(Debug, PartialEq, Eq)]
pub(crate) struct BatterySnapshot {
    pub(crate) level: Option<i64>,
    pub(crate) temp: Option<i64>,
    pub(crate) status: Option<String>,
    pub(crate) plugged: bool,
    pub(crate) source: SnapshotSource,
    pub(crate) failure: SnapshotFailure,
}

impl BatterySnapshot {
    pub(crate) fn read(root: &str) -> Self {
        Self::read_with(root, TempDivisors::installed(root))
    }

    pub(crate) fn read_with(root: &str, divisors: TempDivisors) -> Self {
        let base = format!("{root}/sys/class/power_supply");
        let mut level = None;
        let mut source = SnapshotSource::Missing;
        for (path, candidate) in [
            (format!("{base}/battery/capacity"), SnapshotSource::Battery),
            (format!("{base}/bms/capacity"), SnapshotSource::Bms),
            (format!("{base}/battery/soc"), SnapshotSource::Soc),
        ] {
            if let Some(value) = read_int(&path) {
                level = Some(value);
                source = candidate;
                break;
            }
        }
        let temp = TEMP_NODES
            .into_iter()
            .zip(divisors.values)
            .find_map(|((node, _), div)| {
                read_int(&format!("{base}/{node}")).and_then(|raw| normalize_temp(raw, div))
            });
        let status = read_text(&format!("{base}/battery/status"))
            .or_else(|| read_text(&format!("{base}/bms/status")));
        let failure = if level.is_none() {
            SnapshotFailure::LevelMissing
        } else if temp.is_none() {
            SnapshotFailure::TemperatureMissing
        } else if status.is_none() {
            SnapshotFailure::StatusMissing
        } else {
            SnapshotFailure::None
        };
        Self {
            level,
            temp,
            status,
            plugged: PowerState::read(root).plugged,
            source,
            failure,
        }
    }
}

/// 与 shell 侧 `qsc_ps_plugged` 对齐的最小电源状态。
///
/// MCA/K90U：`online` 常为 0、充电时常掉 VBUS；`present` 需电流/充电态旁证。
/// 孤立 `Not charging` / 孤立放电 `present` 不判插电。
#[derive(Debug, Default, PartialEq, Eq)]
pub(crate) struct PowerState {
    pub(crate) plugged: bool,
}

impl PowerState {
    fn vbus_live(base: &str) -> bool {
        match read_int(&format!("{base}/usb/voltage_now")) {
            Some(v) if v > 3_000_000 => true,
            // mV 3..20V：仅当 present/online=1（拒 18000/25000 噪声假插电）
            Some(v) if (3_000..=20_000).contains(&v) => {
                read_int(&format!("{base}/usb/online")) == Some(1)
                    || read_int(&format!("{base}/usb/present")) == Some(1)
            }
            _ => false,
        }
    }

    fn type_live(base: &str) -> bool {
        // usb_type 方括号选型：Pixel 插电 [DCP]，未插电 [Unknown]
        if let Some(value) = read_text(&format!("{base}/usb/usb_type")) {
            if value.contains("[Unknown]")
                || value.contains("[UNKNOWN]")
                || value.contains("[None]")
                || value.contains("[NONE]")
            {
                // fall through to real_type/type
            } else if value.contains('[') && value.contains(']') {
                return true;
            }
        }
        for path in [format!("{base}/usb/real_type"), format!("{base}/usb/type")] {
            if let Some(value) = read_text(&path) {
                // 裸 USB 在 Pixel 上插拔不变，不当证据
                if !matches!(
                    value.as_str(),
                    "" | "Unknown" | "UNKNOWN" | "None" | "NONE" | "USB"
                ) {
                    return true;
                }
            }
        }
        false
    }

    /// MCA 适配器仍供电：real_type / power_max（线插着但智能插座断电时会掉）
    fn mca_adapter_live(root: &str) -> bool {
        let paths = [
            "/sys/devices/platform/soc/soc:mca_business_charger/real_type",
            "/sys/devices/platform/soc/soc:mca_charger/real_type",
            "/sys/class/xm_power/charger/mca_business_charger/real_type",
            "/sys/devices/platform/soc/soc:mca_business_charger/power_max",
            "/sys/devices/platform/soc/soc:mca_business_charger/quick_charge_type",
            "/sys/devices/platform/soc/soc:mca_strategy_quick_charge/power_max",
            "/sys/devices/platform/soc/soc:mca_strategy_quick_charge/quick_charge_type",
        ];
        for p in paths {
            let path = if root.is_empty() {
                std::path::PathBuf::from(p)
            } else if let Some(rest) = p.strip_prefix('/') {
                std::path::Path::new(root).join(rest)
            } else {
                std::path::Path::new(root).join(p)
            };
            let Some(value) = read_text(&path.to_string_lossy()) else {
                continue;
            };
            if p.ends_with("real_type") {
                if !matches!(value.as_str(), "" | "Unknown" | "UNKNOWN" | "None" | "NONE") {
                    return true;
                }
            } else if value.parse::<i64>().ok().is_some_and(|n| n > 0) {
                return true;
            }
        }
        false
    }

    /// usb/ac online：仅放电须 VBUS/MCA（MCA 充电常 Not charging + online=1）。
    fn online_corroborated(base: &str, root: &str) -> bool {
        if Self::looks_discharging(base) {
            return Self::vbus_live(base) || Self::mca_adapter_live(root);
        }
        true
    }

    /// UCSI/TCPM：比 usb/online 更易粘住；Not charging/放电无 VBUS/MCA 时不认。
    fn ucsi_online_ok(base: &str, root: &str) -> bool {
        if Self::vbus_live(base) || Self::mca_adapter_live(root) {
            return true;
        }
        if Self::looks_discharging(base) {
            return false;
        }
        !matches!(
            read_text(&format!("{base}/battery/status")).as_deref(),
            Some("Not charging" | "Notcharging" | "not_charging")
        )
    }

    fn current_abs_ua(base: &str) -> Option<u64> {
        for name in ["battery", "bms", "soc"] {
            if let Some(cur) = read_int(&format!("{base}/{name}/current_now")) {
                let mut abs = cur.unsigned_abs();
                // |I|<10000 更像 mA
                if abs > 0 && abs < 10_000 {
                    abs *= 1000;
                }
                return Some(abs);
            }
        }
        None
    }

    fn looks_discharging(base: &str) -> bool {
        let st = read_text(&format!("{base}/battery/status")).unwrap_or_default();
        if !matches!(st.as_str(), "Discharging" | "discharging") {
            return false;
        }
        Self::current_abs_ua(base).is_some_and(|ua| ua > 10_000)
    }

    fn charging_current_live(base: &str) -> bool {
        Self::current_abs_ua(base).is_some_and(|ua| ua >= 150_000)
    }

    fn status_charge_like(base: &str) -> bool {
        matches!(
            read_text(&format!("{base}/battery/status")).as_deref(),
            Some(
                "Charging"
                    | "charging"
                    | "Full"
                    | "full"
                    | "Not charging"
                    | "Notcharging"
                    | "not_charging"
            )
        )
    }

    /// 与 shell `qsc_device_is_mca` 粗对齐（有 handle_state / xm_power 即 MCA 族）
    fn device_is_mca(root: &str) -> bool {
        let candidates = [
            "/sys/devices/platform/soc/soc:mca_business_charger/handle_state",
            "/sys/devices/platform/soc/soc:mca_charger/handle_state",
            "/sys/devices/platform/soc@0/soc:mca_charger/handle_state",
            "/sys/devices/platform/soc@0/mca_charger/handle_state",
            "/sys/class/xm_power/charger/mca_business_charger/handle_state",
            "/sys/class/xm_power/charger/mca_charger/handle_state",
            "/sys/class/xm_power/charger/charge_interface/charge_enable",
            "/sys/class/xm_power/charger/charge_interface/input_suspend",
        ];
        candidates.iter().any(|p| {
            let path = if root.is_empty() {
                std::path::PathBuf::from(p)
            } else if let Some(rest) = p.strip_prefix('/') {
                std::path::Path::new(root).join(rest)
            } else {
                std::path::Path::new(root).join(p)
            };
            path.exists()
        })
    }

    pub(crate) fn read(root: &str) -> Self {
        let base = format!("{root}/sys/class/power_supply");

        for name in [
            "usb",
            "qc_usb",
            "ac",
            "dc",
            "wireless",
            "charger",
            "main-charger",
        ] {
            if read_int(&format!("{base}/{name}/online")) == Some(1) {
                if !Self::online_corroborated(&base, root) {
                    continue;
                }
                return Self { plugged: true };
            }
        }
        if read_int(&format!("{base}/battery/charger_online")) == Some(1)
            && Self::online_corroborated(&base, root)
        {
            return Self { plugged: true };
        }
        // UCSI / Pixel TCPM
        if let Ok(entries) = std::fs::read_dir(&base) {
            for ent in entries.flatten() {
                let name = ent.file_name().to_string_lossy().to_string();
                if !(name.starts_with("ucsi") || name.starts_with("tcpm")) {
                    continue;
                }
                let online = ent.path().join("online");
                if read_int(&online.to_string_lossy()) == Some(1) {
                    if !Self::ucsi_online_ok(&base, root) {
                        continue;
                    }
                    return Self { plugged: true };
                }
            }
        }

        for name in ["usb", "qc_usb", "wireless", "ac", "main-charger"] {
            if read_int(&format!("{base}/{name}/present")) == Some(1) {
                if Self::vbus_live(&base) || Self::type_live(&base) {
                    return Self { plugged: true };
                }
                if Self::looks_discharging(&base) {
                    continue;
                }
                if Self::charging_current_live(&base) {
                    return Self { plugged: true };
                }
                // MCA：充电时常掉 VBUS；present + Charging/Full 仍算插电。
                // Not charging 须 VBUS/适配器：停充后 present 常粘，智能插座断电不能当插着。
                if Self::device_is_mca(root)
                    && Self::status_charge_like(&base)
                    && !Self::looks_discharging(&base)
                {
                    match read_text(&format!("{base}/battery/status")).as_deref() {
                        Some("Not charging" | "Notcharging" | "not_charging") => {
                            if Self::vbus_live(&base) || Self::mca_adapter_live(root) {
                                return Self { plugged: true };
                            }
                        }
                        _ => return Self { plugged: true },
                    }
                }
            }
        }

        // 类型/VBUS 不能单信：需另有端口
        if Self::type_live(&base) {
            let any_port = [
                "usb",
                "qc_usb",
                "ac",
                "dc",
                "wireless",
                "charger",
                "main-charger",
            ]
            .into_iter()
            .any(|n| {
                read_int(&format!("{base}/{n}/online")) == Some(1)
                    || read_int(&format!("{base}/{n}/present")) == Some(1)
            });
            if any_port || Self::vbus_live(&base) {
                return Self { plugged: true };
            }
        }
        if Self::vbus_live(&base) {
            return Self { plugged: true };
        }

        if matches!(
            read_text(&format!("{base}/battery/status")).as_deref(),
            Some("Charging" | "Full")
        ) {
            if read_int(&format!("{base}/battery/online")) == Some(1) {
                return Self { plugged: true };
            }
            if Self::charging_current_live(&base) {
                return Self { plugged: true };
            }
        }

        if matches!(
            read_text(&format!("{base}/battery/status")).as_deref(),
            Some("Not charging" | "Notcharging" | "not_charging")
        ) && Self::charging_current_live(&base)
        {
            return Self { plugged: true };
        }

        Self::default()
    }
}

pub(crate) fn parse_secs(arg: Option<&str>, default: u64, max: u64) -> u64 {
    arg.and_then(|s| s.trim().parse::<u64>().ok())
        .unwrap_or(default)
        .min(max)
}
