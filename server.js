'use strict';
/*
 * 本地/自托管后端：内容维护 API + 静态服务。
 * 零外部依赖，只用 Node 原生模块：node server.js 即可运行。
 *
 * 安全约定：
 *  - 默认只监听 127.0.0.1；需要对外时设置 HOST 与 ADMIN_TOKEN。
 *  - 未设置 ADMIN_TOKEN 时，写接口仅允许本机回环地址访问。
 *  - 设置 ADMIN_TOKEN 后，写接口要求请求头 X-Admin-Token 与之匹配。
 *  这是简化鉴权，不含账号体系与审计日志；公网部署前应替换为正式认证（见 README 说明位置）。
 */

const http = require('http');
const fs = require('fs');
const path = require('path');
const core = require('./core');
const buildModule = require('./build');

const PORT = Number(process.env.PORT || 4173);
const HOST = process.env.HOST || '127.0.0.1';
const ADMIN_TOKEN = process.env.ADMIN_TOKEN || '';

const STATIC = {
  '/': ['index.html', 'text/html; charset=utf-8'],
  '/index.html': ['index.html', 'text/html; charset=utf-8'],
  '/admin.html': ['admin.html', 'text/html; charset=utf-8'],
  '/app.js': ['app.js', 'application/javascript; charset=utf-8'],
  '/admin.js': ['admin.js', 'application/javascript; charset=utf-8'],
  '/styles.css': ['styles.css', 'text/css; charset=utf-8']
};
const DIST_WHITELIST = ['index.html', 'styles.css', 'app.js', 'data.js', '.nojekyll'];

function isLoopback(req) {
  const ip = req.socket.remoteAddress || '';
  return ip === '127.0.0.1' || ip === '::1' || ip === '::ffff:127.0.0.1';
}

function canWrite(req) {
  if (ADMIN_TOKEN) return req.headers['x-admin-token'] === ADMIN_TOKEN;
  return isLoopback(req);
}

function send(res, status, payload, type) {
  const body = typeof payload === 'string' ? payload : JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': type || 'application/json; charset=utf-8',
    'Cache-Control': 'no-store'
  });
  res.end(body);
}

function readBody(req) {
  return new Promise(function (resolve, reject) {
    const chunks = [];
    let size = 0;
    req.on('data', function (chunk) {
      size += chunk.length;
      if (size > 1024 * 1024) {
        reject(new Error('请求体超过 1MB 限制'));
        req.destroy();
      } else {
        chunks.push(chunk);
      }
    });
    req.on('end', function () {
      const raw = Buffer.concat(chunks).toString('utf8').trim();
      if (!raw) return resolve({});
      try { resolve(JSON.parse(raw)); } catch (e) { reject(new Error('请求体不是合法 JSON')); }
    });
    req.on('error', reject);
  });
}

/* 写入前先对完整数据做校验，避免把不合法数据落盘 */
function commit(name, value) {
  const current = core.loadData();
  const next = Object.assign({}, current);
  next[name] = value;
  const errors = core.validate(next);
  if (errors.length) throw new Error('数据校验失败：' + errors.join('；'));
  core.saveCollection(name, value);
  return core.loadData();
}

function serveStatic(res, pathname) {
  if (STATIC[pathname]) {
    const entry = STATIC[pathname];
    const file = path.join(core.ROOT, entry[0]);
    return send(res, 200, fs.readFileSync(file, 'utf8'), entry[1]);
  }
  if (pathname === '/data.js') {
    return send(res, 200, core.dataScript(core.loadData()), 'application/javascript; charset=utf-8');
  }
  if (pathname.indexOf('/dist/') === 0) {
    const name = pathname.slice('/dist/'.length);
    if (DIST_WHITELIST.indexOf(name) >= 0) {
      const file = path.join(core.ROOT, 'dist', name);
      if (fs.existsSync(file)) {
        const type = name.slice(-3) === '.js' ? 'application/javascript; charset=utf-8'
          : name.slice(-4) === '.css' ? 'text/css; charset=utf-8' : 'text/html; charset=utf-8';
        return send(res, 200, fs.readFileSync(file, 'utf8'), type);
      }
    }
    return send(res, 404, { error: '构建产物不存在，请先运行 npm run build' });
  }
  return send(res, 404, { error: '未找到：' + pathname });
}

async function handleApi(req, res, pathname, method) {
  if (pathname === '/api/health' && method === 'GET') {
    return send(res, 200, { ok: true, node: process.version, writeProtected: Boolean(ADMIN_TOKEN) });
  }
  if (pathname === '/api/data' && method === 'GET') {
    return send(res, 200, core.loadData());
  }

  if (!canWrite(req)) {
    return send(res, 403, { error: '写操作未授权：本机运行请从 127.0.0.1 访问，远程运行请设置 ADMIN_TOKEN 并提供 X-Admin-Token 请求头' });
  }

  const body = method === 'GET' || method === 'DELETE' ? {} : await readBody(req);

  if (pathname === '/api/site' && method === 'PUT') {
    const data = commit('site', body);
    return send(res, 200, { ok: true, site: data.site });
  }

  if (pathname === '/api/build' && method === 'POST') {
    const errors = core.validate(core.loadData());
    if (errors.length) return send(res, 400, { error: '数据校验失败', details: errors });
    const dist = buildModule.build();
    process.exitCode = 0;
    if (!dist) return send(res, 500, { error: '构建失败' });
    return send(res, 200, { ok: true, message: '已生成 dist/，提交后由 GitHub Actions 部署' });
  }

  if (pathname === '/api/content' && method === 'POST') {
    const list = core.readCollection('content');
    if (!body.id) return send(res, 400, { error: '缺少 id' });
    if (list.some(function (c) { return c.id === body.id; })) return send(res, 409, { error: 'id 已存在：' + body.id });
    const item = Object.assign({
      title: '', kind: '其他', sourceId: '', origin: 'source',
      body: '', attribution: '', tags: []
    }, body, { updated: body.updated || new Date().toISOString().slice(0, 10) });
    list.push(item);
    commit('content', list);
    return send(res, 201, { ok: true, item: item });
  }

  let match = pathname.match(/^\/api\/content\/([^/]+)$/);
  if (match) {
    const id = decodeURIComponent(match[1]);
    const list = core.readCollection('content');
    const index = list.findIndex(function (c) { return c.id === id; });
    if (index < 0) return send(res, 404, { error: '内容不存在：' + id });
    if (method === 'PUT') {
      list[index] = Object.assign({}, list[index], body, {
        id: id,
        updated: body.updated || new Date().toISOString().slice(0, 10)
      });
      commit('content', list);
      return send(res, 200, { ok: true, item: list[index] });
    }
    if (method === 'DELETE') {
      list.splice(index, 1);
      commit('content', list);
      return send(res, 200, { ok: true, removed: id });
    }
  }

  match = pathname.match(/^\/api\/crops\/([^/]+)\/fields\/([^/]+)$/);
  if (match && method === 'PUT') {
    const cropId = decodeURIComponent(match[1]);
    const key = decodeURIComponent(match[2]);
    const crops = core.readCollection('crops');
    const crop = crops.find(function (c) { return c.id === cropId; });
    if (!crop) return send(res, 404, { error: '作物不存在：' + cropId });
    crop.fields[key] = String(body.value == null ? '' : body.value);
    crop.evidence = crop.evidence || {};
    crop.evidence[key] = String(body.evidence == null ? '' : body.evidence);
    commit('crops', crops);
    return send(res, 200, { ok: true, crop: crop });
  }

  return send(res, 404, { error: '未知接口：' + method + ' ' + pathname });
}

function createServer() {
  return http.createServer(function (req, res) {
    let pathname;
    try {
      pathname = new URL(req.url, 'http://localhost').pathname;
    } catch (e) {
      return send(res, 400, { error: '请求地址无效' });
    }
    const method = (req.method || 'GET').toUpperCase();

    if (pathname.indexOf('/api/') === 0) {
      handleApi(req, res, pathname, method).catch(function (err) {
        send(res, err.message.indexOf('请求体') === 0 ? 400 : 500, { error: err.message });
      });
      return;
    }
    if (method !== 'GET') return send(res, 405, { error: '仅支持 GET' });
    try {
      serveStatic(res, pathname);
    } catch (e) {
      send(res, 500, { error: '静态文件读取失败：' + e.message });
    }
  });
}

if (require.main === module) {
  createServer().listen(PORT, HOST, function () {
    console.log('农业为了人民 · 管理后端已启动');
    console.log('公开站点： http://' + HOST + ':' + PORT + '/');
    console.log('管理后台： http://' + HOST + ':' + PORT + '/admin.html');
    console.log('写接口保护： ' + (ADMIN_TOKEN ? 'ADMIN_TOKEN 已设置' : '仅允许本机回环地址'));
  });
}

module.exports = { createServer: createServer };
