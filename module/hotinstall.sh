#!/system/bin/sh
# 热更新后立即拉起服务，并把模块简介从「等待开机」改成热更新状态
PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:$PATH
MODDIR="${0%/*}"

HU_LOG="/data/adb/qsc/runtime/diagnostics/hot_update.log"
hu_note() {
	mkdir -p "${HU_LOG%/*}" 2>/dev/null
	echo "$(date '+%Y-%m-%d %H:%M:%S') $*" >>"$HU_LOG" 2>/dev/null
}
hu_note "hotinstall: pid=$$ ppid=$PPID sh=$(readlink /proc/$$/exe 2>/dev/null) dir=$MODDIR"

# 收尾作业（worker）在跑时由它独占：管理器（如 KernelSU）按 MODULE_HOT_RUN_SCRIPT
# 自行执行本脚本时，worker 可能正在停服/覆盖文件，此时拉服务会跑在半更新目录上
if [ "${QSC_HOT_FROM_WORKER:-0}" != "1" ]; then
	_wk_pid="$(cat /data/adb/qsc/hot_update/lock/pid 2>/dev/null | tr -d ' \r\n')"
	case "$_wk_pid" in
		""|*[!0-9]*) ;;
		*)
			if kill -0 "$_wk_pid" 2>/dev/null; then
				hu_note "hotinstall: 收尾作业 pid=$_wk_pid 进行中，交给它拉起服务，本次退出"
				exit 0
			fi
			;;
	esac
fi

qsc_hot_mark_transaction_apply() {
	local txn="/data/adb/qsc/hot_update/transactions/QSC_Battery/state"
	[ -f "$txn" ] || return 0
	sed -i 's/^state=.*/state=apply/' "$txn" 2>/dev/null || true
}

qsc_hot_stop_description_worker() {
	local root="$1" pid_file pid i
	pid_file="$root/data/description_worker.pid"
	pid="$(cat "$pid_file" 2>/dev/null | tr -d ' \r\n')"
	case "$pid" in
		""|*[!0-9]*) ;;
		*)
			kill "$pid" 2>/dev/null || true
			i=0
			while kill -0 "$pid" 2>/dev/null && [ "$i" -lt 5 ]; do
				sleep 1
				i=$((i + 1))
			done
			kill -9 "$pid" 2>/dev/null || true
			;;
	esac
	rm -f "$pid_file" 2>/dev/null
	rm -rf "$root/data/.description_worker.lock" "$root/data/.description.lock" 2>/dev/null
}

# 先停止旧 worker，避免它在热更新过渡文案之后又用旧代码覆盖 module.prop。
qsc_hot_stop_description_worker "$MODDIR"
[ "$MODDIR" = "/data/adb/modules/QSC_Battery" ] ||
	qsc_hot_stop_description_worker "/data/adb/modules/QSC_Battery"

# 先给出即时反馈：管理器列表不会停留在「等待开机就绪」
if [ -f "$MODDIR/bin/common.sh" ]; then
	# shellcheck disable=SC1090
	. "$MODDIR/bin/common.sh" 2>/dev/null || true
fi
if [ -f "$MODDIR/bin/lib/hot_update.sh" ]; then
	# shellcheck disable=SC1090
	. "$MODDIR/bin/lib/hot_update.sh" 2>/dev/null || true
	if type hot_update_migrate_legacy_paths >/dev/null 2>&1 &&
		! hot_update_migrate_legacy_paths; then
		sed -i 's/^state=.*/state=fallback/' \
			/data/adb/qsc/hot_update/transactions/QSC_Battery/state 2>/dev/null || true
		touch "$MODDIR/data/hot_update_fallback_reboot" 2>/dev/null
		if [ -f /data/adb/modules_update/QSC_Battery/module.prop ]; then
			touch "$MODDIR/update" 2>/dev/null
		else
			rm -f "$MODDIR/update" 2>/dev/null
		fi
		qsc_write_module_description "$(qsc_t status.hot_update_fallback_major)" \
			"$(qsc_t status.hot_update_fallback_inner)" \
			"$(qsc_t status.outer.hot_update_migration_failed)"
		exit 0
	fi
fi
qsc_hot_mark_transaction_apply
if type qsc_write_module_description >/dev/null 2>&1; then
	qsc_write_module_description "$(qsc_t status.hot_update_applied_major)" \
		"$(qsc_t status.hot_update_applied_inner)" \
		"$(qsc_t status.hot_update_applied_outer)"
fi
mkdir -p "$MODDIR/data" 2>/dev/null
rm -f "$MODDIR/data/hot_update_fallback_reboot" 2>/dev/null
date '+%Y-%m-%d %H:%M:%S' >"$MODDIR/data/hot_update_at" 2>/dev/null

# 结束旧的 service 循环与单次 switch
for _pat in \
	"$MODDIR/service.sh" \
	"$MODDIR/bin/qsc_switch.sh" \
	"/data/adb/modules/QSC_Battery/service.sh" \
	"/data/adb/modules/QSC_Battery/bin/qsc_switch.sh"
do
	pkill -f "$_pat" 2>/dev/null || true
done
sleep 1
# 旧版 service 的 TERM trap 不退出：残留则强杀，否则新服务被单实例挡掉、verifier 误判
_k=0
while pgrep -f "$MODDIR/service.sh" >/dev/null 2>&1 && [ "$_k" -lt 3 ]; do
	sleep 1
	_k=$((_k + 1))
done
for _pat in \
	"$MODDIR/service.sh" \
	"$MODDIR/bin/qsc_switch.sh" \
	"/data/adb/modules/QSC_Battery/service.sh" \
	"/data/adb/modules/QSC_Battery/bin/qsc_switch.sh"
do
	pkill -9 -f "$_pat" 2>/dev/null || true
done
# pkill 后清单实例锁，避免新 service 秒退、verifier 读到空 pid/loops
mkdir -p "$MODDIR/data" 2>/dev/null
rm -f "$MODDIR/data/service.lock" \
	"$MODDIR/data/service_pid" \
	"$MODDIR/data/service_loop_count" \
	"$MODDIR/data/service_heartbeat" 2>/dev/null
rm -rf "$MODDIR/data/service.lock.d" 2>/dev/null

# 停服后先还原可能残留的停充节点，避免热更新后插电充不进
if type qsc_hot_prestop_safeguard >/dev/null 2>&1; then
	qsc_hot_prestop_safeguard "$MODDIR" || true
elif [ -f "$MODDIR/bin/lib/hot_update_charge.sh" ]; then
	# shellcheck disable=SC1090
	. "$MODDIR/bin/lib/hot_update_charge.sh" 2>/dev/null || true
	type qsc_hot_prestop_safeguard >/dev/null 2>&1 &&
		qsc_hot_prestop_safeguard "$MODDIR" || true
fi

# 与开机一致用管理器 busybox ash 跑服务；PATH 里的 sh 可能是 /system/bin/sh（mksh）
qsc_hot_service_bb() {
	for _bb in /data/adb/magisk/busybox /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox; do
		[ -x "$_bb" ] && { echo "$_bb"; return 0; }
	done
	return 1
}
qsc_hot_start_service() {
	[ -f "$MODDIR/service.sh" ] || return 1
	_err="$MODDIR/data/service_start.err"
	_bb="$(qsc_hot_service_bb)"
	# 安装器结束时可能连带清理当前会话；让常驻服务先脱离该会话。
	if [ -n "$_bb" ]; then
		ASH_STANDALONE=1 "$_bb" setsid "$_bb" sh "$MODDIR/service.sh" </dev/null >/dev/null 2>"$_err" &
	elif command -v setsid >/dev/null 2>&1; then
		setsid sh "$MODDIR/service.sh" </dev/null >/dev/null 2>"$_err" &
	else
		nohup sh "$MODDIR/service.sh" </dev/null >/dev/null 2>"$_err" &
	fi
	hu_note "hotinstall: 拉起 service pid=$! via=${_bb:-sh}"
	return 0
}
qsc_hot_start_service || true
# 最多等 10s 看到 service_pid；没有则清锁再拉一次
_i=0
while [ "$_i" -lt 10 ]; do
	_spid="$(cat "$MODDIR/data/service_pid" 2>/dev/null | tr -d ' \r\n')"
	case "$_spid" in
		""|*[!0-9]*) ;;
		*)
			kill -0 "$_spid" 2>/dev/null && break
			;;
	esac
	sleep 1
	_i=$((_i + 1))
done
_spid="$(cat "$MODDIR/data/service_pid" 2>/dev/null | tr -d ' \r\n')"
_alive=0
case "$_spid" in
	""|*[!0-9]*) ;;
	*) kill -0 "$_spid" 2>/dev/null && _alive=1 ;;
esac
if [ "$_alive" != "1" ]; then
	rm -f "$MODDIR/data/service.lock" 2>/dev/null
	rm -rf "$MODDIR/data/service.lock.d" 2>/dev/null
	qsc_hot_start_service || true
fi

if type hot_update_start_verifier >/dev/null 2>&1; then
	if ! hot_update_start_verifier "$MODDIR" QSC_Battery; then
		sed -i 's/^state=.*/state=fallback/' \
			/data/adb/qsc/hot_update/transactions/QSC_Battery/state 2>/dev/null || true
		touch "$MODDIR/data/hot_update_fallback_reboot" 2>/dev/null
		if [ -f /data/adb/modules_update/QSC_Battery/module.prop ]; then
			touch "$MODDIR/update" 2>/dev/null
			qsc_write_module_description "$(qsc_t status.hot_update_fallback_major)" \
				"$(qsc_t status.hot_update_fallback_inner)" \
				"$(qsc_t status.outer.hot_update_verifier_failed)"
		else
			rm -f "$MODDIR/update" 2>/dev/null
			qsc_write_module_description "$(qsc_t status.hot_update_fallback_major)" \
				"$(qsc_t status.inner.reinstall_module)" \
				"$(qsc_t status.outer.hot_update_no_package)"
		fi
	fi
fi

echo "qsc: hotinstall done" >>/dev/kmsg 2>/dev/null || true
