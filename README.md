# 极简地图 (SimpleMap China)

一款极致简洁、零广告、零商业 Key、专注中国大陆地区的开源 Android 地图与逐向导航应用。

## 核心功能

- **极简全屏地图浏览**：沉浸式 Edge-to-Edge 全屏画布，默认锁定中国大陆地理范围，支持双指缩放、双指旋转、指北复位与长按任意位置逆地理编码选点。
- **多风格公开底图**：内置 5 种免 API Key 公开 WGS-84 图层，一键切换，且与 GPS 定位、公开路线数据天然对齐无偏移：
  - 极简街道（Esri World Street Map，默认）
  - 标准中文（OpenStreetMap Standard）
  - 极简浅灰（Esri Light Gray Canvas）
  - 暗夜模式（Esri Dark Gray Canvas）
  - 卫星影像（Esri World Imagery）
- **中国大陆地点检索与收藏**：支持关键字实时防抖搜索（限定中国大陆 `countrycodes=cn`）、本地离线城市与交通枢纽兜底检索、收藏地点与搜索历史持久化。
- **多模式路径规划**：支持 **驾车 / 骑行 / 步行** 三种模式，自动计算总里程、预计耗时、到达时间（ETA）以及可展开的分段导航步骤，支持一键交换起终点。
- **逐向导航与中文语音播报**：
  - 实时 GPS 跟踪与自动步进（基于 Android 原生 `LocationManager`，无需 Google Play 服务，适配所有国产安卓 ROM）
  - 自动偏航检测（偏离路线 >65 米自动重新规划）
  - 内置中文 TTS 语音播报及一键静音
  - 支持 **模拟导航** 模式，室内即可完整体验路线播报与转向提示
  - 导航期间屏幕自动保持常亮

## 公开数据源（无需申请任何 API Key）

| 能力 | 公开数据源 | 说明 |
| :--- | :--- | :--- |
| 地图瓦片 | Esri ArcGIS Public Basemaps / OpenStreetMap | WGS-84 标准瓦片，本地自动缓存（上限 64 MB） |
| 地点搜索 & 逆地理编码 | OSM Nominatim + Komoot Photon + 内置离线种子库 | 限定中国大陆边界（`18.0°N~53.8°N`, `73.4°E~135.2°E`） |
| 路线规划与导航 | OpenStreetMap OSRM (`routing.openstreetmap.de` / `router.project-osrm.org`) | 支持驾车、骑行、步行逐向指令与 GeoJSON 路径 |

## 技术栈

- **语言**：Kotlin 1.9
- **UI**：Jetpack Compose + Material 3（动态适配极简浅色 / 暗夜主题）
- **地图引擎**：`osmdroid-android` 6.1.20
- **网络与并发**：OkHttp 4 + Kotlin Coroutines + StateFlow
- **最低系统要求**：Android 7.0（API 24）及以上

## 本地构建

```bash
# 运行单元测试
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug
```

生成的安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。
