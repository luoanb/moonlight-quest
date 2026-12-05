# tests/input-probe 操作手册

本目录是 Moonlight 输入链路的**本机验证工具**，不属于产品运行时代码，不进入 APK。  
目的是用脚本化输入驱动 Sunshine，核对鼠标、滚轮、键盘、触摸与笔的端到端行为。

## 1. 前置条件

- Linux 桌面，X11 或 XWayland；Wayland 下部分事件可能不可见。
- 已安装 Sunshine，并能以 systemd 用户服务方式启动。
- `gcc`、`python3`、`openssl`、`xdotool`。
- 仓库子模块 `app/src/main/jni/moonlight-core/moonlight-common-c` 已初始化。

下文变量：

```bash
REPO=/path/to/moonlight-quest
D=/tmp/mq-lab-test
STATE="$HOME/.config/sunshine/sunshine_state.json"
SERVICE=app-dev.lizardbyte.app.Sunshine.service
CERT="$D/client.crt"
KEY="$D/client.key"
```

## 2. 构建

```bash
cd "$REPO"
SRC=app/src/main/jni/moonlight-core/moonlight-common-c
gcc -O2 -DNDEBUG -DHAS_SOCKLEN_T -DENET_BUILDING_LIB \
  -I$SRC/src -I$SRC/enet/include -I$SRC/nanors -I$SRC/nanors/deps -I$SRC/nanors/deps/obl \
  tests/input-probe/main.c $SRC/src/*.c $SRC/nanors/rs.c $SRC/nanors/deps/obl/*.c $SRC/enet/*.c \
  -lssl -lcrypto -lpthread -lm -o /tmp/mq-input-probe

gcc -O2 tests/input-probe/xi_observer.c -lXi -lX11 -o /tmp/xi_observer
gcc -O2 tests/input-probe/state_poller.c -lXi -lX11 -o /tmp/state_poller
```

## 3. 生成测试证书

```bash
mkdir -p "$D"
openssl req -x509 -newkey rsa:2048 -nodes -days 1 \
  -subj "/CN=mq-packet-test" \
  -keyout "$KEY" -out "$CERT"
```

## 4. 备份并加入 Sunshine 受信列表

> 只在测试机执行。必须先备份，结束时恢复。以下脚本会修改 `$STATE` 并重启服务。

```bash
cp -f "$STATE" "$D/state.backup.json"

systemctl --user stop "$SERVICE"

python3 - "$CERT" "$STATE" <<'PY'
import json, sys, uuid
cert_path, state_path = sys.argv[1], sys.argv[2]
state = json.load(open(state_path))
cert = open(cert_path).read().strip()
devices = state['root'].setdefault('named_devices', [])
if not any(x.get('cert', '').strip() == cert for x in devices):
    devices.append({
        'name': 'mq-packet-test',
        'cert': cert,
        'uuid': str(uuid.uuid4()).upper(),
        'enabled': 'true',
    })
json.dump(state, open(state_path, 'w'), indent=4)
print('devices', len(devices))
PY

systemctl --user start "$SERVICE"
sleep 3
```

验证证书可用：

```bash
python3 "$REPO/tests/input-probe/sunshine_client.py" \
  --cert "$CERT" --key "$KEY" applist
```

## 5. 启动会话并运行探针

先从 `applist` 输出取应用 ID（Desktop 通常是一个长整数）：

```bash
python3 "$REPO/tests/input-probe/sunshine_client.py" \
  --cert "$CERT" --key "$KEY" launch --appid <APP_ID> \
  > "$D/launch.log"

RIKEY=$(grep '^RIKEY=' "$D/launch.log" | cut -d= -f2)
RIKEYID=$(grep '^RIKEYID=' "$D/launch.log" | cut -d= -f2)
SESSION=$(grep '^SESSION=' "$D/launch.log" | cut -d= -f2-)
```

并行启动观测器：

```bash
/tmp/xi_observer 20 > "$D/raw.log" 2>&1 &
/tmp/state_poller 20 > "$D/state.log" 2>&1 &
```

运行探针：

```bash
timeout 40 /tmp/mq-input-probe \
  --server 127.0.0.1 --rtsp "$SESSION" \
  --rikey "$RIKEY" --rikeyid "$RIKEYID" \
  --step-delay-ms 600
```

> 探针会发送 `A` 与 `Shift+A`。运行前把焦点放到一次性窗口（如 `xev`），否则字符会进入当前编辑器。

## 6. 结束与回滚

```bash
python3 "$REPO/tests/input-probe/sunshine_client.py" \
  --cert "$CERT" --key "$KEY" cancel

pkill -x xi_observer 2>/dev/null
pkill -x state_poller 2>/dev/null
pkill -x xev 2>/dev/null

systemctl --user stop "$SERVICE"
cp -f "$D/state.backup.json" "$STATE"
systemctl --user start "$SERVICE"
sleep 3

rm -f "$CERT" "$KEY"
```

恢复后确认配对设备数量与执行前一致。

## 7. 判读

- `xi_observer` 输出 `RawMotion` / `RawButton*` / `RawKey*`，用 epoch 时间戳与探针步骤对齐。
- `state_poller` 输出全局 `Key*`、`Button*`、`Motion`；可补充焦点无关的按键与按钮状态。
- 只有在宿主侧出现对应事件，才能判定该交互“通过”。
- 未观测到只能说明“当前采集方式未看到”，不能单独证明报文未到达；需要换观测方式或对照客户端复核。
- 触摸/笔若无法呈现，标记“未验证”，不得标记通过。

## 8. 已知限制

- Wayland 下 `xev` 焦点可能被其它窗口抢占，键盘/按钮事件可能不可见。
- 原生 Wayland 客户端未交给 XWayland 的事件，XI2 raw 观测不到。
- `state_poller` 约 5ms 采样，瞬时滚轮点击可能体现不出持续按钮状态。
- 本环境 `curl` 可能无法读取客户端私钥（权限限制），控制面请用 `sunshine_client.py`。
- 本手册不覆盖 Gamepad 报文；Gamepad 不在当前验证范围。

## 附录：参考编排

以下片段等价于手工步骤，按需改用；执行前确认 `APP_ID` 与证书路径。

```bash
#!/bin/bash
set -u
D=/tmp/mq-lab-test
REPO=/path/to/moonlight-quest
CERT=$D/client.crt
KEY=$D/client.key

python3 "$REPO/tests/input-probe/sunshine_client.py" \
  --cert "$CERT" --key "$KEY" launch --appid <APP_ID> > "$D/launch.log"

RIKEY=$(grep '^RIKEY=' "$D/launch.log" | cut -d= -f2)
RIKEYID=$(grep '^RIKEYID=' "$D/launch.log" | cut -d= -f2)
SESSION=$(grep '^SESSION=' "$D/launch.log" | cut -d= -f2-)

/tmp/xi_observer 20 > "$D/raw.log" 2>&1 &
/tmp/state_poller 20 > "$D/state.log" 2>&1 &

timeout 40 /tmp/mq-input-probe \
  --server 127.0.0.1 --rtsp "$SESSION" \
  --rikey "$RIKEY" --rikeyid "$RIKEYID" --step-delay-ms 600

python3 "$REPO/tests/input-probe/sunshine_client.py" \
  --cert "$CERT" --key "$KEY" cancel
```
