<p align="center">
  <a href="README.en.md">English</a> | 简体中文
</p>

<p align="center">
  <img src="docs/icon.webp" width="120" alt="TXSpot icon">
</p>

<h1 align="center">TXSpot</h1>

<p align="center">
  免费开源的 Android 假定位应用——在地图上点一个位置，手机就向所有应用报这个位置。<br>
  不用 root，不用账号，没有广告，不上传你的位置。
</p>

<p align="center">
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.1.43"><img src="https://img.shields.io/badge/version-1.1.43-7B61FF" alt="Version 1.1.43"></a>
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases"><img src="https://img.shields.io/github/downloads/liyuzhou79-star/TXSpot/total" alt="Downloads"></a>
  <a href="https://github.com/liyuzhou79-star/TXSpot/actions/workflows/build.yaml"><img src="https://img.shields.io/github/actions/workflow/status/liyuzhou79-star/TXSpot/build.yaml?branch=main&label=build" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84" alt="Android 10+">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF" alt="Kotlin 2.2">
  <img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="GPL-3.0">
  <a href="https://github.com/liyuzhou79-star/TXSpot/commits/main"><img src="https://img.shields.io/github/last-commit/liyuzhou79-star/TXSpot" alt="Last commit"></a>
</p>

<p align="center">
  <a href="https://github.com/liyuzhou79-star/TXSpot/releases/latest"><b>下载最新版</b></a> ·
  <a href="#快速上手">快速上手</a> ·
  <a href="#功能总览">功能</a> ·
  <a href="#截图">截图</a> ·
  <a href="#更新记录">更新记录</a> ·
  <a href="#参与贡献">参与贡献</a>
</p>

---

<p align="center">
  <img src="docs/screenshots/map.jpg" width="300" alt="TXSpot 地图">
</p>

## 这是什么

TXSpot 是一个完全开源（GPL-3.0）的假定位应用。它走 Android 系统自带的模拟位置通道：你在地图上选一个点，点开始，手机就通过系统位置通道向所有应用报这个点——地图、打卡、天气、运动记录，读到的都是你选的位置。

它和同类工具最大的不同是「做得像真的一样，但不骗你」：

- **动态路线**：路线和多标点合成一页。点几个站就能沿路走，还能一次标上百个点慢慢走；速度、停留、抖动、拐角圆弧都能调，喂出来的轨迹不像机器画的直线。
- **什么都留得住**：收藏、历史、路线模板、定时、离线地图，常用的东西一点就回来，不用每次重标。
- **说到做到**：不该藏的都写在下面「做不到的事」里。模拟位置会被查标记的应用识破，这一点任何不 root 的应用都绕不过去——我们不假装能绕过。

界面是 Kotlin + Jetpack Compose + Material 3，地图用 OpenStreetMap（不用密钥），还能切 Esri 卫星图层。全应用支持 18 种语言。

## 快速上手

第一次用，三步就够：

1. 打开开发者选项：设置 → 系统 → 开发者选项 → 选择模拟位置应用 → TXSpot。
2. 打开 TXSpot，长按地图选一个点，或者点「输入坐标」直接填经纬度。
3. 点「开始」，手机就开始报这个点了。想停就点「停止」，或者设一个定时自动停。

想让位置「走起来」，点首页的「动态路线」：路线模式点几个站按顺序走，多标点模式一次标一堆点慢慢走。

## 下载

到 [Releases](https://github.com/liyuzhou79-star/TXSpot/releases) 打开最新发布页下载 APK。

**当前最新版本：[1.1.43](https://github.com/liyuzhou79-star/TXSpot/releases/tag/v1.1.43)**（约 4.9 MB，包名 `com.txspot.android`，最低 Android 10）。每个版本都用同一把固定签名钥匙签署，可直接覆盖安装。

App 内置检查更新（设置页手动检查），有新版时会提醒。

## 功能总览

### 模拟一个点

- 长按地图选点，或者输入经纬度、搜索地名
- 点开始后持续喂点：切后台、锁屏、滑掉应用都不停，还能在重启后自动恢复（设置里可以关）
- 首页底部卡片随时看当前坐标和已喂时长

### 动态路线

- **路线模式**：在地图上点最多 10 个站，按顺序走完；走路、骑行、开车三档速度，也能自定义速度
- **多标点模式**：一次标最多 100 个点依次走，带伪装：平滑移动或直接跳跃、速度抖动、每点停留、拐角走圆弧、到终点停下／循环／倒退
- 两种模式共用一页，顶栏一键切换，草稿自动保存，切换模式不丢草稿
- 走路中途长按地图加站、加标点会震一下确认（设置里可以关震动）

### 收藏、历史与模板

- 收藏一个点，下次一点就切过去；十个常用城市一键直达
- 历史记下每次模拟过的点
- 整套标点加伪装设置可以存成模板，换个名字一键切换

### 定时

- 定时开始或停止模拟，每天一次或只一次
- 模拟满多少分钟自动停

### 离线地图

- 没有网络也能看地图：按区域下载瓦片，支持 OpenStreetMap 和 Esri 卫星图层
- 瓦片缓存可统计、可清除；备份可以连瓦片一起带走

### 悬浮球与保护

- 悬浮球随时看状态、暂停、停止，不用回到应用里
- 应用锁：打开应用要 PIN 或指纹；保护页有权限审计，看哪些权限被拦过、哪些定位真的被伪造了
- 截屏提醒：检测到新的截图或录屏文件会提醒你

### 备份与恢复

- 收藏、历史、模板、定时、设置一键导出，换手机一键导回
- 导入时冲突会逐条问你，不会悄悄覆盖

### 语言

全应用支持 18 种语言：简体中文、繁體中文、English、日本語、한국어、Français、Deutsch、Español、Português、Русский、العربية、हिन्दी、Italiano、Nederlands、Polski、Türkçe、Tiếng Việt、Bahasa Indonesia。设置 → 语言里切换，立即生效。

## 做不到的事

老实讲清限制，因为这些是系统限制，不是 bug：

- Android 会给模拟位置打上「模拟」标记。查这个标记的应用——微信、高德、银行、游戏——能看出位置是模拟的。不 root 的应用都藏不住这一点。
- 模拟位置是全机一个点。不能给一个应用一个点、给另一个应用另一个点，不 root 做不到。
- 它只改 GPS，不改 IP。GPS 的城市和 IP 出口的城市对不上时，这个出入本身就会露馅。

## 截图

<p align="center">
  <img src="docs/screenshots/dynamic-route.jpg" width="300" alt="动态路线页">
  <img src="docs/screenshots/favorites.jpg" width="300" alt="收藏页">
</p>

<p align="center">动态路线页（左）与收藏页（右）</p>

## 更新记录

完整版本历史见 [Releases 页面](https://github.com/liyuzhou79-star/TXSpot/releases)，每个版本的详细说明都在对应的发布页里；应用内的更新记录在设置页也能看。

## 从源码编译

```bash
git clone https://github.com/liyuzhou79-star/TXSpot.git
cd TXSpot
./gradlew :app:assembleRelease
```

需要 JDK 17 与 Android SDK 35。每次推送到 main 都会由 GitHub Actions 自动跑单测并编译。

## 参与贡献

欢迎 issue 与 PR。请先看仓库里的 LICENSE（GPL-3.0）：改动要同样开源。

## 贡献者

- [liyuzhou79-star](https://github.com/liyuzhou79-star)
- museai

## 致谢

- [OpenStreetMap](https://www.openstreetmap.org) — 地图数据
- [osmdroid](https://github.com/osmdroid/osmdroid) — Android 地图库
- [Nominatim](https://nominatim.org) — 地名搜索
- [Esri World Imagery](https://www.esri.com) — 卫星图层
- 所有试用并回报问题的使用者

## 授权

GPL-3.0。本项目仅供学习与个人使用，请遵守所在地法律法规。
