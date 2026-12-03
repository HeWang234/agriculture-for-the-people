'use strict';
/* 把 data/*.json 编译成可部署到 GitHub Pages 的静态产物 dist/
 * 注意：dist 只放公开内容，不含 admin.html / admin.js / server.js / data/*.json
 */

const fs = require('fs');
const path = require('path');
const core = require('./core');

const PUBLIC_FILES = ['index.html', 'styles.css', 'app.js'];

function build() {
  const data = core.loadData();
  const errors = core.validate(data);
  if (errors.length) {
    console.error('构建中止，数据校验未通过：');
    errors.forEach(function (e) { console.error(' - ' + e); });
    process.exitCode = 1;
    return null;
  }

  const dist = path.join(core.ROOT, 'dist');
  fs.rmSync(dist, { recursive: true, force: true });
  fs.mkdirSync(dist, { recursive: true });

  fs.writeFileSync(path.join(dist, 'data.js'), core.dataScript(data), 'utf8');
  PUBLIC_FILES.forEach(function (name) {
    fs.copyFileSync(path.join(core.ROOT, name), path.join(dist, name));
  });
  fs.writeFileSync(path.join(dist, '.nojekyll'), '', 'utf8');

  const withBody = data.content.filter(function (c) { return c.body && c.body.trim(); }).length;
  console.log('构建完成：dist/ 共 ' + (PUBLIC_FILES.length + 2) + ' 个文件，' +
    '来源 ' + data.sources.length + ' 条，含正文内容 ' + withBody + ' 条。');
  return dist;
}

if (require.main === module) build();
module.exports = { build: build };
