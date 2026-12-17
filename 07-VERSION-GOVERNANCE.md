# 07-VERSION-GOVERNANCE.md — GitHub、版本及发布管理规范

> **最高约束：每次发布动作都必须用户在当轮明确授权。已因擅自发版被强烈不满多次。**

## 1. 版本号规则

- `versionName`：语义化（0.1.6），`versionCode` 递增整数（6）
- 两者同步修改，改完编译确认 BuildConfig 一致
- **未经用户明确说"升级版本 X"，不得自行改版本号**

## 2. 发布流程（仅用户授权后执行）

按顺序，每步留证据：

1. 升 `build.gradle.kts` 的 versionCode / versionName
2. `gradle clean assembleDebug`，确认产物大小 + BuildConfig 版本
3. `git add -A` + `git commit -m "vX.Y.Z: 变更摘要"`
4. `git tag -a vX.Y.Z -m "..."`
5. `git push origin main` + `git push origin vX.Y.Z`
6. `gh release create vX.Y.Z --title "XR vX.Y.Z" --notes-file <notes> --target main <apk>`
7. `gh release view` 确认 asset 字节数与本地一致、state=uploaded
8. 清理旧 release（见 09）
9. 验证旧 apk 直链 HTTP 404

## 3. GitHub 凭据

- 凭证存在 `~/.git-credentials`（credential.helper=store），从中提取 token 设 `GH_TOKEN` 给 gh CLI
- gh 未登录时用 token 方式，不改全局 git 配置

## 4. 历史发布记录

| 版本 | commit | tag | Release | 状态 |
|---|---|---|---|---|
| v0.1.1 | — | v0.1.1 | 已删除 | 历史 tag 保留 |
| v0.1.3 | — | v0.1.3 | 已删除 | 历史 tag 保留 |
| v0.1.4 | — | v0.1.4 | 已删除 | 历史 tag 保留 |
| v0.1.5 | 2d33ee1 | v0.1.5 | 已删除 | tag 保留，直链 404 |
| **v0.1.6** | c6eaa66 | v0.1.6 | 现行 | Latest |

## 5. 发布报告

每次发布按 `RELEASE-REPORT-vX.Y.Z.md` 模板写报告，含：发布摘要、版本治理、变更内容、验收状态（已验证/未验证）、备份清理、遗留问题。报告可新增文件但**是否提交进 git 需用户决定**。

## 6. 红线

- 不得在用户没授权时 commit / tag / push / release
- 不得擅自删 tag（只删 release）
- 不得虚报发布成功——必须 gh release view 确认
