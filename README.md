# 泪羽云端卡密双 APK 工程

本仓库包含两个独立 Android 应用：

- `LeiyuUser/app`：普通用户卡密激活、首次设备绑定和在线验证。
- `LeiyuAdmin/app`：管理员生成卡密、查看列表、撤销卡密、解除设备绑定和查看日志。

两个应用共用 Cloudflare Worker：
`https://leiyu-cloud-auth.13142rinai.workers.dev`

## GitHub 自动构建

`.github/workflows/main.yml` 位于仓库根目录的 `.github/workflows/` 下。将本压缩包解压后，把压缩包内的所有文件和隐藏目录一并上传到 GitHub 仓库根目录，提交到 `main` 或 `master`，也可以在 Actions 中手动运行 `Leiyu Dual APK Build`。

构建成功后，在该次 Actions 运行记录的 Artifacts 区域分别下载：

- `Leiyu-User-APK`
- `Leiyu-Admin-APK`

## 安全说明

- 管理员令牌由管理员在管理器运行时输入，不写入源码常量，也不会自动保存。
- 普通版设备私钥由 Android Keystore 生成并保存在设备上。
- APK 使用 Debug 签名，仅用于测试分发；正式发布应配置自己的签名密钥。
- 不要把 `ADMIN_TOKEN`、签名私钥或其他 Cloudflare Secret 提交到 GitHub。

## 重要验证范围

本工程已整理目录、Gradle 模块映射、Android 兼容性代码和 GitHub Actions 工作流；当前执行环境没有 Android SDK/Gradle 构建环境，因此没有在此处实际产出或验证 APK。首次 Actions 构建仍需验证 Worker 的实际 API 请求/响应字段与服务端实现完全匹配。
