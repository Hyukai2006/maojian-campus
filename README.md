<p align="center">
  <img src="app/src/main/assets/course_schedule_icon_simple.svg" alt="茂健校园图标" width="96">
</p>

<h1 align="center">茂健校园</h1>

<p align="center"><strong>广东茂名健康职业学院 · 校园助手</strong></p>

面向广东茂名健康职业学院学生的课程表应用：自动同步教务课程，支持课程笔记、学习通通知与桌面组件。

## 功能

- **自动更新的课程表**：从学校强智教务系统同步课程，显示课程时间、教师、教室及下一节课倒计时
- **课程笔记**：在课程详情里记作业、课堂笔记与考点，支持图片和定时提醒
- **手动添加课程**：直接在课表网格上点选与拖拽排课
- **学习通通知**：登录学习通后抓取作业、签到与课程公告（可选）
- **桌面组件**：2×2「下一节课」与 4×2「下一节课 · 今日概览」

## 与上游项目的差异

本项目基于 [f3ngka0/youwu](https://github.com/f3ngka0/youwu)（MIT）改造，针对广东茂名健康职业学院做了以下调整：

| 项目 | 说明 |
|---|---|
| 教务对接 | 重写为对接强智教务系统（`/jsxsd`），纯 Python 标准库实现，移除 `school_sdk` 依赖 |
| 品牌 | 应用名「茂健校园」，医疗主题图标与配色（`#0B7A6B`） |
| 服务裁剪 | 移除原项目的饮水/洗澡服务（绑定特定校外商业服务商，本校无对应后端） |
| 学费统计 | 移除原项目的学费回本统计（原为梧州学院学费标准） |
| 学期设置 | 默认 18 周 |
| 天气 | 改为茂名坐标 |

## 使用

运行环境 Android 8.0（API 26）及以上，当前 Release 构建仅包含 `arm64-v8a`。

1. 打开应用，按「欢迎 → 教务 → 服务 → 偏好 → 完成」初次设置
2. 使用学号和教务密码登录，等待课表同步
3. 核对「第一周第一天」（教务页面未暴露校历，默认按 9 月 1 日推算，可在「我的 → 课程表设置」手动校正）
4. 在「我的 → 同步与数据」查看同步状态

教务密码使用 Android Keystore 管理密钥，AES-GCM 加密后仅保存在本机。

## 从源码构建

环境要求：JDK 17、Android SDK Platform 36 / Build Tools 36.0.0、仓库内 Gradle Wrapper 8.14.3。

```bash
# Debug 包
./gradlew :app:assembleDebug

# Release 包（需先配置签名）
./gradlew :app:assembleRelease
```

### 签名配置

```bash
cp keystore.properties.example keystore.properties
```

在 `keystore.properties` 中填写 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`。未配置时生成未签名 APK。

> ⚠️ 密钥库与 `keystore.properties` 已被 `.gitignore` 排除，切勿提交。

## 项目结构

```text
app/src/main/
├── java/com/fengkao/timetable/
│   ├── data/       课表同步、本地存储、学习通通知
│   ├── notify/     课程笔记提醒
│   ├── ui/         课表、笔记、学习通、设置及统计界面
│   └── widget/     桌面组件
├── python/         教务系统 Python 桥接层（schedule_bridge.py）
└── res/            Android 资源
app/src/demo/       离线演示入口与示例数据
app/src/test/       单元测试
```

界面使用 Kotlin、Jetpack Compose 和 Material 3；本地设置使用 DataStore，后台同步使用 WorkManager，教务同步通过 Chaquopy 调用 Python。

## 更新检查

应用会从本仓库的 GitHub Release 检查新版本。发布新版时在 Releases 中打 tag（如 `v1.0.1`）并上传 APK 即可。

## 许可证

本项目采用 [MIT License](LICENSE)。上游项目版权归 f3ngka0 及 Youwu contributors 所有。
