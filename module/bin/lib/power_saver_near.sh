#!/system/bin/sh
# 近阈值阶梯（由 power_saver_idle.sh 加载）：离停充 / 恢复阈值越近查得越勤，
# 并保证息屏休眠时也能按时醒来——poll 超时与 sleep 走单调时钟，休眠期间不计时，
# 单靠缩短间隔，「3 秒后再看」会被拖到下一次电量 uevent（约 1 分钟，足够冲过 1~2%）。
#
# 档位写死、不暴露配置：正确值取决于充电速度与唤醒机制，不是用户偏好。
#   停充侧（充电中约 1%/分钟）：差 3% → 30s 闹钟；差 2% → 15s 闹钟；差 1% → 3s 持锁
#   恢复侧（停充维持，息屏掉电很慢）：差 3% → 120s；差 2% → 60s；差 1% → 30s，只用闹钟
#     （差 1% 可能停留数小时，持锁会整夜挡住休眠）
# 闹钟 = qscd watch --alarm（CLOCK_BOOTTIME_ALARM，休眠中到点叫醒）；
# 持锁 = 带超时的内核短锁，每轮续期，到点由内核自动释放。
# 判定停充到写完节点由 switch_eval.sh 自己持锁。

QSC_NEAR_LOCK=qsc_near
# qscd 闹钟醒来后交接给 shell 的短锁（毫秒），覆盖到本 shell 接手
QSC_NEAR_HANDOFF_MS=5000
# 闹钟醒来后护住本轮满评估（秒）
QSC_NEAR_ROUND_HOLD=15

# 本轮档位。写 QSC_PS_NEAR_SIDE（stop|resume）、QSC_PS_NEAR_SECS、QSC_PS_NEAR_WAKE（alarm|hold）；
# 不在窗口内返回 1
qsc_ps_near_tier() {
	local lvl gap
	QSC_PS_NEAR_SIDE=""
	QSC_PS_NEAR_SECS=0
	QSC_PS_NEAR_WAKE=""
	[ ! -f "$MODULE_OFF_FLAG" ] || return 1
	type qsc_ps_plugged >/dev/null 2>&1 && qsc_ps_plugged || return 1
	lvl="$(cat "${PSDIR:-/sys/class/power_supply}/battery/capacity" 2>/dev/null | tr -d ' \r\n')"
	case "$lvl" in ""|*[!0-9]*) return 1 ;; esac
	if [ -f "$DATADIR/power_switch" ]; then
		qsc_ps_resume_points || return 1
		case "$QSC_PS_RESUME" in ""|*[!0-9]*) return 1 ;; esac
		gap=$((lvl - QSC_PS_RESUME))
		case "$gap" in
			1) QSC_PS_NEAR_SECS=30 ;;
			2) QSC_PS_NEAR_SECS=60 ;;
			3) QSC_PS_NEAR_SECS=120 ;;
			*) return 1 ;;
		esac
		QSC_PS_NEAR_SIDE=resume
		QSC_PS_NEAR_WAKE=alarm
		return 0
	fi
	[ "${QSC_PS_STOP:-101}" -le 100 ] 2>/dev/null || return 1
	qsc_power_stop_schedule_active || return 1
	gap=$((QSC_PS_STOP - lvl))
	case "$gap" in
		1)
			QSC_PS_NEAR_SECS=3
			QSC_PS_NEAR_WAKE=hold
			# 插着但没在充（电脑 USB 带不动等）：电量不会涨，持锁只会白白挡住休眠
			if type qsc_ps_charging_current_live >/dev/null 2>&1 &&
				! qsc_ps_charging_current_live; then
				QSC_PS_NEAR_SECS=15
				QSC_PS_NEAR_WAKE=alarm
			fi
			;;
		2) QSC_PS_NEAR_SECS=15; QSC_PS_NEAR_WAKE=alarm ;;
		3) QSC_PS_NEAR_SECS=30; QSC_PS_NEAR_WAKE=alarm ;;
		*) return 1 ;;
	esac
	QSC_PS_NEAR_SIDE=stop
	return 0
}

qsc_ps_near_release() {
	[ "${QSC_PS_NEAR_HELD:-0}" = "1" ] || return 0
	qsc_wakelock_release "$QSC_NEAR_LOCK"
	QSC_PS_NEAR_HELD=0
}

# 睡前调用（主服务）：按档位收紧间隔并决定怎么保证准时。
# $1=原计划秒数；结果写 QSC_PS_NEAR_EFF，QSC_PS_NEAR_ALARM=1 时 qscd 走闹钟
qsc_ps_near_plan() {
	local secs="$1" wake sig
	case "$secs" in ""|*[!0-9]*) secs=30 ;; esac
	QSC_PS_NEAR_EFF="$secs"
	QSC_PS_NEAR_ALARM=0
	if ! qsc_ps_near_tier; then
		qsc_ps_near_release
		QSC_PS_NEAR_SIG=""
		return 1
	fi
	[ "$QSC_PS_NEAR_SECS" -lt "$secs" ] 2>/dev/null && QSC_PS_NEAR_EFF="$QSC_PS_NEAR_SECS"
	wake="$QSC_PS_NEAR_WAKE"
	# 无闹钟能力（C 版 / 无守护 / 守护暂不可用）：停充侧退回持锁；恢复侧只靠电量 uevent
	if [ "$wake" = "alarm" ] &&
		! { qsc_ps_native_ready && qsc_native_has alarm; }; then
		if [ "$QSC_PS_NEAR_SIDE" = "stop" ]; then
			wake=hold
		else
			wake=""
		fi
	fi
	case "$wake" in
		hold)
			# 余量覆盖醒后这一轮满评估，下一轮睡前再续期
			qsc_wakelock_hold "$QSC_NEAR_LOCK" "$((QSC_PS_NEAR_EFF + 20))" &&
				QSC_PS_NEAR_HELD=1
			;;
		alarm)
			qsc_ps_near_release
			QSC_PS_NEAR_ALARM=1
			;;
		*) qsc_ps_near_release ;;
	esac
	sig="$QSC_PS_NEAR_SIDE:$QSC_PS_NEAR_EFF:${wake:-none}"
	if [ "$sig" != "${QSC_PS_NEAR_SIG:-}" ]; then
		QSC_PS_NEAR_SIG="$sig"
		qsc_dbg "近阈值阶梯：side=$QSC_PS_NEAR_SIDE secs=$QSC_PS_NEAR_EFF wake=${wake:-none}"
	fi
	return 0
}

# 闹钟叫醒后：短锁护住本轮满评估（qscd 的交接锁只有几秒）
qsc_ps_near_after_wait() {
	[ "${QSC_PS_NEAR_ALARM:-0}" = "1" ] || return 0
	QSC_PS_NEAR_ALARM=0
	qsc_wakelock_hold "$QSC_NEAR_LOCK" "$QSC_NEAR_ROUND_HOLD" && QSC_PS_NEAR_HELD=1
	return 0
}
