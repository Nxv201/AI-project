# Droid-Team

Bộ agents, skills và workflows cho [Claude Code](https://claude.com/claude-code), chuyên cho phát triển app Android bằng Kotlin và Jetpack Compose.
Lấy cảm hứng từ [EM-Team](https://github.com/nv-minh/Engineer-team) (xem [NOTICE.md](NOTICE.md)). Kế hoạch đầy đủ: [docs/PLAN.md](docs/PLAN.md).

**Mới dùng lần đầu?** Đọc [docs/HOW-TO-USE.md](docs/HOW-TO-USE.md): hướng dẫn từng bước qua ví dụ app [FundMate](apps/fundmate/) (tài chính cá nhân + quỹ nhóm).

**Học CI/CD:** [docs/CI-CD-GUIDE.md](docs/CI-CD-GUIDE.md) giải thích workflow GitHub Actions của FundMate và cách tự đặt quy tắc.

**Ký APK release:** [docs/APK-SIGNING-GUIDE.md](docs/APK-SIGNING-GUIDE.md) hướng dẫn tạo keystore, thêm GitHub Secrets để CI xuất APK đã ký, cài đè bản cũ mà không mất dữ liệu.

## Cài đặt

```bash
git clone https://github.com/Nxv201/AI-project droid-team && cd droid-team
bash install.sh                                        # cài cho mọi project (~/.claude)
bash install.sh --project ~/code/my-app                # chỉ cho một project (<project>/.claude)
bash install.sh --project ~/code/my-app --with-git-hooks  # thêm git pre-commit hook
bash install.sh --uninstall [--project <path>]         # gỡ những gì đã cài
```

Installer không ghi đè file cùng tên mà nó không tự cài.

## Có gì bên trong

**Workflows (slash commands)**

| Lệnh | Việc |
|---|---|
| `/droid-new-feature <mô tả>` | Spec → kế hoạch → làm theo test-first → review |
| `/droid-bug-fix <bug>` | Tìm nguyên nhân gốc → test tái hiện → sửa → review |
| `/droid-release <version> [track]` | Tăng version, build AAB, smoke test, chuẩn bị đẩy lên Play (hỏi trước khi upload) |
| `/droid-project-setup [new\|audit]` | Dựng hoặc kiểm tra nền tảng project: module, version catalog, Hilt, Room, lint, CI |

**Agents** (`.claude/agents/`): `android-architect`, `android-planner`, `compose-ui-expert`, `android-test-engineer`, `android-code-reviewer`, `android-debugger`, `release-engineer`.

**Skills** (`.claude/skills/`): `android-architecture`, `jetpack-compose`, `kotlin-coroutines-flow`, `hilt-di`, `room-database`, `android-testing`, `gradle-build`, `play-release`.

**Git hook** (`hooks/pre-commit`): khi commit file `.kt/.kts/.xml/.toml`, chạy `spotlessCheck` hoặc `ktlintCheck`, `detekt` (nếu có) và `testDebugUnitTest`.

## Stack mặc định

Kotlin, Jetpack Compose + Material 3, MVVM/UDF, Hilt, Room, DataStore, coroutines + Flow, Gradle Kotlin DSL + version catalog, JUnit/Turbine/Compose UI test/Robolectric, Android Lint + detekt + ktlint.
Các skill không ghi cứng số phiên bản (AGP, Kotlin, Compose BOM...) và yêu cầu tra phiên bản ổn định mới nhất khi dùng.

## Phát triển

```bash
bash scripts/validate.sh   # kiểm tra frontmatter và tham chiếu giữa agents/skills/commands
```

Định dạng dùng thẳng của Claude Code: agents là `.claude/agents/<name>.md` (frontmatter `name`, `description`, `tools`), skills là `.claude/skills/<name>/SKILL.md`, workflows là `.claude/commands/<name>.md`.
