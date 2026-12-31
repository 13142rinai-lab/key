泪羽云端卡密双 APK Android Studio 工程

LeiyuUser/app：普通用户卡密验证器
LeiyuAdmin/app：管理员卡密管理器
云端地址：https://leiyu-cloud-auth.13142rinai.workers.dev

使用 Android Studio 打开 projects 文件夹，等待 Gradle Sync。分别选择 LeiyuUser:app 和 LeiyuAdmin:app 模块，Build > Build APK(s)。

重要：此交付是 Android 源码工程 ZIP，不是 APK 成品。本环境没有 Android SDK/Gradle，未在此编译或真机验证。
普通版使用 Android Keystore 生成 ECDSA P-256 设备密钥，调用 challenge/activate，并由服务器在线验签及检查授权。当前没有离线验签缓存，需联网验证。
设备绑定后若清除应用数据/卸载导致密钥丢失，需管理员解除绑定后重新激活。
管理员令牌仅运行时输入，不硬编码进 APK；不要分享令牌。
