# 内置测试插件签名密钥

`test-plugins-v2.jks` 只用于给 `app/src/main/assets/test_plugins/` 下的示例与模板插件签名。

- 它不是应用发布密钥，也不是官方插件信任锚点。
- 导入这些模板时，宿主会按「未知签名」弹出一次信任确认，这是预期行为。
- 旧的 `test-plugins.jks` 已停用，仅作备份保留。

## 密钥信息

| 项目 | 值 |
|------|-----|
| 文件 | `tools/test-keys/test-plugins-v2.jks` |
| 别名 | `uitest` |
| 证书主题 | `O=UIN Tool, CN=UIN Tool Test Plugins` |
| 存储口令 | `uintooltest` |
| 密钥口令 | `uintooltest` |

## 重新签名

内容修改后先把插件目录重新打成 TPK，再执行：

```sh
jarsigner -keystore tools/test-keys/test-plugins-v2.jks \
  -storepass uintooltest -keypass uintooltest \
  -sigalg SHA256withRSA -digestalg SHA-256 -sigfile UIN-TEST \
  app/src/main/assets/test_plugins/NAME.tpk uitest
```

也可以直接运行：

```sh
sh tools/sign-test-plugins.sh
```

该脚本只负责给现有 TPK 重新签名，不会重新打包目录内容。
