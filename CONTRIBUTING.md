# Contributing to HydraSU

感谢关注并参与 HydraSU 开发与测试。为保证代码质量、兼容稳定性与隐私安全，提交 Pull Request 或 Issue 前请参考以下规范：

## 一、分支与提交流程

- 主线开发分支为 **`dev`**；请在本地基于 `dev` 创建特性分支或清晰原子提交。
- 纯文档、社区配置目录、工作流说明等不涉及 Android/Rust/Kernel 代码的提交，请在 commit message 标题末尾附加 `[skip ci]`，避免无意义消耗构建资源。

## 二、提交前必跑检查

在提交修改前，建议至少运行以下本地检查：

```bash
python scripts/regression_check.py
```

该脚本覆盖：
- Standalone Console v3.4 压缩包完整性、LF 换行与 `sh -n` 语法检查
- `www/cgi-bin/hydra` 模拟 CGI 接口冒烟测试（鉴权拦截、状态、模块列表、WebUI Bridge 自动注入）
- `community/demo-module` 脚本与清单校验
- `.kpm` ELF64 元数据解析契约测试
- 管理器 `values/strings.xml` 与 `values-zh-rCN/strings.xml` 键 parity 与格式化占位符一致性校验
- `scripts/notify_release.py` 语法编译校验

如仅修改仓库根目录文档或 JSON 目录，亦请确认 JSON 文件可被标准库 `json` 正常解析。

## 三、UI 与文案规范

- 遵守项目既定视觉规则：中性灰/石板灰对比层次，规范间距（`4 / 8 / 12 / 16 / 24 / 32 dp`）与圆角，禁止渐变、发光与彩色阴影。
- 所有新增用户可见文案必须同步写入 `manager/app/src/main/res/values/strings.xml`（英文）与 `values-zh-rCN/strings.xml`（简体中文），禁止在 `onClick` / `scope.launch` 等非 `@Composable` 作用域调用 `stringResource()`（请改用 `context.getString()`）。
- 界面和官方文档文案不使用表情符号或感叹号。

## 四、Issue 与社区配置投稿

- 反馈设备兼容性请使用 **Device Compatibility Report** 模板，并优先使用管理器内 `Hydra` 页「复制脱敏诊断报告」生成的 Markdown 内容。
- 分享隐藏配置方案请使用 **Community Stealth Preset** 模板，确认 JSON 符合 `hydrasu-stealth-v1` schema 且不包含任何访问密钥或私人路径。

## 五、安全与凭据红线

- 严禁将任何个人令牌、Token、Cookie、签名密钥或 `.env.notify.local` 文件写入提交历史或日志。
