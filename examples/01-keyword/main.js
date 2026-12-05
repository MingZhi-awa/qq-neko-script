// 关键词回复：只在群里生效，带 3 秒冷却，规则存在 data.json 里

var COOLDOWN_MS = 3000;
var lastHit = {};

var rules = [
  { key: "早安", reply: "早安喵~" },
  { key: "晚安", reply: "早点睡，别熬夜了喵" }
];

function onLoad() {
  var saved = storage.getString("rules", "");
  if (saved.length > 0) {
    try {
      rules = JSON.parse(saved);
    } catch (e) {
      log("规则解析失败，用默认规则: " + e);
    }
  }
  log("关键词回复加载 " + rules.length + " 条");
}

function onMsg(msg) {
  if (msg.type !== 2) return;
  if (msg.userUin === myUin) return;

  for (var i = 0; i < rules.length; i++) {
    var rule = rules[i];
    if (msg.msg.indexOf(rule.key) < 0) continue;

    var key = msg.peerUin + ":" + rule.key;
    var now = Date.now();
    if (lastHit[key] && now - lastHit[key] < COOLDOWN_MS) return;
    lastHit[key] = now;

    api.sendMsg(msg.peerUin, rule.reply, 2);
    return;
  }
}
