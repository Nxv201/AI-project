# Kế hoạch: Droid-Team (bộ agent/skill/workflow cho phát triển Android)

Droid-Team là bộ agents, skills và workflows cho Claude Code, chuyên cho phát triển app Android.
Ý tưởng lấy cảm hứng từ [EM-Team](https://github.com/nv-minh/Engineer-team) (giấy phép MIT).

## Giả định (sửa nếu sai)

| Chủ đề | Giả định |
|---|---|
| Ngôn ngữ | Kotlin (không hỗ trợ Java cho code mới) |
| UI | Jetpack Compose + Material 3 (XML/View chỉ khi bảo trì code cũ) |
| Kiến trúc | MVVM / UDF, theo hướng dẫn "Guide to app architecture" của Google |
| DI / dữ liệu | Hilt, Room, DataStore, Retrofit hoặc Ktor, Kotlin coroutines + Flow |
| Build | Gradle Kotlin DSL + version catalog (`libs.versions.toml`) |
| Test | JUnit + Turbine + MockK/fakes, Compose UI test, Espresso khi cần, Robolectric |
| Chất lượng | Android Lint, detekt, ktlint (qua Spotless hoặc plugin riêng) |
| Phát hành | AAB ký bằng Play App Signing, Gradle Play Publisher hoặc fastlane |
| Nơi lưu | repo `Nxv201/AI-project` |

## Khảo sát EM-Team

EM-Team v5: khoảng 36 agents, 86 skills, 27 workflows, git hooks, lệnh shell và `install.sh`.
Gần như toàn bộ là markdown, có frontmatter riêng ("Hermes protocol") và wrapper `/em-agent:*`, `/em-wf:*`, `/em-skill:*`.

Nhận xét:
- Định dạng riêng của EM-Team (Hermes blocks, schema JSON trong frontmatter, wrapper sinh bởi install.sh) là lớp thêm vào trên Claude Code.
  Claude Code nay đã hỗ trợ sẵn subagents (`.claude/agents/`), skills (`.claude/skills/<name>/SKILL.md`) và slash commands (`.claude/commands/`).
  Droid-Team dùng thẳng các định dạng gốc này, nên không cần wrapper hay bước sinh lệnh.
- `install.sh` của EM-Team chép từ `.claude/skills/` nhưng thư mục này không có trong repo, nên phần tạo lệnh có thể không chạy. Ta không kế thừa cách đó.
- Hooks hiện chỉ kiểm tra file `ts/js/py/go/rs`, không có Kotlin/Gradle.
- Phần Android hiện có rất mỏng: một agent `mobile-expert` đa nền tảng và một skill `android-kotlin`.

## Giữ, sửa, thay

| EM-Team | Droid-Team | Ghi chú |
|---|---|---|
| Iron Laws, Builder Ethos, status DONE/BLOCKED | **Giữ ý tưởng**, viết lại ngắn | `CLAUDE.md` của repo đích |
| planner, executor, verifier, debugger, code-reviewer, security-reviewer | **Sửa** cho Android | planner, debugger, code-reviewer đã có trong khung |
| architect | **Sửa** thành `android-architect` | module hoá, layer, DI |
| frontend/react/vue-expert, ui-auditor | **Thay** bằng `compose-ui-expert` | Compose, Material 3, a11y, recomposition |
| test-engineer, playwright-setup | **Thay** bằng `android-test-engineer` | JUnit, Turbine, Compose test, Espresso, Robolectric |
| devops-expert, ship/deployment workflow | **Thay** bằng `release-engineer` + `/release` | AAB, signing, Play tracks, staged rollout |
| performance-auditor | **Sửa** (giai đoạn 2) | Baseline Profiles, Macrobenchmark, R8, startup, jank |
| security-reviewer | **Sửa** (giai đoạn 2) | permissions, exported components, Keystore, network security config |
| skills backend/web/devops/db (nest, spring, k8s, postgres…) | **Bỏ** | không liên quan Android |
| skills product (PRD, JTBD, brainstorming…) | **Có thể giữ** sau | không phụ thuộc nền tảng |
| hooks pre-commit | **Thay** | chạy spotless/ktlint, detekt, lint, unit test cho file `.kt/.kts` |
| `install.sh` | **Viết lại** | chép vào `~/.claude` hoặc `.claude` của một project; lệnh có tiền tố `droid-`, gỡ cài đặt bằng manifest |

## Giai đoạn

1. **Khung (PR này)**: 7 agents, 8 skills, 4 workflows, git pre-commit hook, `install.sh`, `scripts/validate.sh`.
2. **Bổ sung chất lượng**: `android-security-reviewer`, `android-performance-auditor`, skills cho Baseline Profiles, WorkManager, Navigation (type-safe), Paging 3, accessibility, R8/ProGuard.
3. **Mẫu dự án**: template project Compose + Hilt + Room đa module (`:app`, `:core:*`, `:feature:*`) và workflow `/new-app` sinh từ template.
4. **Tự động hoá**: Claude Code hooks (`PostToolUse` chạy spotless trên file `.kt` vừa sửa), GitHub Actions mẫu (build, test, lint, upload internal track).
5. **Kiểm thử bộ công cụ**: chạy các workflow trên một app mẫu, đo kết quả, chỉnh prompt.

## Bản quyền

EM-Team ghi "MIT License" trong `README.md` và `package.json` nhưng không có file `LICENSE` và không ghi tên chủ sở hữu.
Droid-Team viết mới nội dung, không chép nguyên văn file của EM-Team. Vẫn ghi công trong `NOTICE.md`.
Nếu sau này chép nguyên văn phần nào, cần giữ thông báo MIT kèm theo phần đó.
