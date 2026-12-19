# 漫光 · Manguang

一款轻量 Android 漫画与视频浏览应用。界面由本地 HTML、CSS 和 JavaScript 实现，使用 Android WebView 展示，并通过原生代码处理网络请求和视频播放。

An Android app for browsing and reading manga and watching videos, built with a local web interface and native Android playback support.

## 功能

- 浏览漫画首页、分类和排行榜
- 按漫画名称、作者、标签或编号搜索
- 查看漫画详情、章节目录和相关推荐
- 阅读漫画，记录阅读进度，并管理漫画收藏和阅读历史
- 浏览视频栏目、搜索视频并管理视频收藏
- 使用应用内播放器播放视频，支持全屏、横竖屏切换、倍速和进度控制
- 本地保存书架、阅读进度和视频偏好

## 环境要求

- Android SDK Platform 36
- Android Build Tools 36.0.0
- JDK，提供 `java`、`javac` 和 `keytool`
- Node.js 运行 JavaScript 测试
- Android 8.0（API 26）或更高版本

## 构建

在 Windows PowerShell 中运行：

```powershell
.\build.ps1
```

脚本默认使用 `D:\android sdk` 作为 Android SDK 路径。SDK 安装在其他位置时可指定路径：

```powershell
.\build.ps1 -Sdk "D:\Android\Sdk"
```

构建完成后，APK 输出到 `build/Manguang.apk`。构建脚本使用本地 Android 调试密钥签名。密钥文件 `android/debug.keystore` 不纳入版本控制，因此首次构建时会生成本地密钥。

## 测试

运行仓库中的 JavaScript 检查：

```powershell
Get-ChildItem .\tests\*.cjs | ForEach-Object {
    node $_.FullName
    if ($LASTEXITCODE -ne 0) { throw "测试失败：$($_.Name)" }
}
```

## 许可与来源

本项目包含的第三方代码及其许可说明见 [`web/LICENSE-jmcomic.txt`](web/LICENSE-jmcomic.txt) 和 [`web/LICENSE-jsoup.txt`](web/LICENSE-jsoup.txt)。使用或再分发相关代码时，请遵循对应许可条款。

应用本身是面向远程站点的客户端，不在仓库中提供漫画或视频内容。请仅在适用法律和相关站点条款允许的范围内使用。部分内容可能仅适合成年人。

## English

Manguang is a lightweight Android client for browsing manga and videos. It includes manga search, chapter reading, reading progress, favorites, video search, and an in-app player. The app requires network access to retrieve content from remote sites. No manga or video media is bundled in this repository.

See the sections above for build and test instructions. Third-party license notices are available in the `web/` directory.
