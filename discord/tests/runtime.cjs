const assert = require("node:assert/strict");
const vm = require("node:vm");
const fs = require("node:fs");
const path = require("node:path");
let source = fs.readFileSync(
  path.join(__dirname, "../runtime/hide-users.js"),
  "utf8",
);
const modern = process.argv.includes("--357017");
const map = modern ? require("../runtime/modules-357017.json") : {};
if (modern) source = source.replace(new RegExp("\\b(?:" + Object.keys(map).join("|") + ")\\b", "g"), (n) => map[n]);
const flush = () => new Promise((resolve) => setImmediate(resolve));
const properties = new Map();
const key = "nesquik-hide-users-v1.json";
const relation = {
  isBlocked: (id) => id === "b",
  isIgnored: (id) => id === "i",
};
const ui = {
  useState: (v) => [v, () => {}],
  useEffect: () => {},
  useMemo: (f) => f(),
  useSyncExternalStore: (_, snapshot) => snapshot(),
  isValidElement: (n) => !!(n && n.props),
  cloneElement: (node, p) => ({ ...node, props: { ...node.props, ...p } }),
};
function start() {
  const modules = new Map();
  const ctx = vm.createContext({
    __r: (id) => modules.get(id),
    __d(factory, id) {
      const m = { exports: {} };
      factory(null, null, null, null, m);
      modules.set(id, m.exports);
    },
  });
  vm.runInContext(source, ctx);
  function register(id, value) {
    id = map[id] ?? id;
    ctx.__d((a, b, c, d, m) => {
      m.exports = value;
    }, id);
    return modules.get(id);
  }
  register(19, ui);
  register(5248, { default: relation });
  register(1149, {
    default: {
      getConstants: () => ({ DocumentsDirPath: "/local" }),
      fileExists: (p) => properties.has(p),
      readFile: (p) => properties.get(p),
      writeFile: (dir, p, text, enc) => {
        assert.equal(dir, "documents");
        assert.equal(p, key);
        assert.equal(enc, "utf8");
        properties.set("/local/" + p, text);
      },
    },
  });
  const cfg = register(17062, {
    SETTING_RENDERER_CONFIG: { ACCOUNT: {}, BETTERCORD_HUB: { type: "route" } },
  }).SETTING_RENDERER_CONFIG;
  const toggle = (k) => cfg["NESQUIK_HIDE_USERS_" + k];
  return {
    register,
    cfg,
    set: (k, v) => toggle(k).onValueChange(v),
    get: (k) => toggle(k).useValue(),
  };
}
(async () => {
  properties.set(
    "/local/venus-patches.json",
    JSON.stringify({
      hideEverywhere: true,
      hideEverywhereIgnored: true,
      otherValue: "unrelated",
    }),
  );
  const app = start();
  await flush();
  assert(app.cfg.NESQUIK_HIDE_USERS && app.cfg.BETTERCORD_HUB);
  assert.equal(app.get("hideEverywhere"), true);
  assert(!properties.get("/local/" + key).includes("unrelated"));
  const build = app.register(12408, { createList: (x) => x }).createList;
  const input = {
    sections: [{ settings: ["ACCOUNT"] }, { settings: ["BETTERCORD_HUB"] }],
  };
  const merged = build(input);
  assert.equal(input.sections.length, 2);
  assert.equal(merged.sections.length, 3);
  assert.equal(build(merged).sections.length, 3);
  const rows = ["a", "b", "i", "z"];
  const list = app.register(10577, { UsersFastList: (x) => x }).UsersFastList;
  const props = {
    sections: [3, 1],
    getItemProps: (s, r) => ({
      type: "user",
      props: {
        user: { id: s === 1 ? "b" : rows[r] },
        start: false,
        end: false,
      },
    }),
    getSectionProps: () => ({
      type: "section",
      props: { title: "Online — 3" },
    }),
    keyExtractor: (s, r) => s + ":" + r,
  };
  const visible = list(props);
  assert.deepEqual(Array.from(visible.sections), [1]);
  assert.equal(visible.getSectionProps(0).props.title, "Online — 1");
  assert.equal(visible.getItemProps(0, 0).props.end, true);
  assert.equal(props.sections[0], 3);
  const ty = app.register(14577, {
    default: {
      getTypingUsers: () => ({ a: 5, b: 6, i: 7 }),
      isTyping: () => true,
    },
  }).default;
  assert.deepEqual(Object.keys(ty.getTypingUsers()), ["a"]);
  assert.equal(ty.isTyping("channel", "b"), false);
  const ids = app.register(14578, {
    useTypingUserIds: () => rows,
  }).useTypingUserIds;
  assert.deepEqual(Array.from(ids()), ["a", "z"]);
  const row = app.register(10594, { MemberRowItem: (p) => p }).MemberRowItem;
  assert.equal(row({ user: { id: "i" } }), null);
  const rx = app.register(11868, {
    MessageReactionsContent: () => ({
      props: {
        sections: [1],
        renderItem: (id) => ({ props: { user: { id } } }),
      },
    }),
  }).MessageReactionsContent;
  assert.equal(rx().props.renderItem("b"), null);
  assert.equal(rx().props.renderItem("a").props.user.id, "a");
  const stream = app.register(14561, {
    default: (p) => {
      const out = [];
      p.messages.forEach((m) => out.push(m.author.id));
      return out;
    },
  }).default;
  const msgs = rows.map((id) => ({ author: { id } }));
  assert.deepEqual(stream({ messages: msgs }), rows);
  app.set("hideBlocked", true);
  assert.deepEqual(stream({ messages: msgs }), ["a", "z"]);
  app.set("hideEverywhere", false);
  assert.deepEqual(Object.keys(ty.getTypingUsers()), ["a", "b", "i"]);
  assert.deepEqual(stream({ messages: msgs }), ["a", "z"]);
  app.set("hideBlockedIgnored", false);
  assert.deepEqual(stream({ messages: msgs }), ["a", "i", "z"]);
  app.set("hideBlockedReplies", true);
  assert.deepEqual(
    stream({
      messages: [
        { author: { id: "a" }, referencedMessage: { author: { id: "b" } } },
      ],
    }),
    [],
  );
  assert.equal(msgs.length, 4);
  await flush();
  const reloaded = start();
  await flush();
  assert.equal(reloaded.get("hideBlocked"), true);
  assert.equal(reloaded.get("hideEverywhere"), false);
  assert.equal(reloaded.get("hideBlockedIgnored"), false);
  assert.equal(reloaded.get("hideBlockedReplies"), true);
  console.log(
    "PASS: native settings schema, legacy import, persistence across runtime instances, member rows and section compaction, typing store/hooks, reaction details, independently selectable messages, replies, preservation of inputs.",
  );
})().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});
