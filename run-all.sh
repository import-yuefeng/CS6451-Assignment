#!/usr/bin/env bash
# Start, stop and check Roam with one command: the Part 1 monolith or the Part 2 microservices.
#
#   bash run-all.sh start [micro|mono]   start the microservices (default) or the monolith, plus the frontend
#   bash run-all.sh restart [micro|mono] stop everything, then start
#   bash run-all.sh status               which ports answer, and which version is running
#   bash run-all.sh logs [name]          follow one log (Ctrl+C to stop following), e.g. gateway, monolith, frontend
#   bash run-all.sh stop                 stop everything this script can start, whichever version it is
#

# ───────────────────────── bash 速查（本脚本用到的写法） ─────────────────────────
# $1 $2 ...          调用函数/脚本时传进来的第 1、2 个参数；$0 是脚本自己的路径
# ${1:-micro}        取 $1，如果没传或为空就用默认值 "micro"
# $(命令)            命令替换：运行括号里的命令，把它的输出当成字符串用
# "$var"             变量两边加双引号，防止路径里的空格（比如 "MSc. SE"）把它拆成几段
# [ 条件 ]           测试条件：-f 文件存在 / -d 目录存在 / -z 字符串为空 / -n 字符串非空 / = 和 != 比较字符串
# A && B             A 成功才执行 B；  A || B   A 失败才执行 B（常用来写"否则就……"）
# >文件  2>&1        把标准输出写进文件；2>&1 让错误输出也去同一个地方
# </dev/null         让命令不从键盘读输入
# 命令 &             放到后台运行，脚本不等它结束；紧接着的 $! 就是这个后台进程的 PID
# local x=...        函数里的局部变量，不影响函数外面
# 数组 ( "a" "b" )   "${数组[@]}" 取出全部元素，每个元素保持完整（不会因空格被拆开）
# ──────────────────────────────────────────────────────────────────────────────────

set -u                                   # 用到没定义的变量就立刻报错退出（防止拼错变量名还继续跑）
ROOT=$(cd "$(dirname "$0")" && pwd)      # 脚本所在目录的绝对路径 = 仓库根目录；从哪里运行脚本都一样
RUN="$ROOT/.run"                         # 日志和 PID 文件放这里（已在 .gitignore 里）

# name|folder|port, in start order. The gateway goes last only so its log is the last one you see.
# 每一项是用 | 分隔的三段字符串：服务名|目录|端口，后面用 IFS='|' read 拆开
MICRO=(
  "customer|$ROOT/services/customer-service|8081"
  "payment|$ROOT/services/payment-service|8082"
  "pricing|$ROOT/services/pricing-service|8083"
  "fleet|$ROOT/services/fleet-service|8084"
  "booking|$ROOT/services/booking-service|8085"
  "gateway|$ROOT/services/gateway|8080"
)
MONO=(
  "monolith|$ROOT/backend|8080"
)
FRONTEND="frontend|$ROOT/frontend|5173"

# 端口 $1 上有没有程序在监听？
# lsof -t 只输出 PID，-iTCP:端口 查这个 TCP 端口，-sTCP:LISTEN 只看"正在监听"的。
# 输出全部丢进 /dev/null，只用它的退出码：0 = 有人在听（真），非 0 = 没有（假）。
listening() { lsof -tiTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; }

# The version that was started last ("micro" or "mono"), or empty.
# start 时把版本写进 .run/mode，这里读出来；文件不存在就什么也不输出（= 空字符串）
running_mode() {
  if [ -f "$RUN/mode" ]; then cat "$RUN/mode"; fi
}

# Fill ENTRIES with the services of one version.
# bash 函数不能直接"返回数组"，所以这里给全局变量 ENTRIES 赋值，调用方随后读 ENTRIES
entries_for() {
  if [ "$1" = mono ]; then ENTRIES=("${MONO[@]}"); else ENTRIES=("${MICRO[@]}"); fi
}

# Start one Spring Boot app in the background.
start_app() {
  local name=$1 dir=$2 port=$3
  if [ ! -d "$dir" ]; then                       # 目录不存在 → 跳过
    echo "skip  $name: no folder $dir"; return   # return：结束这个函数（不是退出整个脚本）
  fi
  if listening "$port"; then                     # 端口已被占用 → 跳过，不重复启动
    echo "skip  $name: port $port already in use"; return
  fi
  if [ "$name" != monolith ] && [ ! -f "$dir/.env" ]; then
    cp "$ROOT/backend/.env" "$dir/.env"          # 微服务没有 .env 就从 backend 复制一份（数据库地址和密钥）
  fi
  # exec: the background process is Maven itself, with no shell left holding this terminal's output open
  # ( ... )  在子 shell 里执行，cd 不会影响当前脚本的目录
  # nohup    关掉终端后进程也不会被挂断
  # exec     用 mvnw 替换掉子 shell 本身，于是 $! 拿到的就是 Maven 的 PID
  # >日志 2>&1 &   输出和错误都写进日志，整个命令放到后台
  (cd "$dir" && exec nohup ./mvnw -q spring-boot:run) </dev/null >"$RUN/$name.log" 2>&1 &
  echo $! >"$RUN/$name.pid"                      # 记下后台进程 PID，stop 时用
  echo "start $name on $port (log: .run/$name.log)"
}

start() {
  local mode=${1:-micro}                         # 没指定版本就默认 micro
  if [ "$mode" != micro ] && [ "$mode" != mono ]; then
    echo "Unknown version '$mode': use micro or mono."; exit 1   # exit 1：整个脚本以"失败"退出
  fi
  if [ ! -f "$ROOT/backend/.env" ]; then
    echo "backend/.env is missing (DB_URL and DB_SECRET): ask tom for it."; exit 1
  fi
  local other
  other=$(running_mode)
  # 8080 已被占用，而且占用它的不是同一个版本 → 拒绝启动（monolith 和 gateway 都要用 8080）
  # ${other:-by something else}：other 为空时显示 "by something else"
  if listening 8080 && [ "$other" != "$mode" ]; then
    echo "Port 8080 is already taken (${other:-by something else}). Run: bash run-all.sh stop first"; exit 1
  fi

  mkdir -p "$RUN"                                # -p：目录已存在也不报错
  echo "$mode" >"$RUN/mode"                      # 记下现在跑的是哪个版本
  entries_for "$mode"
  for entry in "${ENTRIES[@]}"; do
    # IFS='|' 让 read 按 | 切分；<<<"$entry" 把字符串当作 read 的输入
    # 结果：name=customer  dir=.../customer-service  port=8081
    IFS='|' read -r name dir port <<<"$entry"
    start_app "$name" "$dir" "$port"
  done
  IFS='|' read -r name dir port <<<"$FRONTEND"
  # 装过依赖（有 node_modules）且端口空闲才启动前端；! 表示取反
  if [ -d "$dir/node_modules" ] && ! listening "$port"; then
    (cd "$dir" && exec nohup npm run dev) </dev/null >"$RUN/frontend.log" 2>&1 &
    echo $! >"$RUN/frontend.pid"
    echo "start frontend on $port (log: .run/frontend.log)"
  fi

  # 等服务起来：每秒检查一次，最多 120 秒
  echo "waiting for the services to come up..."
  for _ in $(seq 1 120); do                      # seq 1 120 输出 1..120；_ 表示这个循环变量用不到
    pending=0                                    # 还有没起来的服务吗？
    for entry in "${ENTRIES[@]}"; do
      IFS='|' read -r name dir port <<<"$entry"
      [ -f "$RUN/$name.pid" ] || continue        # 这次没启动它（被跳过）→ 不等它；continue 跳到下一个
      if ! listening "$port"; then
        # grep -q 只判断有没有匹配、不打印；日志里出现启动失败的字样 → 报错并不再等它
        if grep -q "APPLICATION FAILED TO START\|BUILD FAILURE" "$RUN/$name.log" 2>/dev/null; then
          echo "FAILED $name, see .run/$name.log:"; grep -A6 "APPLICATION FAILED\|ERROR" "$RUN/$name.log" | head -12
          rm -f "$RUN/$name.pid"
        else
          pending=1                              # 还在启动中，继续等
        fi
      fi
    done
    [ $pending = 0 ] && break                    # 全部起来了 → 跳出等待循环
    sleep 1
  done
  status
  echo
  echo "Open http://localhost:5173  (demo password: roam-demo, e.g. jordan@roam.test / ana@roam.test)"
  if [ "$mode" = micro ]; then
    echo "Check the back end:  bash services/smoke-gateway.sh"
  fi
}

# Stop the version that runs: whatever is on its ports, plus any saved process ids.
# When the version is not known (no .run/mode), try both.
stop() {
  local mode
  mode=$(running_mode)
  if [ -n "$mode" ]; then                        # 知道在跑哪个版本 → 只停那个版本
    entries_for "$mode"
  else                                           # 不知道 → 两个版本都试一遍
    ENTRIES=("${MICRO[@]}" "${MONO[@]}")
  fi
  for entry in "${ENTRIES[@]}" "$FRONTEND"; do
    IFS='|' read -r name dir port <<<"$entry"
    stop_one "$name" "$port"
  done
  rm -f "$RUN/mode"                              # -f：文件不存在也不报错
}

# Maven starts the app in a second Java process, so stop by port as well as by the saved process id.
# 只杀保存的 PID 不够：那是 Maven 进程，真正的 Java 应用是它启动的另一个进程，所以还要按端口找
stop_one() {
  local name=$1 port=$2 pids
  pids=$(lsof -tiTCP:"$port" -sTCP:LISTEN 2>/dev/null)         # 正在监听这个端口的 PID
  [ -f "$RUN/$name.pid" ] && pids="$pids $(cat "$RUN/$name.pid")"   # 再加上保存的 PID
  # ${pids// /}：把 pids 里所有空格删掉；删完还非空 → 确实有进程要停
  if [ -n "${pids// /}" ]; then
    kill $pids 2>/dev/null                       # 发 TERM 信号，让进程正常退出；$pids 不加引号，好让多个 PID 分开传
    echo "stop  $name"
  fi
  rm -f "$RUN/$name.pid"
}

status() {
  local mode
  mode=$(running_mode)
  if [ "$mode" = mono ]; then
    echo "version: monolith"
  elif [ "$mode" = micro ]; then
    echo "version: microservices"
  else
    echo "version: none started by this script"
  fi
  entries_for "${mode:-micro}"                   # 没在跑时按微服务列表显示
  for entry in "${ENTRIES[@]}" "$FRONTEND"; do
    IFS='|' read -r name dir port <<<"$entry"
    # printf 格式化输出：%-9s 左对齐占 9 个字符，%s 原样，\n 换行
    if listening "$port"; then printf "  up    %-9s :%s\n" "$name" "$port"
    else printf "  down  %-9s :%s\n" "$name" "$port"; fi
  done
}

logs() {
  local name=${1:-}
  if [ -z "$name" ]; then                        # 没写服务名 → monolith 模式看 monolith，否则看 gateway
    if [ "$(running_mode)" = mono ]; then name=monolith; else name=gateway; fi
  fi
  local f="$RUN/$name.log"
  [ -f "$f" ] || { echo "No log $f"; exit 1; }   # { ...; } 把几条命令组合成一条
  tail -f "$f"                                   # -f：持续跟踪文件新增的内容，Ctrl+C 退出
}

# 入口：按第一个参数分派到对应函数。case 的每个分支以 ;; 结束，*) 匹配其他所有情况
case "${1:-}" in
  start) start "${2:-micro}" ;;
  stop) stop ;;
  restart) stop; sleep 2; start "${2:-micro}" ;;
  status) status ;;
  logs) logs "${2:-}" ;;
  # 参数不对 → 打印文件开头的用法说明：从第 2 行一直到第一个空行（sed -n 只打印指定的行）
  *) sed -n '2,/^$/p' "$0"; exit 1 ;;
esac
