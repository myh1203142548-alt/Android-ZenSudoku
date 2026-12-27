# 静心数独 (ZenSudoku)

[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Offline](https://img.shields.io/badge/Offline-100%25%20No%20Internet-0F766E)](#纯离线与零权限说明)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

一款界面温润克制、**零网络权限、纯离线运行**的 Android 原生数独游戏（Kotlin + Jetpack Compose）。内置唯一解出题引擎、中文逻辑提示推理、三套护眼主题，并提供完整的**卸载重装留存与换机迁移**对战数据保存方案。

**[下载 Android 安装包（APK，约 10.3 MB）](https://github.com/myh1203142548-alt/Android-ZenSudoku/releases/download/v1.0.0/ZenSudoku-1.0.0.apk)**

支持 Android 7.0 及以上设备，无需登录 GitHub 即可下载。

---

## 界面预览

| 首页 | 对局与中文逻辑提示 | 竹韵主题 |
| :---: | :---: | :---: |
| ![首页](docs/screenshots/home.png) | ![对局与提示](docs/screenshots/game_active.png) | ![竹韵主题](docs/screenshots/game_sage.png) |

| 墨夜主题与设置 | 数据备份与迁移 | 恢复预览与智能合并 |
| :---: | :---: | :---: |
| ![墨夜主题](docs/screenshots/settings_dark.png) | ![备份与迁移](docs/screenshots/settings_backup.png) | ![恢复预览](docs/screenshots/restore_preview.png) |

---

## 核心特性

### 1. 纯本地数独引擎
- **四档难度**：简单（约 40 格）、中等（约 33 格）、困难（约 27 格）、专家（约 23 格）。
- **严格唯一解**：基于位掩码 + MRV（最少候选数优先）回溯求解器，对称挖洞过程中逐格验证 `countSolutions == 1`。
- **离线每日挑战**：基于本地日期字符串 FNV-1a 哈希生成确定性种子，并根据星期映射难度，无需联网即可每天获得一致题目。
- **中文逻辑提示**：优先指出错填数字，其次识别余数法（Naked Single）与宫/行/列摒除法（Hidden Single），并用中文解释推理依据。

### 2. 专注舒适的对局体验
- 3×3 候选笔记模式、填入后自动清除同行/列/宫关联笔记、一键自动填充/清空候选数。
- 最多 150 步撤销栈、擦除、相同数字与关联行列宫同步高亮、数字键盘剩余数量提示。
- 不透明防窥暂停遮罩、切后台自动暂停并保存进度、可选 3 次失误限制与增加机会续玩。
- **三套视觉主题**：素纸（温润浅色）、墨夜（沉静低光深色）、竹韵（淡雅青绿）。

### 3. 四重离线对战数据保存与换机迁移
确保玩家在**卸载重装**或**更换新手机**时保留完整对战数据（包含各难度统计、每日挑战完成日期、最近 200 局对战历史记录、主题与偏好设置、当前未完成对局）：
1. **下载目录自动镜像备份（Android 10+ 免权限）**：通过 `MediaStore.Downloads` 自动更新 `Download/ZenSudoku/zensudoku_auto_backup.json`，应用卸载后该副本依然保留。
2. **文件导出 / 导入（SAF）**：使用系统文件选择器导出带时间戳的 `.json` 备份文件，随时从任意目录恢复。
3. **一键分享给新手机（FileProvider）**：直接通过微信、蓝牙或系统快传发送备份文件。
4. **离线迁移备份码（`ZSBK1:`）**：使用 GZIP + Base64URL 压缩编码为纯文本迁移码，可复制到备忘录或微信文件传输助手，在新机粘贴即可恢复。
5. **系统级自动备份与直连换机规则**：已配置 `backup_rules.xml` 与 `data_extraction_rules.xml`，支持 Android 云备份与换机工具（`<device-transfer>`）。
6. **CRC32 校验与幂等智能合并**：恢复前校验数据完整性并弹出预览窗口，支持 **智能合并（推荐，按记录 ID 自动去重、保留更快最佳用时与更长连胜）** 与 **完全覆盖**。

---

## 纯离线与零权限说明

静心数独不申请 `INTERNET`、`ACCESS_NETWORK_STATE` 或任何运行时存储读写权限。所有题目生成、唯一解验证、提示推理、统计记录与备份恢复均完全在设备本地完成，不收集或上传任何用户数据。

---

## 下载与安装

点击 [下载 ZenSudoku-1.0.0.apk](https://github.com/myh1203142548-alt/Android-ZenSudoku/releases/download/v1.0.0/ZenSudoku-1.0.0.apk)，支持 Android 7.0 / API 24 及以上设备，直接安装即可，下载过程无需登录 GitHub。也可以前往 [v1.0.0 Release 发布页](https://github.com/myh1203142548-alt/Android-ZenSudoku/releases/tag/v1.0.0) 下载。  
如需验证文件完整性，可比对 Release 附带的 [SHA256SUMS.txt](https://github.com/myh1203142548-alt/Android-ZenSudoku/releases/download/v1.0.0/SHA256SUMS.txt)：

```bash
shasum -a 256 ZenSudoku-1.0.0.apk
```

---

## 项目结构

```text
.
├── app/
│   ├── build.gradle.kts              # 模块构建与可选 Release 签名配置
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # 零网络权限 + 系统备份规则 + FileProvider
│       │   ├── java/com/zensudoku/app/
│       │   │   ├── MainActivity.kt
│       │   │   ├── engine/           # Difficulty, SudokuSolver, SudokuGenerator, HintEngine
│       │   │   ├── data/             # Models, GameSerializer, BackupCodec, BackupStorageManager, LocalStorageRepository
│       │   │   ├── viewmodel/        # GameUiState, SudokuViewModel
│       │   │   └── ui/               # theme/, components/, screens/
│       │   └── res/                  # 图标、主题、backup_rules.xml、data_extraction_rules.xml、file_provider_paths.xml
│       └── test/java/com/zensudoku/app/
│           ├── SudokuSolverTest.kt
│           ├── SudokuGeneratorTest.kt
│           ├── HintEngineTest.kt
│           ├── GameSerializerTest.kt
│           └── BackupCodecTest.kt
├── docs/screenshots/                 # 应用运行截图
├── gradle/wrapper/
├── keystore.properties.example       # 正式签名配置模板
├── CHANGELOG.md
├── LICENSE
├── build.gradle.kts
└── settings.gradle.kts
```

---

## 本地构建与测试

### 环境要求
- JDK 17
- Android SDK（`compileSdk 35`、`minSdk 24`、`targetSdk 35`）
- Gradle 8.11.1（仓库已内置 `gradlew` Wrapper）

### 常用命令

```bash
# 运行全部 JVM 单元测试（共 19 项）
./gradlew testDebugUnitTest

# 构建 Debug 安装包
./gradlew assembleDebug

# 构建 Release 安装包（未配置 keystore.properties 时自动使用默认签名）
./gradlew assembleRelease
```

### 使用自定义正式密钥签名

1. 将 `keystore.properties.example` 复制为 `keystore.properties`（已被 `.gitignore` 忽略）。
2. 填入你的密钥文件路径、别名与密码：
   ```properties
   storeFile=release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=YOUR_KEY_ALIAS
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. 执行 `./gradlew assembleRelease`，输出产物位于 `app/build/outputs/apk/release/app-release.apk`。

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
