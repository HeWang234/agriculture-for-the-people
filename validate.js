'use strict';
/* 数据校验入口：本地 npm run validate 与 GitHub Actions 均调用 */

const core = require('./core');

function main() {
  const data = core.loadData();
  const errors = core.validate(data);
  if (errors.length) {
    console.error('数据校验未通过，共 ' + errors.length + ' 项：');
    errors.forEach(function (e) { console.error(' - ' + e); });
    process.exitCode = 1;
    return;
  }
  const withBody = data.content.filter(function (c) { return c.body && c.body.trim(); }).length;
  console.log('数据校验通过：来源 ' + data.sources.length + ' 条，内容 ' + data.content.length +
    ' 条（含正文 ' + withBody + ' 条），作物 ' + data.crops.length + ' 个。');
}

if (require.main === module) main();
module.exports = { main: main };
