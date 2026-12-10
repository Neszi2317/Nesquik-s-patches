print("RN_INITIALIZED");
// RN initialized above from the real bundle. Install controlled module
// fixtures into Metro's existing registration chain for reproducible UI inputs.
const react = metro(19);
if (typeof react.useSyncExternalStore !== "function")
  throw Error("Real React hook missing");
const hooks =
  react.__CLIENT_INTERNALS_DO_NOT_USE_OR_WARN_USERS_THEY_CANNOT_UPGRADE;
g.__c();
function fixture(id, value) {
  g.__d(
    function (a, b, c, d, m) {
      m.exports = value;
    },
    id,
    [],
  );
  return metro(id);
}
fixture(5248, {
  default: { isBlocked: (id) => id === "b", isIgnored: (id) => id === "i" },
});
const reg = fixture(17062, {
  SETTING_RENDERER_CONFIG: { ACCOUNT: {} },
}).SETTING_RENDERER_CONFIG;
const route = reg.NESQUIK_HIDE_USERS;
print("HIDE_USERS_ROUTE", !!route);
print("BETTERCORD_ROUTE", !!reg.BETTERCORD_HUB);
if (route) {
  const toggle = reg.NESQUIK_HIDE_USERS_hideBlocked;
  toggle.onValueChange(true);
  const stream = fixture(14561, {
    default: function (p) {
      const ids = [];
      p.messages.forEach((m) => ids.push(m.author.id));
      return ids;
    },
  }).default;
  const rows = ["a", "b", "i"].map((id) => ({ author: { id: id } }));
  const filtered = stream({ messages: rows });
  if (filtered.join(",") !== "a" || rows.length !== 3)
    throw Error("Message filtering mismatch");
  print("HBC_FILTER_PASS");
  reg.NESQUIK_HIDE_USERS_hideEverywhere.onValueChange(true);
  const typing = fixture(14577, {
    default: {
      getTypingUsers: () => ({ a: 1, b: 2, i: 3 }),
      isTyping: () => true,
    },
  }).default;
  if (
    Object.keys(typing.getTypingUsers()).join(",") !== "a" ||
    typing.isTyping("channel", "b") !== false
  )
    throw Error("Typing filter");
  const previous = hooks.H;
  hooks.H = {
    useSyncExternalStore: (_, snapshot) => snapshot(),
    useEffect: () => {},
    useState: (v) => [v, () => {}],
    useMemo: (make) => make(),
  };
  try {
    fixture(17216, { SettingsList: () => null });
    const page = route.screen.getComponent()();
    const settingsRows = page.props.node.sections.reduce((all, group) => all.concat(group.settings), []);
    if (!react.isValidElement(page) || settingsRows.length !== 10 || settingsRows.some(id =>
      !reg[id] || reg[id].type !== "toggle" || typeof reg[id].useTitle() !== "string" ||
      typeof reg[id].useValue() !== "boolean")) throw Error("Settings page controls");
    print("HBC_SETTINGS_PAGE_PASS");
    const voice = fixture(10594, {
      MemberRowItem: (p) => react.createElement("User", p),
    }).MemberRowItem;
    if (
      voice({ user: { id: "b" } }) !== null ||
      !react.isValidElement(voice({ user: { id: "a" } }))
    )
      throw Error("Member row");
    const Group = fixture(11868, {
      MessageReactionsContent: () =>
        react.createElement("List", {
          sections: [],
          renderItem: (id) => react.createElement("Row", { user: { id: id } }),
        }),
    }).MessageReactionsContent;
    const result = Group().props.renderItem;
    if (result("i") !== null || !react.isValidElement(result("a")))
      throw Error("Reactions");
    const list = fixture(10577, { UsersFastList: (p) => p }).UsersFastList;
    const actual = list({
      sections: [3],
      getItemProps: (group, row) => ({
        type: "user",
        props: { user: rows[row].author },
      }),
      getSectionProps: () => ({ type: "section", props: { title: "Test" } }),
    });
    if (actual.sections.join(",") !== "1") throw Error("Member sections");
  } finally {
    hooks.H = previous;
  }
  print("HBC_TYPING_MEMBERS_REACTIONS_PASS");
}
