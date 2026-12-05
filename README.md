# Neko 脚本（qq-neko-script）

QQ / TIM 的**脚本宿主** Xposed 模块。目标是把 QFun 那套脚本用法保留下来，同时把脚本能碰到的接口放宽：事件更多、消息收发更全、群管理更顺手。

- 框架：LSPosed（Android 8.1+），作用域 `com.tencent.mobileqq` / `com.tencent.tim`
- 引擎：Rhino（ES6），脚本语言是 JavaScript
- 找类：DexKit 运行时扫 dex，找不到就降级 + 探针报告

## 目录结构

运行期目录按下面顺序挑第一个**写得进去**的（身份是 QQ 进程，取决于 QQ 有没有「所有文件访问」）：

1. `/sdcard/NekoScript/`
2. `/sdcard/Android/data/<包名>/files/NekoScript/`（不用任何权限，基本一定有）
3. `/data/data/<包名>/app_neko/NekoScript/`（私有目录，只能 root / adb 看）
4. `/data/local/tmp/NekoScript/`（兜底）

实际用了哪一条，`logs/neko.log` 第一行会写 `root=...`。

```
NekoScript/
├── plugins/
│   └── 我的脚本/
│       ├── plugin.json   元信息（name / version / author）
│       ├── main.js       入口
│       └── data.json     脚本自己的存储（自动生成）
├── logs/neko.log         运行日志，超 512KB 自动轮转
└── probe/probe-*.txt     探针报告
```

## 脚本写法

```js
function onLoad() {
  log("加载完成");
}

function onMsg(msg) {
  // msg.type: 1 好友 / 2 群聊 / 100 陌生人
  if (msg.msg === "ping") {
    api.sendMsg(msg.peerUin, "pong", msg.type);
  }
}
```

脚本里可用的全局对象：

| 名字 | 说明 |
| --- | --- |
| `api` | 主接口对象，见下表 |
| `storage` | `getString/getInt/getBool/put/remove/all`，落在 data.json |
| `http` | `get(url[, headers])` / `post(url, body[, headers])`，失败返回 `!ERR ...` |
| `timer` | `every(ms, "fn")` / `after(ms, "fn")` / `clear(id)` / `clearAll()` |
| `root` | root 通道：`available()` `exec(cmd)` `read` `write` `append` `mkdirs` `exists` `ls` `rm` `copy` `save(path, content)` |
| `log` `toast` `send` `sleep` | 便捷函数 |
| `myUin` `pluginId` `pluginName` `pluginPath` `nekoVersion` | 环境变量 |

### 回调

| 回调 | 触发 |
| --- | --- |
| `onLoad()` / `onUnload()` | 脚本载入 / 卸载 |
| `onMsg(msg)` | 收到消息 |
| `onRecall(msg)` | 有人撤回消息（`msg.recall = true`） |

`msg` 字段：`type` `msgType` `peerUin` `peerUid` `userUin` `userUid` `time` `msgId` `msg` `path` `atList` `data`（原始 MsgRecord）。

### api 接口

已接通的：

| 方法 | 说明 |
| --- | --- |
| `sendMsg(peer, text, chatType)` | 发文本 |
| `sendText(peer, text)` | 发文本（默认群聊） |
| `recallMsg(chatType, peer, msgId)` | 撤回 |
| `log / toast / sleep / version / uin` | 工具 |
| `getBkn(key)` | 本地算 bkn |
| `probe()` | 立刻生成探针报告 |
| `reloadScripts()` | 重载所有脚本 |

预留（现在调用只返回空值并打一条警告，等真机标定后再接）：`sendPic` `sendPtt` `sendFile` `sendVideo` `sendCard` `getHistory` `getGroupList` `getGroupInfo` `getGroupMemberList` `getMemberInfo` `getProhibitList` `shutUp` `shutUpAll` `kickGroup` `setGroupAdmin` `setGroupMemberTitle` `changeMemberName` `clockIn` `getAllFriend` `isFriend` `sendZan` `getUidFromUin` `getUinFromDuid` `getSkey` `getPskey` `getGtk` `getGroupRKey`。

## 探针

QQ 每次大版本都会动内部类名，所以模块带了一个探针：启动后自动把结果写到 `probe/probe-<时间戳>.txt`，内容包括

- 包名 / 系统版本 / 宿主 ClassLoader
- 关键 kernel 类是否存在
- `IKernelMsgListener`、`IGroupService`、`IMsgService` 的实现类清单和每个类的全部方法签名
- DexKit 是否初始化成功

装好后打开一次 QQ，把这个文件发出来，就能把"预留"接口一个个标定成真接口。

## root（可选）

模块本身不强制 root，可用时自动接上：

- 启动时探一次 `su -c id`，可用就把 `/sdcard/NekoScript` 建出来并 `chmod 0777`，让宿主进程和文件管理器都能读写
- 日志/存储直写失败时，兜底改走 root 写，避免脚本目录在不可写位置时整块功能哑掉
- 脚本里可以用 `root.exec("命令")`、`root.save(path, content)` 之类

要注意的两点：

1. `su` 是从 **QQ 进程**发起的，KernelSU 会把授权记在 QQ 头上。要么给 QQ 永久授权（等于把 root 交给 QQ，自己权衡），要么每次弹框。
2. 每次 `root.exec` 都是一次 fork，几十毫秒起步。别在 `onMsg` 里高频调，容易卡消息队列，也容易让行为看起来像脚本机器人。

## 构建

沙盒里没 Android SDK，构建走 GitHub Actions：

- push 或手动触发 `.github/workflows/build.yml`，产出 artifact `qq-neko-script-debug`
- 本地构建需要 JDK 17 + Android SDK 35：`gradle :app:assembleDebug`

## 说明

- 只注入 `com.tencent.mobileqq` / `com.tencent.tim`
- 不碰红包、不群发
- 未标定的接口宁可返回空，也不乱发请求，避免把号搞出风控
