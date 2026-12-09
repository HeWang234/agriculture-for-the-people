/*
 * 前端运行时配置：部署到自有服务器时按需修改本文件。
 * 修改后无需重新构建，浏览器刷新即生效。
 */
window.AGRI_CONFIG = {
  /*
   * 后端 API 地址。
   * 空字符串 = 与页面同源（推荐：Nginx 把 /api/ 反代到后端进程）。
   * 跨域部署时填写后端完整来源，例如 'https://api.example.com'，不要带结尾斜杠。
   */
  apiBase: '',

  /* 请求 /api/data 的超时时间（毫秒）。超时或失败后回退到 data.js 静态快照。 */
  apiTimeoutMs: 2500
};
