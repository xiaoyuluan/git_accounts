# Git Multi Account

一个用于 IntelliJ IDEA 的 Git 多账号管理插件 MVP。

## 当前功能

- 在 `Git Accounts` 工具窗口中新增、编辑、删除 Git 账号
- 保存账号名称、Git 域名、用户名和密码/Token
- 密码/Token 使用 IDEA Password Safe 保存，不写入插件配置 XML
- 设置默认账号
- 从 Tools 菜单选择账号，并将用户名和密码/Token复制到剪贴板

## 运行

需要 JDK 21 和 Gradle：

```bash
gradle runIde
```

打包插件：

```bash
gradle buildPlugin
```

生成的 ZIP 位于 `build/distributions/`。

## 使用

1. 启动测试 IDEA 后打开右侧 `Git Accounts` 工具窗口。
2. 添加 GitHub、GitLab 或其他 Git 服务的账号/Token。
3. 在 Tools → Choose Git Account 中选择账号，凭据会复制到剪贴板。

当前版本先提供安全保存和账号选择。下一步可以接入 IDEA Git 认证流程，使 Git 的认证弹窗直接显示账号列表并自动填充。
