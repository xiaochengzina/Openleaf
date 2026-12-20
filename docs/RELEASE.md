# 发布构建

## 一条命令

```
./gradlew :app:assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`。

## 签名

密钥**不入库**。`app/build.gradle.kts` 按下面的顺序取值：`local.properties` 里的键，
或同名环境变量（点换成下划线、大写）。

```properties
# local.properties（已在 .gitignore 中）
OPENLEAF_KEYSTORE=D:/Dev/openleaf-keystore/release.keystore
OPENLEAF_KEYSTORE_PASSWORD=…
OPENLEAF_KEY_ALIAS=openleaf
OPENLEAF_KEY_PASSWORD=…
```

没有配这几项时，release 仍能构建成功，只是**不签名**——CI 上就该这样，
避免把密钥塞进流水线。

首次发布本机已有密钥：`D:/Dev/openleaf-keystore/release.keystore`（alias `openleaf`，
RSA 2048，有效期 30 年）。签名证书 SHA-256：

```
79e255fc5a7097b184651fcb0e38ea8f6b9375240ca9ee419801b4215e09724b
```

> **必须自己备份这个 keystore。** Android 按签名认应用：换密钥就只能卸载重装，
> 老用户的书架、进度、书签全部拿不回来。它不在仓库里，也不在任何同步目录里。

## 已实测

| 项 | 结果 |
|---|---|
| 体积 | release 4.74 MB（debug 67 MB，R8 + 资源收缩 + 无调试信息） |
| 签名 | `apksigner verify --print-certs` 通过，Signer #1 即上面那张证书 |
| 安装后首次运行 | SAF 选 `MHTEST` → 允许 → 书架出现 4 部（zip / pdf / 目录 / 横图） |
| 详情页 | 封面、`共2章`、`开始阅读` 正常（Room + Coil 在 R8 下没被裁坏） |
| 垂直模式 | 点 3 下进下一页（每页内容高 2880px > 视口 1038px），左点回退 |
| 水平模式 | 滑动 `1/8 -> 2/8`；双击放大后页码不变；单击复位 |

## 发版前还需要人工做的

- 换 `versionCode` / `versionName`（`app/build.gradle.kts`）。
- 应用图标目前只有矢量 `ic_launcher.xml`，缺 `mipmap-*` 各密度位图与自适应图标的背景层。
- README 的截图。
