(function () {
  'use strict';

  /*
   * 数据来源顺序：先请求后端 API，失败或超时则回退到构建期注入的 window.AGRI_DATA 快照。
   * 因此同一份前端既能与后端同机部署，也能单独发布到 GitHub Pages。
   */
  var CONFIG = window.AGRI_CONFIG || {};
  var API_BASE = String(CONFIG.apiBase || '').replace(/\/+$/, '');
  var API_TIMEOUT = Number(CONFIG.apiTimeoutMs) > 0 ? Number(CONFIG.apiTimeoutMs) : 2500;

  var SITE = {};
  var SOURCES = [];
  var CROPS = [];
  var CONTENT = [];
  var CONFIG_KEYS = ['theme', 'density', 'onlyWithContent', 'showUnverified'];
  var STORE_KEY = 'agri4people.settings';
  var DEFAULTS = { theme: 'light', density: 'comfortable', onlyWithContent: false, showUnverified: true };

  var state = {
    view: 'sources',
    category: 'all',
    contentKind: 'all',
    query: '',
    config: null
  };

  function normalize(data) {
    var d = data && typeof data === 'object' ? data : {};
    return {
      site: d.site && typeof d.site === 'object' ? d.site : {},
      sources: Array.isArray(d.sources) ? d.sources : [],
      crops: Array.isArray(d.crops) ? d.crops : [],
      content: Array.isArray(d.content) ? d.content : []
    };
  }

  function applyData(data) {
    var normalized = normalize(data);
    SITE = normalized.site;
    SOURCES = normalized.sources;
    CROPS = normalized.crops;
    CONTENT = normalized.content;
  }

  function hasData() {
    return Boolean(SOURCES.length || CROPS.length || CONTENT.length || SITE.title);
  }

  function loadConfig() {
    var merged = {}, i, key;
    var defaults = Object.assign({}, DEFAULTS, SITE.defaults || {});
    for (i = 0; i < CONFIG_KEYS.length; i++) {
      key = CONFIG_KEYS[i];
      merged[key] = defaults[key];
    }
    try {
      var saved = JSON.parse(window.localStorage.getItem(STORE_KEY) || '{}');
      for (i = 0; i < CONFIG_KEYS.length; i++) {
        key = CONFIG_KEYS[i];
        if (Object.prototype.hasOwnProperty.call(saved, key)) merged[key] = saved[key];
      }
    } catch (e) { /* 存储不可用时仅当前会话生效 */ }
    return merged;
  }

  function saveConfig() {
    try { window.localStorage.setItem(STORE_KEY, JSON.stringify(state.config)); } catch (e) { /* 忽略 */ }
  }

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function categoryLabel(id) {
    var found = (SITE.categories || []).filter(function (c) { return c.id === id; })[0];
    return found ? found.label : id;
  }

  function sourceName(id) {
    var found = SOURCES.filter(function (s) { return s.id === id; })[0];
    return found ? found.name : (id || '未关联来源');
  }

  function queryMatch(parts) {
    var q = state.query.trim().toLowerCase();
    if (!q) return true;
    return parts.join(' ').toLowerCase().indexOf(q) !== -1;
  }

  function sourcesWithBody() {
    var ids = {};
    CONTENT.forEach(function (c) {
      if (c.body && c.body.trim() && c.sourceId) ids[c.sourceId] = true;
    });
    return ids;
  }

  function applyConfig() {
    document.documentElement.setAttribute('data-theme', state.config.theme);
    document.body.setAttribute('data-density', state.config.density);
    document.getElementById('setTheme').value = state.config.theme;
    document.getElementById('setDensity').value = state.config.density;
    document.getElementById('setOnlyWithContent').checked = state.config.onlyWithContent;
    document.getElementById('setShowUnverified').checked = state.config.showUnverified;
  }

  function filteredSources() {
    var withBody = sourcesWithBody();
    return SOURCES.filter(function (s) {
      if (state.category !== 'all' && s.category !== state.category) return false;
      if (state.config.onlyWithContent && !withBody[s.id]) return false;
      if (!state.config.showUnverified && s.reuse === 'unknown') return false;
      return queryMatch([s.name, s.org, s.summary, s.license, s.note, categoryLabel(s.category)]);
    });
  }

  function filteredContent() {
    return CONTENT.filter(function (c) {
      if (state.contentKind !== 'all' && c.kind !== state.contentKind) return false;
      return queryMatch([c.title, c.kind, c.body, c.attribution, sourceName(c.sourceId), (c.tags || []).join(' ')]);
    });
  }

  function filteredCrops() {
    return CROPS.filter(function (crop) {
      return queryMatch([crop.name, (crop.aliases || []).join(' '),
        Object.keys(crop.fields || {}).map(function (k) { return crop.fields[k]; }).join(' ')]);
    });
  }

  function renderStats(sources, contents) {
    var withBody = CONTENT.filter(function (c) { return c.body && c.body.trim(); }).length;
    document.getElementById('stats').innerHTML =
      '共 <b>' + SOURCES.length + '</b> 个来源 · 当前显示 <b>' + sources.length + '</b> · ' +
      '内容 <b>' + CONTENT.length + '</b> 条（含正文 <b>' + withBody + '</b>）· 作物 <b>' + CROPS.length + '</b> 个';
    document.getElementById('contentStats').innerHTML =
      '共 <b>' + CONTENT.length + '</b> 条内容 · 当前显示 <b>' + contents.length + '</b> · 含正文 <b>' + withBody + '</b> 条';
  }

  function renderCategoryFilters() {
    var html = '<button class="chip' + (state.category === 'all' ? ' is-active' : '') +
      '" type="button" data-category="all">全部分类</button>';
    (SITE.categories || []).forEach(function (c) {
      html += '<button class="chip' + (state.category === c.id ? ' is-active' : '') +
        '" type="button" data-category="' + esc(c.id) + '" title="' + esc(c.desc) + '">' + esc(c.label) + '</button>';
    });
    document.getElementById('categoryFilters').innerHTML = html;
  }

  function renderContentFilters() {
    var kinds = {};
    CONTENT.forEach(function (c) { if (c.kind) kinds[c.kind] = true; });
    (SITE.contentKinds || []).forEach(function (k) { kinds[k] = kinds[k] || false; });
    var html = '<button class="chip' + (state.contentKind === 'all' ? ' is-active' : '') +
      '" type="button" data-kind="all">全部类型</button>';
    Object.keys(kinds).sort().forEach(function (kind) {
      html += '<button class="chip' + (state.contentKind === kind ? ' is-active' : '') +
        '" type="button" data-kind="' + esc(kind) + '">' + esc(kind) + '</button>';
    });
    document.getElementById('contentFilters').innerHTML = html;
  }

  function sourceCard(s) {
    var html = '<article class="card">';
    html += '<div class="card-top"><div><h3>' + esc(s.name) + '</h3><p class="org">' + esc(s.org) + '</p></div></div>';
    html += '<div class="badges">' +
      '<span class="badge b-state">' + esc(categoryLabel(s.category)) + '</span>' +
      '<span class="badge b-state">' + esc(s.availability === 'archived' ? '已归档 / 停服' : s.availability === 'online' ? '服务在线' : '状态待核实') + '</span>' +
      '</div>';
    html += '<p class="summary">' + esc(s.summary) + '</p>';
    html += '<p class="card-note">许可备注：' + esc(s.license) + '。' + esc(s.note) + '</p>';
    html += '<div class="card-foot"><span class="checked">核对 ' + esc(s.checked) + '</span><div>';
    if (s.licenseUrl) html += '<a class="link-btn" href="' + esc(s.licenseUrl) + '" target="_blank" rel="noopener noreferrer">条款页</a> ';
    html += '<a class="link-btn" href="' + esc(s.url) + '" target="_blank" rel="noopener noreferrer">访问站点</a>';
    html += '</div></div></article>';
    return html;
  }

  function contentCard(c) {
    var hasBody = c.body && c.body.trim();
    var html = '<article class="card content-card">';
    html += '<div class="card-top"><div><h3>' + esc(c.title) + '</h3>' +
      '<p class="org">' + esc(c.kind) + ' · 来源：' + esc(sourceName(c.sourceId)) + '</p></div>' +
      '<span class="badge b-state">' + (hasBody ? '已收录正文' : '待导入正文') + '</span></div>';
    html += '<div class="badges"><span class="badge b-state">' + esc(c.origin === 'self' ? '本站整理' : '来源内容') + '</span>' +
      '<span class="badge b-state">' + esc(c.updated) + '</span></div>';
    if (hasBody) {
      html += '<div class="content-body">' + esc(c.body) + '</div>';
      html += '<button class="link-btn toggle-body" type="button">展开 / 收起</button>';
    } else {
      html += '<p class="card-note">正文尚未导入。可在管理后台新建或编辑该条目。</p>';
    }
    if (c.attribution) html += '<p class="card-note">署名：' + esc(c.attribution) + '</p>';
    if (c.tags && c.tags.length) html += '<p class="crop-links">标签：' + esc(c.tags.join('、')) + '</p>';
    html += '</article>';
    return html;
  }

  function renderSources() {
    var list = filteredSources();
    document.getElementById('sourceGrid').innerHTML = list.map(sourceCard).join('');
    var empty = document.getElementById('emptyState');
    empty.hidden = list.length !== 0;
    if (!SOURCES.length) {
      empty.textContent = '暂无来源数据。';
      empty.hidden = false;
    }
  }

  function renderContent() {
    var list = filteredContent();
    document.getElementById('contentGrid').innerHTML = list.map(contentCard).join('');
    document.getElementById('contentEmpty').hidden = list.length !== 0;
  }

  function renderCrops() {
    var fields = SITE.cropFields || [];
    var html = filteredCrops().map(function (crop) {
      var rows = fields.map(function (f) {
        var value = crop.fields[f.key];
        var evidence = (crop.evidence || {})[f.key];
        return '<div class="crop-field"><span>' + esc(f.label) + '</span><span>' +
          (value ? esc(value) : '待补充') + '</span></div>' +
          (evidence ? '<div class="crop-evidence">依据：' + esc(evidence) + '</div>' : '');
      }).join('');
      return '<article class="card crop-card">' +
        '<div class="card-top"><div><h3>' + esc(crop.name) + '</h3>' +
        '<p class="org">' + (crop.aliases && crop.aliases.length ? '又称：' + esc(crop.aliases.join('、')) : '作物条目') + '</p></div>' +
        '<span class="badge b-state">' + esc(crop.status === 'draft' ? '草稿' : crop.status) + '</span></div>' +
        '<div class="field-list">' + rows + '</div></article>';
    }).join('');
    document.getElementById('cropGrid').innerHTML = html;
  }

  function renderAll() {
    renderCategoryFilters();
    renderContentFilters();
    renderSources();
    renderContent();
    renderCrops();
    renderStats(filteredSources(), filteredContent());
  }

  function setView(view) {
    state.view = view;
    ['sources', 'content', 'crops', 'about'].forEach(function (v) {
      document.getElementById('view-' + v).hidden = (v !== view);
    });
    Array.prototype.forEach.call(document.querySelectorAll('.tab'), function (tab) {
      var active = tab.getAttribute('data-view') === view;
      tab.classList.toggle('is-active', active);
      tab.setAttribute('aria-selected', active ? 'true' : 'false');
    });
  }

  function bind() {
    var title = SITE.title || '农业为了人民';
    document.getElementById('siteTitle').textContent = title;
    document.getElementById('siteSubtitle').textContent = SITE.subtitle || '';
    document.getElementById('footerTitle').textContent = title + ' · 分类索引与内容库';
    document.title = title;

    document.getElementById('categoryFilters').addEventListener('click', function (e) {
      var chip = e.target.closest('[data-category]');
      if (!chip) return;
      state.category = chip.getAttribute('data-category');
      renderCategoryFilters(); renderSources(); renderStats(filteredSources(), filteredContent());
    });

    document.getElementById('contentFilters').addEventListener('click', function (e) {
      var chip = e.target.closest('[data-kind]');
      if (!chip) return;
      state.contentKind = chip.getAttribute('data-kind');
      renderContentFilters(); renderContent(); renderStats(filteredSources(), filteredContent());
    });

    document.getElementById('contentGrid').addEventListener('click', function (e) {
      var btn = e.target.closest('.toggle-body');
      if (!btn) return;
      var body = btn.previousElementSibling;
      if (body && body.classList.contains('content-body')) body.classList.toggle('is-expanded');
    });

    document.getElementById('searchInput').addEventListener('input', function (e) {
      state.query = e.target.value;
      renderSources(); renderContent(); renderCrops();
      renderStats(filteredSources(), filteredContent());
    });

    document.querySelector('.tabs').addEventListener('click', function (e) {
      var tab = e.target.closest('[data-view]');
      if (tab) setView(tab.getAttribute('data-view'));
    });

    var panel = document.getElementById('settingsPanel');
    document.getElementById('settingsToggle').addEventListener('click', function () { panel.hidden = !panel.hidden; });
    document.getElementById('settingsClose').addEventListener('click', function () { panel.hidden = true; });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') panel.hidden = true; });

    document.getElementById('setTheme').addEventListener('change', function (e) {
      state.config.theme = e.target.value; saveConfig(); applyConfig();
    });
    document.getElementById('setDensity').addEventListener('change', function (e) {
      state.config.density = e.target.value; saveConfig(); applyConfig();
    });
    document.getElementById('setOnlyWithContent').addEventListener('change', function (e) {
      state.config.onlyWithContent = e.target.checked; saveConfig(); renderSources(); renderStats(filteredSources(), filteredContent());
    });
    document.getElementById('setShowUnverified').addEventListener('change', function (e) {
      state.config.showUnverified = e.target.checked; saveConfig(); renderSources(); renderStats(filteredSources(), filteredContent());
    });
    document.getElementById('setReset').addEventListener('click', function () {
      state.config = loadConfig();
      var defaults = Object.assign({}, DEFAULTS, SITE.defaults || {});
      CONFIG_KEYS.forEach(function (k) { state.config[k] = defaults[k]; });
      saveConfig(); applyConfig(); renderAll();
    });
  }

  function setNote(text) {
    var note = document.getElementById('dataSourceNote');
    if (note) note.textContent = text;
    var about = document.getElementById('aboutDataSource');
    if (about) about.textContent = text;
  }

  function hideLoading() {
    var loading = document.getElementById('loadingState');
    if (loading) loading.hidden = true;
  }

  function showLoadError() {
    var loading = document.getElementById('loadingState');
    if (loading) {
      loading.hidden = false;
      loading.textContent = '数据加载失败：无法访问后端 API（' + (API_BASE || '同源') +
        '/api/data），也没有可用的静态快照。请确认后端已启动，或运行 npm run build 生成 dist/。';
    }
    setNote('数据来源：加载失败');
  }

  async function fetchApiData() {
    var controller = typeof AbortController === 'function' ? new AbortController() : null;
    var timer = null;
    if (controller) timer = window.setTimeout(function () { controller.abort(); }, API_TIMEOUT);
    try {
      var options = { headers: { Accept: 'application/json' }, credentials: 'omit' };
      if (controller) options.signal = controller.signal;
      var res = await fetch(API_BASE + '/api/data', options);
      if (!res.ok) throw new Error('HTTP ' + res.status);
      var type = res.headers.get('content-type') || '';
      if (type.indexOf('json') < 0) throw new Error('响应不是 JSON');
      return await res.json();
    } finally {
      if (timer) window.clearTimeout(timer);
    }
  }

  async function boot() {
    var origin = 'none';
    try {
      var remote = await fetchApiData();
      if (remote) { applyData(remote); origin = 'api'; }
    } catch (e) { /* 请求失败：回退到静态快照 */ }

    if (origin === 'none' && window.AGRI_DATA) {
      applyData(window.AGRI_DATA);
      origin = 'snapshot';
    }

    hideLoading();

    if (origin === 'none' || !hasData()) {
      applyData({});
      state.config = loadConfig();
      bind();
      applyConfig();
      renderAll();
      setView('sources');
      showLoadError();
      return;
    }

    state.config = loadConfig();
    bind();
    applyConfig();
    renderAll();
    setView('sources');
    setNote(origin === 'api' ? '数据来源：后端 API' : '数据来源：静态快照');
  }

  boot();
}());
