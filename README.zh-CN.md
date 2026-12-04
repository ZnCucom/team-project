# Lo-Fi Companion

[English（含完整用例规格）](README.md) | [中文](README.zh-CN.md)

CSC207 小组：Baoer Yuan、Yizhen He、Junwei Xu、Zhe Qian。Lo-Fi Companion 是单用户 Java Swing 学习房间：共享窗口已有专注计时、专注历史、Luna、本地 WAV 音乐和天气场景。待办已接入主窗口的 Tasks 按钮，可本地保存和跨重启恢复。

## 用户故事与分工

| 领域 / 负责人 | 用户故事 | 当前状态 |
| --- | --- | --- |
| 任务管理 / Baoer Yuan | 作为一名学生，我希望管理待办列表，以便规划工作并看到完成情况。 | 可新增、修改、删除、标记/取消完成；可在共享窗口使用；独立入口 `app.TaskDemo` 使用另一个存档。 |
| 专注计时 / Baoer Yuan | 作为一名学生，我希望计时并查看完成的专注记录，以便追踪学习时间。 | 可设时长、开始、暂停、继续、重置；按实际经过的时间计时；完成记录会保存及恢复，保存失败可重试，计时与任务不绑定。 |
| 静态陪伴 / Yizhen He | 作为一名学生，我希望与 Luna 互动并看到专注带来的陪伴进度，以便在学习中获得鼓励。 | 可保存本地显示名、互动、解锁台词；成功保存的专注会通知 Luna；未发放的有效奖励支持重试与重启恢复，旧记录不会补发，已处理 ID 不重复加分。 |
| 本地 WAV / Junwei Xu | 作为一名学生，我希望在一个歌单里选内置或本地曲目，以便学习时播放音乐。 | 可选曲、导入、播放、暂停、继续、切歌、调音量；原子保存导入路径和选中曲目。保存警告与播放状态分别显示；没有音频设备时其它功能仍能打开。 |
| 天气场景 / Zhe Qian | 作为一名学生，我希望查看所选城市的当前天气并看到对应房间背景，以便让学习场景和当地天气呼应。 | 可搜索并确认城市，显示天气和温度，切换背景；重开会重新查询已保存的城市。 |

[MVP 用例：T1、F1–F2、L1–L3、M1–M2、W1–W2](README.md#mvp-use-cases)按课堂模板列出角色、前置条件、触发、正常流程、扩展路径、结果和负责人。[逐用例 CA 映射与项目审查](docs/csc207-review.md)。

## 天气怎么用

1. 打开 **Settings**，输入城市名，按 Enter 或 **Find City**。
2. 按城市、地区和国家选中结果，点击 **Use City**。当前天气查询和城市保存都成功后，才显示新天气、背景并记住城市。
3. 下次打开会读取已保存的城市和坐标并重新查询，不展示上次缓存的天气。无保存值、找不到城市、服务失败或保存失败时使用默认房间；已有保存值不会因为失败而被覆盖。候选尚未确认时，房间和保存值不变。
4. 晴、多云（含雾）、雨（含雷暴）、雪有静态背景；未知天气代码显示文字并用默认房间。天气文字不依赖用户辨认颜色。

API：真实调用 [Open-Meteo 城市搜索](https://open-meteo.com/en/docs/geocoding-api) 和 [当前天气](https://open-meteo.com/en/docs)，非商用免费接口不需要 Key。两项实际调用和重启验证见[运行证据](docs/csc207-review.md#d-verification)。本程序将天气代码分组并将温度四舍五入显示；使用 [Open-Meteo 天气数据](https://open-meteo.com/)（[许可证](https://open-meteo.com/en/licence)）和 [GeoNames 地名数据](https://www.geonames.org/)。

## 领域实体与本地文件

- `Task`：`id`、`title`、`completed`；`setTitle(String)` 拒绝空标题，`setCompleted(boolean)` 更新完成状态。
- `FocusSession`：`id`、`durationSeconds`、`completedAt`；`getId()`、`getDurationSeconds()`、`getCompletedAt()` 用于保存和显示已完成场次。
- `Companion`：`userName`、`progress` 和 `processedIds`；`withUserName(String)` 和 `completed(String)` 产生新快照，对重复 ID 不加分。
- `WeatherCity` 保存名字、地区、国家、经纬度并验证其范围；`WeatherReading` 保存独立于服务商代码的天气类别和有限的摄氏度数值。[完整实体表](README.md#domain-entities)。

| 内容 | 共享窗口默认保存位置 |
| --- | --- |
| 待办（标题、ID、完成状态） | `~/.lofi-companion/tasks.json` |
| 专注历史 | `~/.lofi-companion/focus_sessions.txt` |
| Luna 显示名、进度、已奖励 ID | `~/.lofi-companion/companion.properties` |
| WAV 导入路径和当前选择 | `~/.lofi-playlist.txt` |
| 已选城市及坐标（不缓存天气） | `~/.lofi-companion/weather-city.properties` |

## 运行与范围

首次使用时，输入自己的显示名称，搜索并选中城市后点击 **Enter study room** 保存；网络不可用时可点击 **Set city later** 保存名字并进入，已有城市不会被清空。之后可在 Settings 修改名字和城市。重开时恢复已保存的信息并异步获取当前天气，查询失败时显示提示并使用多云背景。点击 Luna 或用键盘聚焦后按空格可互动。

房间背景和 Luna 图片由团队提供并使用 AI 辅助生成，窗外城市图案仅作装饰，不代表所选城市的真实地标。[素材说明](docs/art-assets.md)。

macOS/Linux 使用 Java 11 启动共享窗口：

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 11)
sh ./mvnw -B -ntp package -DskipTests dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/runtime-classpath.txt
"$JAVA_HOME/bin/java" -cp "target/classes:$(cat target/runtime-classpath.txt)" app.LoFiCompanionApp
```


- 工程代码和测试使用 Java 11。Windows 运行 `.\mvnw.cmd -B -ntp -Djava.awt.headless=true verify checkstyle:check`，macOS/Linux 运行 `sh ./mvnw -B -ntp -Djava.awt.headless=true verify checkstyle:check`。IntelliJ 导入 `pom.xml`，运行 `app.LoFiCompanionApp`。桌面与联网测试另行运行，见[英文运行说明](README.md#build-and-run)。
- 读不到待办、专注历史或 Luna 的存档时，会提示并保留原文件；天气和其他可用功能不受影响。首版不含应用内流媒体、未结束计时恢复、动态背景、天气预报、账号、云同步或多用户。

### 在线搜歌和试听

- 打开 **Playlist → iTunes Search**，输入歌名或歌手查询。选中结果后点 **Play**，不用打开浏览器。
- 点 **Stop**、切换歌曲或标签、关闭选歌窗口，都会停止试听。进度条只显示实播时间和片段总长。没有试听的结果会禁用播放按钮。
- iTunes Store 链接只在来源说明区，不作为播放操作。试听不写盘、不循环，也不加入本地歌单；**Local WAV** 仍可导入和播放。
  开始试听时，正在播放的本地 WAV 会暂停。

#### API 到应用的流程

1. `ITunesCatalog` 用 Java 发 HTTPS 请求到 [iTunes Search API](https://performance-partners.apple.com/search-api)。
   搜加拿大曲库不需要 API 密钥或用户登录。
2. 读取搜索响应中的歌名、歌手、歌曲页面和可选的 `previewUrl`，交给选歌列表。
3. 点击 **Play** 后，`CatalogSearchPanel` 从后台线程请求试听流。
   `AacPreviewPlayer` 用 Maven 引入的 JAAD 把 AAC 一帧一帧解码为 PCM，再交给 Java Sound 播放。
4. 停止会主动关闭音频输出并结束流；当前输出释放后才允许下一段试听。真实接口测试验证搜索及解码，不通过扬声器出声。
