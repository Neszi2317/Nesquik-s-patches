// Derived from the GPL-3.0 HideUsers 0.4.4 runtime. Module IDs refer to the inspected 355010 bundle.
(function (global) {
  "use strict";
  const installed = Symbol.for("fr.nesquik.discord.hideUsers");
  if (typeof global.__d !== "function" || global.__d[installed]) return;
  let React, relationships, fileModule, SettingsList;
  const settings = {
    hideEverywhere: false,
    hideEverywhereBlocked: true,
    hideEverywhereIgnored: true,
    hideEverywhereMembers: true,
    hideEverywhereTyping: true,
    hideEverywhereReactions: true,
    hideBlocked: false,
    hideBlockedBlocked: true,
    hideBlockedIgnored: true,
    hideBlockedReplies: false,
  };
  const titles = {
    hideEverywhere: [
      "Hide blocked or ignored users",
      "Masquer les utilisateurs bloqués ou ignorés",
    ],
    hideEverywhereBlocked: ["Blocked accounts", "Comptes bloqués"],
    hideEverywhereIgnored: ["Ignored accounts", "Comptes ignorés"],
    hideEverywhereMembers: ["Member lists", "Listes de membres"],
    hideEverywhereTyping: ["Typing indicators", "Indications de saisie"],
    hideEverywhereReactions: ["Reaction details", "Détail des réactions"],
    hideBlocked: [
      "Filter messages independently",
      "Filtrer les messages indépendamment",
    ],
    hideBlockedBlocked: ["Blocked messages", "Messages des comptes bloqués"],
    hideBlockedIgnored: ["Ignored messages", "Messages des comptes ignorés"],
    hideBlockedReplies: [
      "Replies to hidden accounts",
      "Réponses aux comptes masqués",
    ],
  };
  const pageId = "NESQUIK_HIDE_USERS",
    filename = "nesquik-hide-users-v1.json";
  const listeners = new Set(),
    changedWhileLoading = new Set(),
    chatVersions = new WeakMap();
  let revision = 0,
    loading,
    ready = false,
    pendingSave = Promise.resolve(),
    saveError = false;
  function notify() {
    revision++;
    for (const listener of listeners) listener();
  }
  function useRevision() {
    React.useSyncExternalStore(subscribe, snapshot);
  }
  function subscribe(callback) {
    listeners.add(callback);
    return () => listeners.delete(callback);
  }
  function snapshot() {
    return revision;
  }
  function persist() {
    const snapshot = JSON.stringify(settings);
    pendingSave = pendingSave
      .then(() => fileModule.writeFile("documents", filename, snapshot, "utf8"))
      .then(
        () => {
          if (saveError) {
            saveError = false;
            notify();
          }
        },
        () => {
          saveError = true;
          notify();
        },
      );
  }
  function initialize() {
    if (loading || ready) return;
    if (!fileModule) return;
    loading = Promise.resolve()
      .then(async () => {
        const constants =
          typeof fileModule.getConstants === "function"
            ? fileModule.getConstants()
            : fileModule;
        const dir = constants && constants.DocumentsDirPath;
        if (typeof dir !== "string") throw Error("Missing documents directory");
        const path = dir.replace(/\/$/, "") + "/";
        const current = await fileModule.fileExists(path + filename);
        const source = current ? filename : "venus-patches.json";
        const exists = current || (await fileModule.fileExists(path + source));
        if (exists) {
          const values = JSON.parse(
            await fileModule.readFile(path + source, "utf8"),
          );
          for (const key of Object.keys(settings)) {
            if (
              !changedWhileLoading.has(key) &&
              values &&
              typeof values[key] === "boolean"
            )
              settings[key] = values[key];
          }
        }
        ready = true;
        saveError = false;
        if ((!current && exists) || changedWhileLoading.size) persist();
        changedWhileLoading.clear();
        notify();
      })
      .catch(() => {
        loading = null;
        if (!saveError) {
          saveError = true;
          notify();
        }
      });
  }
  function set(key, value) {
    if (
      typeof value !== "boolean" ||
      !Object.prototype.hasOwnProperty.call(settings, key)
    )
      return;
    settings[key] = value;
    if (ready) persist();
    else {
      changedWhileLoading.add(key);
      initialize();
    }
    notify();
  }
  function label(pair) {
    try {
      return pair[
        global.Intl.DateTimeFormat().resolvedOptions().locale.startsWith("fr")
          ? 1
          : 0
      ];
    } catch (_) {
      return pair[0];
    }
  }
  function registry(exports) {
    const original = exports.SETTING_RENDERER_CONFIG;
    if (!original || !original.ACCOUNT || original[pageId]) return exports;
    const rows = Object.assign({}, original);
    const keys = Object.keys(settings);
    const ids = keys.map((key) => pageId + "_" + key);
    const groups = [{ settings: ids.slice(0, 6) }, { settings: ids.slice(6) }];
    function Page() {
      useRevision();
      React.useEffect(initializeOnce, []);
      if (!SettingsList) SettingsList = global.__r(17216).SettingsList;
      return React.createElement(SettingsList, {
        node: { type: "list", sections: groups },
      });
    }
    function initializeOnce() {
      initialize();
    }
    rows[pageId] = {
      type: "route",
      IconComponent: original.ACCOUNT.IconComponent,
      useTitle: () => label(["Hidden accounts", "Comptes masqués"]),
      screen: { route: pageId, getComponent: () => Page },
    };
    keys.forEach((key, i) => {
      rows[ids[i]] = {
        type: "toggle",
        parent: pageId,
        useTitle: () => label(titles[key]),
        useValue: () => {
          useRevision();
          return settings[key];
        },
        useDescription: () => {
          useRevision();
          return saveError
            ? label([
                "Settings could not be saved",
                "Enregistrement des réglages indisponible",
              ])
            : undefined;
        },
        onValueChange: (value) => set(key, value),
      };
    });
    return Object.assign({}, exports, { SETTING_RENDERER_CONFIG: rows });
  }
  function sections(orig, self, args) {
    const cfg = args[0],
      sections = cfg && cfg.sections;
    if (!Array.isArray(sections)) return orig.apply(self, args);
    const index = sections.findIndex(
      (s) => s && Array.isArray(s.settings) && s.settings.includes("ACCOUNT"),
    );
    if (
      index < 0 ||
      sections.some((s) => s && s.settings && s.settings.includes(pageId))
    )
      return orig.apply(self, args);
    const next = sections.slice();
    next.splice(index + 1, 0, { label: "Nesquik", settings: [pageId] });
    const call = Array.from(args);
    call[0] = Object.assign({}, cfg, { sections: next });
    return orig.apply(self, call);
  }
  function hiddenMessage(msg) {
    if (!msg) return false;
    const rel = relationStore(),
      id = (msg.author && msg.author.id) || msg.authorId || msg.author_id;
    return !!(
      (settings.hideBlockedBlocked &&
        (msg.blocked === true ||
          (rel &&
            ((rel.isBlockedForMessage && rel.isBlockedForMessage(msg)) ||
              (id && rel.isBlocked(id)))))) ||
      (settings.hideBlockedIgnored &&
        (msg.ignored === true ||
          (rel &&
            ((rel.isIgnoredForMessage && rel.isIgnoredForMessage(msg)) ||
              (id && rel.isIgnored(id))))))
    );
  }
  function replyTarget(msg) {
    const direct = msg.referencedMessage || msg.referenced_message;
    if (direct) return direct.message || direct;
    const ref = msg.messageReference || msg.message_reference;
    if (!ref) return null;
    const store = global.__r(8744).default;
    const mid = ref.messageId || ref.message_id,
      cid = ref.channelId || ref.channel_id || msg.channel_id;
    const entry =
      mid &&
      cid &&
      store &&
      typeof store.getMessage === "function" &&
      store.getMessage(cid, mid);
    return entry && entry.message;
  }
  function messages(orig, self, args) {
    const p = args[0];
    if (!p || !p.messages || typeof p.messages.forEach !== "function")
      return orig.apply(self, args);
    const manager = p.chatManager;
    let force = false;
    if (manager && typeof manager === "object") {
      force =
        chatVersions.has(manager) && chatVersions.get(manager) !== revision;
      chatVersions.set(manager, revision);
    }
    if (!settings.hideBlocked && !force) return orig.apply(self, args);
    const copy = Object.assign({}, p);
    if (force) copy.forceRender = true;
    if (settings.hideBlocked) {
      const source = p.messages,
        wrapped = Object.create(source);
      wrapped.forEach = function (fn, ctx) {
        return source.forEach(function (msg, index, list) {
          if (
            !hiddenMessage(msg) &&
            !(
              settings.hideBlockedReplies &&
              msg &&
              hiddenMessage(replyTarget(msg))
            )
          )
            fn.call(ctx, msg, index, list);
        });
      };
      copy.messages = wrapped;
    }
    const next = Array.from(args);
    next[0] = copy;
    return orig.apply(self, next);
  }
  function blockedPreview(orig, self, args) {
    useRevision();
    const node = orig.apply(self, args);
    return settings.hideBlocked && settings.hideBlockedBlocked ? null : node;
  }
  function enabled(key) {
    return !!(settings.hideEverywhere && settings[key]);
  }
  function relationStore() {
    if (!relationships && typeof global.__r === "function") {
      try {
        relationships = global.__r(5248).default;
      } catch (_) {}
    }
    return relationships;
  }
  function target(id) {
    if (!settings.hideEverywhere || typeof id !== "string" || !id) return false;
    const rel = relationStore();
    try {
      return !!(
        rel &&
        ((settings.hideEverywhereBlocked &&
          typeof rel.isBlocked === "function" &&
          rel.isBlocked(id)) ||
          (settings.hideEverywhereIgnored &&
            typeof rel.isIgnored === "function" &&
            rel.isIgnored(id)))
      );
    } catch (_) {
      return false;
    }
  }
  function userId(p) {
    if (!p || typeof p !== "object") return null;
    const member = p.member || (p.item && p.item.member);
    const user =
      p.user ||
      (member && member.user) ||
      (p.item && p.item.user) ||
      (p.row && p.row.user) ||
      (p.entry && p.entry.user);
    const id =
      (user && user.id) ||
      p.userId ||
      p.user_id ||
      (member && (member.userId || member.user_id || member.id)) ||
      (p.item && (p.item.userId || p.item.user_id)) ||
      (p.row && (p.row.userId || p.row.user_id)) ||
      (p.entry && (p.entry.userId || p.entry.user_id));
    return typeof id === "string" ? id : null;
  }
  function useChanges() {
    useRevision();
    const [revision, update] = React.useState(0);
    React.useEffect(function () {
      const rel = relationStore();
      if (
        !rel ||
        typeof rel.addChangeListener !== "function" ||
        typeof rel.removeChangeListener !== "function"
      )
        return;
      const changed = function () {
        update(function (n) {
          return n + 1;
        });
      };
      rel.addChangeListener(changed);
      return function () {
        rel.removeChangeListener(changed);
      };
    }, []);
    return revision;
  }
  function member(orig, self, args) {
    useChanges();
    const node = orig.apply(self, args);
    return enabled("hideEverywhereMembers") && target(userId(args[0]))
      ? null
      : node;
  }
  function compactList(p) {
    if (
      !enabled("hideEverywhereMembers") ||
      !p ||
      !Array.isArray(p.sections) ||
      typeof p.getItemProps !== "function" ||
      typeof p.getSectionProps !== "function" ||
      !p.sections.every(function (n) {
        return Number.isSafeInteger(n) && n >= 0;
      })
    )
      return p;
    const maps = [],
      counts = [];
    let changed = false;
    for (let section = 0; section < p.sections.length; section++) {
      const count = p.sections[section],
        removed = [];
      for (let row = 0; row < count; row++) {
        const item = p.getItemProps(section, row);
        if (item && item.type === "user" && target(userId(item.props)))
          removed.push(row);
      }
      const visible = count - removed.length;
      if (removed.length) changed = true;
      if (count > 0 && visible === 0) continue;
      maps.push({ section: section, removed: removed, count: visible });
      counts.push(visible);
    }
    if (!changed) return p;
    function originalRow(map, row) {
      let original = row;
      for (let i = 0; i < map.removed.length && map.removed[i] <= original; i++)
        original++;
      return original;
    }
    const next = Object.assign({}, p, { sections: counts });
    next.getItemProps = function (section, row) {
      const map = maps[section];
      if (!map) return undefined;
      const item = p.getItemProps(map.section, originalRow(map, row));
      if (!item || !item.props || !map.removed.length) return item;
      const props = Object.assign({}, item.props);
      if (typeof props.start === "boolean") props.start = row === 0;
      if (typeof props.end === "boolean") props.end = row === map.count - 1;
      return Object.assign({}, item, { props: props });
    };
    next.getSectionProps = function (section) {
      const map = maps[section];
      if (!map) return undefined;
      const header = p.getSectionProps(map.section);
      if (
        !map.removed.length ||
        !header ||
        header.type !== "section" ||
        !header.props ||
        typeof header.props.title !== "string"
      )
        return header;
      const suffix = " \u2014 " + p.sections[map.section],
        title = header.props.title;
      if (!title.endsWith(suffix)) return header;
      return Object.assign({}, header, {
        props: Object.assign({}, header.props, {
          title: title.slice(0, -suffix.length) + " \u2014 " + map.count,
        }),
      });
    };
    ["getItemSize", "keyExtractor"].forEach(function (key) {
      if (typeof p[key] !== "function") return;
      next[key] = function (section, row) {
        const map = maps[section];
        if (!map) return p[key].apply(this, arguments);
        const args = Array.prototype.slice.call(arguments);
        args[0] = map.section;
        if (Number.isInteger(row) && row >= 0) args[1] = originalRow(map, row);
        return p[key].apply(this, args);
      };
    });
    return next;
  }
  function memberList(orig, self, args) {
    const revision = useChanges(),
      p = args[0];
    const filtered = React.useMemo(
      function () {
        return compactList(p);
      },
      [
        p,
        revision,
        settings.hideEverywhere,
        settings.hideEverywhereMembers,
        settings.hideEverywhereBlocked,
        settings.hideEverywhereIgnored,
      ],
    );
    const next = Array.prototype.slice.call(args);
    next[0] = filtered;
    return orig.apply(self, next);
  }
  function typingUsers(orig, self, args) {
    const users = orig.apply(self, args);
    if (
      !enabled("hideEverywhereTyping") ||
      !users ||
      typeof users !== "object" ||
      Array.isArray(users)
    )
      return users;
    let copy;
    Object.keys(users).forEach(function (id) {
      if (target(id)) {
        if (!copy) copy = Object.assign({}, users);
        delete copy[id];
      }
    });
    return copy || users;
  }
  function isTyping(orig, self, args) {
    const result = orig.apply(self, args);
    return enabled("hideEverywhereTyping") && target(args[1]) ? false : result;
  }
  function typingIds(orig, self, args) {
    useChanges();
    const ids = orig.apply(self, args);
    if (!enabled("hideEverywhereTyping") || !Array.isArray(ids)) return ids;
    const visible = ids.filter(function (id) {
      return !target(id);
    });
    return visible.length === ids.length ? ids : visible;
  }
  function reactionId(node, depth) {
    if (!node || depth > 12) return null;
    if (Array.isArray(node)) {
      for (const child of node) {
        const id = reactionId(child, depth + 1);
        if (id) return id;
      }
      return null;
    }
    const p = node.props;
    return !p
      ? null
      : p.user && typeof p.user.id === "string"
        ? p.user.id
        : reactionId(p.children, depth + 1);
  }
  function reactionTree(node, depth) {
    if (!node || depth > 12) return node;
    if (Array.isArray(node))
      return node.map(function (child) {
        return reactionTree(child, depth + 1);
      });
    if (!React.isValidElement(node)) return node;
    const p = node.props,
      changes = {};
    let changed = false;
    if (typeof p.renderItem === "function" && Array.isArray(p.sections)) {
      const render = p.renderItem;
      changes.renderItem = function () {
        const row = render.apply(this, arguments);
        return enabled("hideEverywhereReactions") && target(reactionId(row, 0))
          ? null
          : row;
      };
      changed = true;
    }
    if (p.children) {
      const children = reactionTree(p.children, depth + 1);
      if (children !== p.children) {
        changes.children = children;
        changed = true;
      }
    }
    return changed ? React.cloneElement(node, changes) : node;
  }
  function reactions(orig, self, args) {
    useChanges();
    const node = orig.apply(self, args);
    return enabled("hideEverywhereReactions") ? reactionTree(node, 0) : node;
  }
  function wrapComponent(orig, operation) {
    if (typeof orig === "function") {
      if (orig.prototype && orig.prototype.isReactComponent) return orig;
      function wrapped() {
        return operation(orig, this, arguments);
      }
      Object.assign(wrapped, orig);
      return wrapped;
    }
    if (orig && typeof orig === "object") {
      if (orig.type)
        return Object.assign({}, orig, {
          type: wrapComponent(orig.type, operation),
        });
      if (typeof orig.render === "function")
        return Object.assign({}, orig, {
          render: wrapComponent(orig.render, operation),
        });
    }
    return orig;
  }
  function hook(object, key, operation, component) {
    if (!object) return object;
    const old = object[key];
    if (!old) return object;
    const value = component
      ? wrapComponent(old, operation)
      : typeof old === "function"
        ? function () {
            return operation(old, this, arguments);
          }
        : old;
    if (value === old) return object;
    const d = Object.getOwnPropertyDescriptor(object, key);
    if (!d || d.configurable) {
      Object.defineProperty(object, key, {
        value: value,
        writable: true,
        configurable: true,
        enumerable: !d || d.enumerable,
      });
      return object;
    }
    if (d.writable) {
      object[key] = value;
      return object;
    }
    const copy = Object.create(Object.getPrototypeOf(object));
    Object.getOwnPropertyNames(object).forEach(function (k) {
      if (k !== key)
        Object.defineProperty(
          copy,
          k,
          Object.getOwnPropertyDescriptor(object, k),
        );
    });
    Object.defineProperty(copy, key, {
      value: value,
      writable: true,
      configurable: true,
      enumerable: d.enumerable,
    });
    return copy;
  }
  const targets = {
    1149: true,
    17062: true,
    12408: true,
    17216: true,
    14561: true,
    9156: true,
    19773: true,
    19: true,
    5248: true,
    10577: true,
    10581: true,
    10594: true,
    14577: true,
    14578: true,
    11868: true,
  };
  function activate(id, module) {
    let e = module.exports;
    if (id === 19) {
      React = e;
      return;
    }
    if (id === 5248) {
      relationships = e.default;
      return;
    }
    if (id === 10577) e = hook(e, "UsersFastList", memberList, true);
    if (id === 10581) e = hook(e, "default", member, true);
    if (id === 10594) e = hook(e, "MemberRowItem", member, true);
    if (id === 14577) {
      let store = e.default;
      store = hook(store, "getTypingUsers", typingUsers, false);
      store = hook(store, "isTyping", isTyping, false);
      if (store !== e.default) e = Object.assign({}, e, { default: store });
    }
    if (id === 14578) e = hook(e, "useTypingUserIds", typingIds, false);
    if (id === 11868) e = hook(e, "MessageReactionsContent", reactions, true);
    if (id === 1149) {
      fileModule = e.default;
      initialize();
    }
    if (id === 17216) SettingsList = e.SettingsList;
    if (id === 17062) e = registry(e);
    if (id === 12408) e = hook(e, "createList", sections, false);
    if (id === 14561) e = hook(e, "default", messages, false);
    if (id === 9156 || id === 19773)
      e = hook(e, "default", blockedPreview, true);
    module.exports = e;
  }
  function decorate(define) {
    if (typeof define !== "function") return define;
    return function (factory, id) {
      if (!targets[id]) return define.apply(this, arguments);
      const args = Array.prototype.slice.call(arguments);
      args[0] = function () {
        const result = factory.apply(this, arguments);
        const module = arguments[4];
        if (module && module.exports) activate(id, module);
        return result;
      };
      return define.apply(this, args);
    };
  }
  const decorated = decorate(global.__d);
  Object.defineProperty(decorated, installed, { value: true });
  global.__d = decorated;
})(globalThis);
