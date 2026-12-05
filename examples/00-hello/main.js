// 最小示例：收到 ping 回 pong，收到 /撤回测试 就撤回自己上一条消息
function onLoad() {
  log("Hello Neko 已加载，版本 " + nekoVersion);
}

function onMsg(msg) {
  if (msg.msg === "ping") {
    api.sendMsg(msg.peerUin, "pong", msg.type);
  }
  if (msg.msg === "我的id") {
    api.sendMsg(msg.peerUin, "msgId = " + msg.msgId, msg.type);
  }
}

function onRecall(msg) {
  log("撤回事件: " + msg.userUin + " 在 " + msg.peerUin + " 撤了 msgId=" + msg.msgId);
}
