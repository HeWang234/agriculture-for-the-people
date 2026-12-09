(function () {
  'use strict';

  /*
   * 管理后台：所有请求都走后端 API，登录状态由 HttpOnly Cookie 会话维持，
   * 前端不保存任何凭据。API 地址来自 config.js 的 apiBase。
   */
  var CONFIG = window.AGRI_CONFIG || {};
  var API_BASE = String(CONFIG.apiBase || '').replace(/\/+$/, '');
  var state = { data: null, editingContentId: null, editingCropId: null, user: null };

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function status(message, kind) {
    var bar = document.getElementById('statusBar');
    bar.textContent = message;
    bar.className = 'status ' + (kind || '');
  }

  async function api(method, path, body) {
    var headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    var res;
    try {
      res = await fetch(API_BASE + path, {
        method: method,
        headers: headers,
        credentials: 'include',
        body: body === undefined ? undefined : JSON.stringify(body)
      });
    } catch (e) {
      throw new Error('无法连接后端 API（' + (API_BASE || '同源') + '）：' + e.message);
    }
    var payload;
    try { payload = await res.json(); } catch (e) { payload = {}; }
    if (res.status === 401 && path !== '/api/auth/login') showLogin();
    if (!res.ok) throw new Error(payload.error || ('请求失败：HTTP ' + res.status));
    return payload;
  }

  function showLogin(message) {
    state.data = null;
    state.user = null;
    document.getElementById('loginPanel').hidden = false;
    document.getElementById('adminBody').hidden = true;
    document.getElementById('adminTabs').hidden = true;
    document.getElementById('authUser').hidden = true;
    document.getElementById('logoutBtn').hidden = true;
    if (message) status(message, 'error');
  }

  function showBody(user) {
    state.user = user;
    document.getElementById('loginPanel').hidden = true;
    document.getElementById('adminBody').hidden = false;
    document.getElementById('adminTabs').hidden = false;
    var label = document.getElementById('authUser');
    label.textContent = '已登录：' + user;
    label.hidden = false;
    document.getElementById('logoutBtn').hidden = false;
  }

  function sourceName(id) {
    var s = (state.data.sources || []).filter(function (item) { return item.id === id; })[0];
    return s ? s.name : (id || '未关联');
  }

  function renderContentList() {
    var html = (state.data.content || []).map(function (c) {
      return '<button class="list-item' + (state.editingContentId === c.id ? ' is-active' : '') +
        '" type="button" data-content-id="' + esc(c.id) + '">' +
        '<strong>' + esc(c.title) + '</strong>' +
        '<span>' + esc(c.kind) + ' · ' + (c.body && c.body.trim() ? '已收录正文' : '待导入正文') + '</span></button>';
    }).join('');
    document.getElementById('contentList').innerHTML = html || '<p class="muted">暂无内容条目。</p>';
  }

  function fillContentForm(item) {
    document.getElementById('fId').value = item.id || '';
    document.getElementById('fId').disabled = Boolean(item.id);
    document.getElementById('fTitle').value = item.title || '';
    document.getElementById('fKind').value = item.kind || '其他';
    document.getElementById('fSource').value = item.sourceId || '';
    document.getElementById('fOrigin').value = item.origin || 'source';
    document.getElementById('fBody').value = item.body || '';
    document.getElementById('fAttribution').value = item.attribution || '';
    document.getElementById('fTags').value = (item.tags || []).join(',');
    document.getElementById('deleteContent').disabled = !item.id;
  }

  function renderSelects() {
    var kinds = (state.data.site.contentKinds || []).slice();
    (state.data.content || []).forEach(function (c) {
      if (c.kind && kinds.indexOf(c.kind) < 0) kinds.push(c.kind);
    });
    document.getElementById('fKind').innerHTML = kinds.map(function (k) {
      return '<option value="' + esc(k) + '">' + esc(k) + '</option>';
    }).join('');
    document.getElementById('fSource').innerHTML =
      '<option value="">未关联</option>' +
      (state.data.sources || []).map(function (s) {
        return '<option value="' + esc(s.id) + '">' + esc(s.name) + '</option>';
      }).join('');
  }

  function renderCropList() {
    document.getElementById('cropList').innerHTML = (state.data.crops || []).map(function (c) {
      var filled = Object.keys(c.fields || {}).filter(function (k) { return c.fields[k]; }).length;
      return '<button class="list-item' + (state.editingCropId === c.id ? ' is-active' : '') +
        '" type="button" data-crop-id="' + esc(c.id) + '">' +
        '<strong>' + esc(c.name) + '</strong><span>已填 ' + filled + ' / ' +
        Object.keys(c.fields || {}).length + ' 个字段</span></button>';
    }).join('');
  }

  function renderCropEditor() {
    var crop = (state.data.crops || []).filter(function (c) { return c.id === state.editingCropId; })[0];
    if (!crop) {
      document.getElementById('cropEditor').innerHTML = '<p class="muted">请选择一个作物。</p>';
      document.getElementById('cropEditorTitle').textContent = '字段编辑';
      return;
    }
    document.getElementById('cropEditorTitle').textContent = crop.name + ' · 字段编辑';
    document.getElementById('cropEditor').innerHTML = (state.data.site.cropFields || []).map(function (f) {
      var value = crop.fields[f.key] || '';
      var evidence = (crop.evidence || {})[f.key] || '';
      return '<div class="field-row" data-field="' + esc(f.key) + '">' +
        '<label class="field"><span>' + esc(f.label) + '</span>' +
        '<input class="field-value" type="text" value="' + esc(value) + '" placeholder="待补充"></label>' +
        '<label class="field"><span>依据 / 出处</span>' +
        '<input class="field-evidence" type="text" value="' + esc(evidence) + '" placeholder="来源与日期"></label>' +
        '<button class="btn save-field" type="button">保存</button></div>';
    }).join('');
  }

  function renderSiteForm() {
    document.getElementById('sTitle').value = state.data.site.title || '';
    document.getElementById('sSubtitle').value = state.data.site.subtitle || '';
  }

  function renderAll() {
    renderSelects();
    renderContentList();
    renderCropList();
    renderCropEditor();
    renderSiteForm();
  }

  async function reload() {
    try {
      state.data = await api('GET', '/api/data');
      renderAll();
      status('已连接后端：来源 ' + state.data.sources.length + ' 条，内容 ' +
        state.data.content.length + ' 条，作物 ' + state.data.crops.length + ' 个。', 'ok');
    } catch (e) {
      status('连接失败：' + e.message, 'error');
    }
  }

  function setAdminView(view) {
    ['content', 'crops', 'site', 'ops'].forEach(function (v) {
      document.getElementById('admin-' + v).hidden = (v !== view);
    });
    Array.prototype.forEach.call(document.querySelectorAll('[data-admin-view]'), function (tab) {
      tab.classList.toggle('is-active', tab.getAttribute('data-admin-view') === view);
    });
  }

  function bind() {
    document.getElementById('loginForm').addEventListener('submit', async function (e) {
      e.preventDefault();
      var username = document.getElementById('loginUser').value.trim();
      var password = document.getElementById('loginPass').value;
      if (!username || !password) { status('请输入用户名与密码。', 'error'); return; }
      try {
        await api('POST', '/api/auth/login', { username: username, password: password });
        document.getElementById('loginPass').value = '';
        showBody(username);
        setAdminView('content');
        await reload();
      } catch (err) {
        status('登录失败：' + err.message, 'error');
      }
    });

    document.getElementById('logoutBtn').addEventListener('click', async function () {
      try { await api('POST', '/api/auth/logout', {}); } catch (e) { /* 即使请求失败也切回登录页 */ }
      showLogin('已退出登录。');
    });

    document.getElementById('adminTabs').addEventListener('click', function (e) {
      var tab = e.target.closest('[data-admin-view]');
      if (tab) setAdminView(tab.getAttribute('data-admin-view'));
    });

    document.getElementById('contentList').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-content-id]');
      if (!btn) return;
      state.editingContentId = btn.getAttribute('data-content-id');
      var item = (state.data.content || []).filter(function (c) { return c.id === state.editingContentId; })[0];
      renderContentList();
      fillContentForm(item || {});
    });

    document.getElementById('newContent').addEventListener('click', function () {
      state.editingContentId = null;
      renderContentList();
      fillContentForm({ kind: '其他', origin: 'source', tags: [] });
      status('正在新建条目，请填写 ID 与标题。');
    });

    document.getElementById('contentForm').addEventListener('submit', async function (e) {
      e.preventDefault();
      var item = {
        id: document.getElementById('fId').value.trim(),
        title: document.getElementById('fTitle').value.trim(),
        kind: document.getElementById('fKind').value,
        sourceId: document.getElementById('fSource').value,
        origin: document.getElementById('fOrigin').value,
        body: document.getElementById('fBody').value,
        attribution: document.getElementById('fAttribution').value.trim(),
        tags: document.getElementById('fTags').value.split(/[,，]/).map(function (t) { return t.trim(); }).filter(Boolean),
        updated: new Date().toISOString().slice(0, 10)
      };
      if (!item.id) { status('ID 不能为空。', 'error'); return; }
      try {
        var exists = (state.data.content || []).some(function (c) { return c.id === item.id; });
        if (exists) await api('PUT', '/api/content/' + encodeURIComponent(item.id), item);
        else await api('POST', '/api/content', item);
        state.editingContentId = item.id;
        await reload();
        fillContentForm(item);
        document.getElementById('fId').disabled = true;
        status('内容已保存：' + item.title, 'ok');
      } catch (err) { status('保存失败：' + err.message, 'error'); }
    });

    document.getElementById('deleteContent').addEventListener('click', async function () {
      if (!state.editingContentId) return;
      if (!window.confirm('确认删除条目「' + state.editingContentId + '」？')) return;
      try {
        await api('DELETE', '/api/content/' + encodeURIComponent(state.editingContentId));
        state.editingContentId = null;
        await reload();
        fillContentForm({ kind: '其他', origin: 'source', tags: [] });
        status('条目已删除。', 'ok');
      } catch (err) { status('删除失败：' + err.message, 'error'); }
    });

    document.getElementById('cropList').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-crop-id]');
      if (!btn) return;
      state.editingCropId = btn.getAttribute('data-crop-id');
      renderCropList();
      renderCropEditor();
    });

    document.getElementById('cropEditor').addEventListener('click', async function (e) {
      var btn = e.target.closest('.save-field');
      if (!btn || !state.editingCropId) return;
      var row = btn.closest('[data-field]');
      var key = row.getAttribute('data-field');
      var value = row.querySelector('.field-value').value;
      var evidence = row.querySelector('.field-evidence').value;
      try {
        await api('PUT', '/api/crops/' + encodeURIComponent(state.editingCropId) + '/fields/' + encodeURIComponent(key),
          { value: value, evidence: evidence });
        await reload();
        status('字段已保存：' + key, 'ok');
      } catch (err) { status('保存失败：' + err.message, 'error'); }
    });

    document.getElementById('siteForm').addEventListener('submit', async function (e) {
      e.preventDefault();
      var site = Object.assign({}, state.data.site, {
        title: document.getElementById('sTitle').value.trim(),
        subtitle: document.getElementById('sSubtitle').value.trim()
      });
      try {
        await api('PUT', '/api/site', site);
        await reload();
        status('站点配置已保存。', 'ok');
      } catch (err) { status('保存失败：' + err.message, 'error'); }
    });

    document.getElementById('runBuild').addEventListener('click', async function () {
      try {
        var result = await api('POST', '/api/build', {});
        status(result.message || '构建完成。', 'ok');
      } catch (err) { status('构建失败：' + err.message, 'error'); }
    });

    document.getElementById('runHealth').addEventListener('click', async function () {
      try {
        var health = await api('GET', '/api/health');
        status('后端正常：Java ' + (health.java || health.node) + '，认证模式 ' +
          (health.authMode === 'session' ? '账号密码登录' : '仅本机回环（未配置账号）') +
          '，静态托管 ' + health.staticMode + '。', 'ok');
      } catch (err) { status('检查失败：' + err.message, 'error'); }
    });
  }

  async function init() {
    bind();
    try {
      var session = await api('GET', '/api/auth/session');
      if (session.authenticated) {
        showBody(session.user);
        setAdminView('content');
        await reload();
      } else if (session.authMode === 'loopback') {
        showBody('本机（未配置账号）');
        setAdminView('content');
        await reload();
      } else {
        showLogin('请登录后继续。');
      }
    } catch (e) {
      showLogin('连接后端失败：' + e.message);
    }
  }

  init();
}());
