'use strict';
/* 共享数据层：被 validate.js / build.js / server.js 共同引用 */

const fs = require('fs');
const path = require('path');

const ROOT = __dirname;
const DATA_DIR = path.join(ROOT, 'data');
const FILES = {
  site: 'site.json',
  sources: 'sources.json',
  crops: 'crops.json',
  content: 'content.json'
};
const REUSE = ['open', 'conditional', 'restricted', 'unknown'];
const AVAILABILITY = ['online', 'archived', 'unknown'];

function readCollection(name) {
  const file = FILES[name];
  if (!file) throw new Error('未知数据集合：' + name);
  return JSON.parse(fs.readFileSync(path.join(DATA_DIR, file), 'utf8'));
}

function loadData() {
  return {
    site: readCollection('site'),
    sources: readCollection('sources'),
    crops: readCollection('crops'),
    content: readCollection('content')
  };
}

function saveCollection(name, value) {
  const file = FILES[name];
  if (!file) throw new Error('未知数据集合：' + name);
  const target = path.join(DATA_DIR, file);
  if (fs.existsSync(target)) fs.copyFileSync(target, target + '.bak');
  const tmp = target + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(value, null, 2) + '\n', 'utf8');
  fs.renameSync(tmp, target);
}

function isHttpUrl(value) {
  return typeof value === 'string' && /^https?:\/\//.test(value);
}

function validate(data) {
  const errors = [];
  const site = data.site || {};
  const categories = new Set((site.categories || []).map(function (c) { return c.id; }));
  const fieldKeys = new Set((site.cropFields || []).map(function (f) { return f.key; }));

  if (!site.title) errors.push('site.title 缺失');
  if (!site.categories || site.categories.length === 0) errors.push('site.categories 为空');

  const ids = new Set();
  (data.sources || []).forEach(function (s, i) {
    if (!s.id) errors.push('sources[' + i + '] 缺少 id');
    else if (ids.has(s.id)) errors.push('sources id 重复：' + s.id);
    else ids.add(s.id);
    if (!s.name) errors.push('sources[' + i + '] 缺少 name');
    if (!categories.has(s.category)) errors.push('sources[' + i + '] 分类无效：' + s.category);
    if (!isHttpUrl(s.url)) errors.push('sources[' + i + '] url 无效');
    if (s.licenseUrl && !isHttpUrl(s.licenseUrl)) errors.push('sources[' + i + '] licenseUrl 无效');
    if (REUSE.indexOf(s.reuse) < 0) errors.push('sources[' + i + '] reuse 无效');
    if (AVAILABILITY.indexOf(s.availability) < 0) errors.push('sources[' + i + '] availability 无效');
  });

  const contentIds = new Set();
  (data.content || []).forEach(function (c, i) {
    if (!c.id) errors.push('content[' + i + '] 缺少 id');
    else if (contentIds.has(c.id)) errors.push('content id 重复：' + c.id);
    else contentIds.add(c.id);
    if (!c.title) errors.push('content[' + i + '] 缺少 title');
    if (typeof c.body !== 'string') errors.push('content[' + i + '] body 必须为字符串');
    if (c.sourceId && !ids.has(c.sourceId)) errors.push('content[' + i + '] 引用了不存在的来源：' + c.sourceId);
  });

  const cropIds = new Set();
  (data.crops || []).forEach(function (crop, i) {
    if (!crop.id) errors.push('crops[' + i + '] 缺少 id');
    else if (cropIds.has(crop.id)) errors.push('crops id 重复：' + crop.id);
    else cropIds.add(crop.id);
    if (!crop.fields || typeof crop.fields !== 'object') {
      errors.push('crops[' + i + '] 缺少 fields');
    } else {
      Object.keys(crop.fields).forEach(function (key) {
        if (!fieldKeys.has(key)) errors.push('crops[' + i + '] 未知字段：' + key);
      });
    }
  });

  return errors;
}

/* 转义 "<"，避免正文中的 </script> 提前结束内联脚本 */
function dataScript(data) {
  return 'window.AGRI_DATA = ' + JSON.stringify(data).replace(/</g, '\\u003c') + ';\n';
}

module.exports = {
  ROOT: ROOT,
  DATA_DIR: DATA_DIR,
  FILES: FILES,
  loadData: loadData,
  readCollection: readCollection,
  saveCollection: saveCollection,
  validate: validate,
  dataScript: dataScript
};
