# 09-BACKUP-CLEANUP-POLICY.md — 备份恢复及冗余清理规范

> 用途：定义 XR 的清理对象、保留项、以及"删什么不删什么"的红线。

## 1. 清理原则

- **删 Release 不删 git tag**：tag 是历史记录，release 是分发入口
- **删重复资产不删单独数据源**：同一份数据只保留一处权威来源
- **过程产物入 .gitignore，不进 git**
- 任何删除动作在用户授权范围内执行；删后必须验证结果

## 2. 已执行的清理（v0.1.5 / v0.1.6）

| 对象 | 动作 | 验证 |
|---|---|---|
| Release v0.1.1 / v0.1.3 / v0.1.4 | 删除 release，保留 tag | 直链 404 |
| Release v0.1.5 | 删除 release，保留 tag | 直链 HTTP 404 |
| 重复 rootfs（3 份 × 28.55MB） | 只保留 app assets 一份，删根目录 assets/engine 与 res/raw | APK 75MB → 46.1MB |
| 候选图标稿 / 一次性探索脚本 | 加入 .gitignore | git status 干净 |
| proot 调试残留 / 死函数 | 删除 | 编译通过 |

## 3. 备份与恢复

- **git 是唯一权威备份**：所有源码与资产在 `kalom5760-art/XR` 的 main + tags
- 本地 `tools/`（gradle）不入 git，环境重建按 04 获取
- 恢复流程：`git clone` → 按 04 搭工作台 → 验证编译
- 引擎资产（28.55MB rootfs + proroot .so）已入库，不需要单独备份

## 4. 红线

- 不删 git tag（历史）
- 不删 LICENSE / 品牌定稿图标 / Core 源码
- 不在未授权时删任何 release
- 删重复资产前确认"代码实际读的是哪一份"（本次确认代码读 app assets，才删其他两份）

## 5. 发布后清理 checklist

1. `gh release list` 确认只剩当前版本
2. 旧 apk 直链 HTTP 404
3. 本地产物与 GitHub asset 字节数一致
4. `git status` 干净（除用户决定不提交的报告类文件）
