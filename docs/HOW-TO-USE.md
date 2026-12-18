# Cách dùng Droid-Team (học qua ví dụ app FundMate)

Tài liệu này ghi lại đúng các bước đã dùng để làm app **FundMate** (quản lý tài chính cá nhân + quỹ nhóm, ở `apps/fundmate/`).
Lần sau làm app hoặc tính năng khác, bạn lặp lại các bước này.

## 0. Chuẩn bị (một lần)

1. Cài Droid-Team vào project của bạn (hoặc làm việc ngay trong repo này, vì `.claude/` đã có sẵn):
   ```bash
   bash install.sh --project ~/code/my-app
   ```
2. Mở Claude Code trong thư mục project. Gõ `/` sẽ thấy các lệnh `droid-*`.
3. Cần JDK 17+ và Android SDK (Android Studio có sẵn). Nếu không build được trên máy, cứ để GitHub Actions build (xem bước 5).

## Bức tranh chung

| Bạn muốn | Gõ | Bên trong nó làm gì |
|---|---|---|
| Bắt đầu app mới hoặc kiểm tra nền tảng | `/droid-project-setup new <tên app>` | Agent `android-architect` viết `docs/architecture.md`, tra phiên bản mới nhất, dựng Gradle, Hilt, Room, lint, CI |
| Làm một tính năng | `/droid-new-feature <mô tả>` | Định nghĩa → (kiến trúc nếu cần) → `android-planner` viết kế hoạch → code test-first → `android-code-reviewer` review |
| Sửa lỗi | `/droid-bug-fix <mô tả lỗi>` | `android-debugger` tìm nguyên nhân gốc, viết test tái hiện, rồi sửa |
| Phát hành | `/droid-release 1.0.0 internal` | `release-engineer` tăng version, build AAB, chuẩn bị lên Play (hỏi trước khi upload) |

Agent cũng gọi riêng được, ví dụ: *"Dùng agent compose-ui-expert để làm lại màn hình thêm khoản cho đẹp hơn"*.
Skill (`jetpack-compose`, `room-database`, `hilt-di`...) Claude tự đọc khi cần, bạn không phải gọi.

## 1. Viết ý tưởng sản phẩm (trước mọi lệnh)

Viết vài dòng: vấn đề, người dùng, phạm vi MVP, quyết định quan trọng. Với FundMate là `apps/fundmate/docs/SPEC.md`.
Mẹo: nói với Claude *"Viết spec và phạm vi MVP cho app ..., hỏi tôi những quyết định sản phẩm quan trọng"*.
Với FundMate, quyết định đã chọn: **lưu trên máy trước (local-first)**, tiền VND, vai trò Thủ quỹ/Thành viên.

## 2. Dựng nền tảng: `/droid-project-setup`

Đã gõ:
```
/droid-project-setup new apps/fundmate (FundMate: personal + group fund finance app, spec at apps/fundmate/docs/SPEC.md)
```
Kết quả:
- `android-architect` viết `apps/fundmate/docs/architecture.md`: một module `:app` chia package theo feature, khi nào nên tách module, các bảng Room, luồng dữ liệu, đánh đổi.
- Version catalog `gradle/libs.versions.toml` với phiên bản ổn định mới nhất (tra lúc dựng), Hilt + KSP, Room xuất schema, Compose + Material 3, Navigation type-safe.
- Chất lượng: Android Lint (cảnh báo = lỗi), detekt, Spotless + ktlint. CI: `.github/workflows/fundmate.yml`.

Bạn nên đọc kỹ `architecture.md` mục "Quyết định và đánh đổi" và "Câu hỏi mở", rồi trả lời các câu hỏi mở.

## 3. Làm tính năng: `/droid-new-feature`

Đã gõ:
```
/droid-new-feature FundMate slice 1: personal ledger (add income/expense with amount, category, note, date; list; this month's balance; delete) in apps/fundmate
```
Các chặng (mỗi chặng có "cổng", không qua thì không đi tiếp):
1. **Define**: tiêu chí chấp nhận dạng Given/When/Then (AC1...AC5).
2. **Design**: chỉ gọi `android-architect` nếu thêm module, nguồn dữ liệu hoặc đổi navigation.
3. **Plan**: `android-planner` viết `apps/fundmate/docs/plans/2026-12-17-personal-ledger.md`, 8 việc, mỗi việc có lệnh kiểm tra.
4. **Build**: mỗi việc: viết test trước, code tối thiểu cho test qua, chạy kiểm tra, đánh dấu `[x]`, commit.
5. **Verify**: cài app lên máy/emulator, đi qua từng AC.
6. **Review**: `android-code-reviewer` đọc diff; sửa hết Blocker và Should fix.
7. **Report**: tóm tắt thay đổi, test, lệnh đã chạy.

Mẹo:
- Chia tính năng lớn thành "lát cắt" nhỏ (slice), mỗi lát một lần `/droid-new-feature`, một PR.
- Nếu Claude hỏi câu hỏi mở ở chặng Define, trả lời luôn; không trả lời thì nó chọn mặc định và ghi lại trong kế hoạch.

## 4. Lệnh hằng ngày (chạy trong `apps/fundmate`)

```bash
./gradlew assembleDebug          # build APK debug: app/build/outputs/apk/debug/
./gradlew installDebug           # cài lên máy/emulator đang cắm
./gradlew testDebugUnitTest      # chạy unit test (cả Room và Compose qua Robolectric)
./gradlew lint detekt spotlessCheck   # kiểm tra chất lượng
./gradlew spotlessApply          # tự sửa format
```

## 5. Để GitHub Actions build

Mỗi PR có thay đổi trong `apps/fundmate/` sẽ chạy workflow **fundmate**: spotless, detekt, build, unit test, lint.
Xem ở tab *Checks* của PR. Nếu đỏ, mở log hoặc tải artifact `reports`, rồi nói với Claude:
*"CI của PR #N lỗi, dùng /droid-bug-fix để sửa"* (hoặc dán log vào).

Muốn hiểu workflow này được viết thế nào và tự tạo quy tắc CI/CD (khi nào chạy, khi nào xuất APK, chặn merge khi CI đỏ): đọc [CI-CD-GUIDE.md](CI-CD-GUIDE.md).

Muốn APK cài đè bản cũ mà giữ dữ liệu, CI phải ký bản release bằng keystore cố định của bạn: làm theo [APK-SIGNING-GUIDE.md](APK-SIGNING-GUIDE.md).

## 6. Ví dụ thứ hai: quỹ nhóm (lát cắt 2)

Đã gõ (gộp nhóm, đóng quỹ, chi nhóm, số dư thành viên vào một lần):
```
/droid-new-feature FundMate slice 2: groups, shared fund, contributions and group expenses, member balances
```
Điểm mới so với lát cắt 1:
- **Define** có 9 tiêu chí, gồm ví dụ trong spec (quỹ 800.000đ, chi 300.000đ cho 3 người) và quy tắc chia lẻ (100.000đ / 3 = 33.334 + 33.333 + 33.333).
- **Design**: thiết kế bảng đã có sẵn trong `architecture.md` từ bước setup, nên không gọi lại `android-architect`.
- **Plan**: `apps/fundmate/docs/plans/2026-12-17-group-fund.md`. Đọc phần "Câu hỏi mở": mỗi câu có một mặc định, bạn muốn khác thì nói.
- **Đổi database** (Room v1 → v2): dùng `AutoMigration` và có `MigrationTest` để chắc dữ liệu sổ cá nhân cũ không mất. File `app/schemas/.../2.json` phải được commit.
- **Build** chạy trên GitHub Actions (bạn yêu cầu), xem tab *Checks* của PR.

## 7. Ví dụ thứ ba: khách vãng lai (lát cắt 3)

Ý tưởng mới từ người dùng: buổi chơi có khách không phải thành viên. Đã gõ:
```
/droid-new-feature FundMate: guests in a group expense session (any number, name only, guest share paid into the fund)
```
- **Plan**: `apps/fundmate/docs/plans/2026-12-17-guests.md` (8 tiêu chí, 6 việc).
- **Đổi database** lần hai (v2 → v3): chỉ thêm bảng `guest_payments`, nên `AutoMigration` tự làm; `MigrationTest` thêm ca 2 → 3.
- Bài học từ PR #3: **chờ CI xanh rồi mới merge**. PR #3 merge khi CI còn chạy và bị đỏ, phải sửa ở PR #4.

## 8. Ví dụ thứ tư: chia sẻ báo cáo quỹ

Chọn từ danh sách "Gợi ý việc tiếp theo" vì đây là nhu cầu riêng của quỹ nhóm (thủ quỹ báo cáo cho cả nhóm). Đã gõ:
```
/droid-new-feature FundMate: export a group's fund report to share in Zalo (text)
```
- **Define**: chốt báo cáo là văn bản thuần (dán được vào Zalo, Messenger), gồm quỹ, số dư từng người, 10 khoản gần nhất.
- **Design**: không cần `android-architect` vì không thêm module, database hay màn hình mới. Chỉ thêm một nút trên màn hình nhóm.
- **Plan**: `apps/fundmate/docs/plans/2026-12-17-fund-report.md` (5 tiêu chí, 4 việc).
- **Build test-first**: viết `FundReportFormatterTest` trước (chạy bằng Robolectric để đọc chuỗi tiếng Việt trong `strings.xml`), rồi mới viết `FundReportFormatter`.
- Mở bảng chia sẻ bằng `Intent.ACTION_SEND`: không cần xin quyền, người dùng tự chọn Zalo hay app khác.

## 9. Ví dụ thứ năm: làm theo một SPEC có sẵn (phần cá nhân, đợt 1)

Bạn đưa một SPEC "App quản lý tài chính cá nhân" đã duyệt (4 đợt, có tiêu chí Given/When/Then). Cách dùng Droid-Team với SPEC có sẵn:
- **Define**: không viết lại câu chuyện người dùng mà **gộp SPEC vào** `apps/fundmate/docs/SPEC.md` (mục "Phần cá nhân: các đợt phát hành"). Tiêu chí của SPEC dùng nguyên văn làm test.
- **Plan**: `apps/fundmate/docs/plans/2026-12-17-personal-release-1.md`, ghi rõ cái gì đã có sẵn và cái gì phải làm: sửa giao dịch, danh mục tự thêm, chi theo danh mục, chọn tháng, sao lưu.
- **Design**: đổi database lần ba (v3 → v4, thêm bảng `categories`). Danh mục có sẵn vẫn nằm trong code để tên đổi theo `strings.xml`.
- **Sao lưu** là phần cần cẩn thận nhất: kiểm tra cả file trước, rồi xoá và ghi lại trong **một transaction**. File hỏng ở bất kỳ đâu thì rollback, dữ liệu cũ còn nguyên (`BackupRepositoryTest` thử 9 kiểu file hỏng).
- Mỗi đợt một PR. **Đợt 2** (ngân sách, cảnh báo): plan `apps/fundmate/docs/plans/2026-12-17-personal-release-2.md`, database v4 → v5 (bảng `budgets`), file sao lưu lên phiên bản 2 nhưng vẫn đọc được file của đợt 1 (tiêu chí 8.2).
- **Đợt 3** (nợ, cho vay): SPEC chỉ có một dòng, nên bước **Define** phải tự viết tiêu chí (AC9-AC12) vào plan `apps/fundmate/docs/plans/2026-12-17-personal-release-3.md` và để bạn duyệt khi review. Thiết kế dùng lại phép tính số dư của quỹ nhóm, nên tab Nợ và màn nhóm luôn ra cùng một số.
- **Đợt 4** (mục tiêu tiết kiệm): cũng tự viết tiêu chí (AC13-AC16) trong `apps/fundmate/docs/plans/2026-12-17-personal-release-4.md`. Mỗi đợt thêm bảng mới nên database lên một phiên bản (v7) và file sao lưu cũng lên một phiên bản (4), nhưng file cũ vẫn nhập được.
- **Nguồn tiền (ví), đợt V1**: người dùng tự sửa tài liệu thiết kế rồi nói "go", nên tiêu chí AC17-AC25 lấy từ tài liệu đó (`apps/fundmate/docs/plans/2026-12-18-wallets-1.md`). Thêm cột vào bảng cũ có khoá ngoại nên database v8 cần migration viết tay (`MIGRATION_7_8`) thay vì AutoMigration.

## 10. Chạy thử app

### Cách nhanh nhất: cài file APK lên điện thoại Android

1. Vào https://github.com/Nxv201/AI-project/actions/workflows/fundmate.yml, bấm vào lần chạy mới nhất có dấu ✓ xanh của nhánh `main`.
   File APK chỉ được tạo sau khi PR đã merge vào `main` (hoặc khi bấm **Run workflow**); CI của PR chỉ kiểm tra build, test, lint.
   (Muốn có bản mới ngay: bấm **Run workflow**, chọn `main`, chờ khoảng 6 phút.)
2. Kéo xuống phần **Artifacts**, tải `fundmate-debug-apk` (file .zip), giải nén ra `app-debug.apk`.
3. Chép `app-debug.apk` sang điện thoại (Zalo/Drive/cáp USB), mở file đó.
4. Điện thoại hỏi "cài ứng dụng không rõ nguồn gốc" thì cho phép ứng dụng đang mở file (Files, Zalo, Chrome...) được cài.
5. Mở app **FundMate**. Cần Android 8.0 trở lên.

Bản debug chỉ để thử, không lên Play Store. Cài bản mới đè lên bản cũ thì dữ liệu vẫn giữ (app tự nâng cấp database).
Nếu Android báo "xung đột chữ ký" khi cài đè: gỡ app cũ rồi cài lại (mỗi máy build ký debug khác nhau; cách này sẽ xoá dữ liệu thử).

### Cách 2: Android Studio trên Windows (có máy ảo)

1. Cài [Android Studio](https://developer.android.com/studio) (bản ổn định mới nhất).
2. `git clone https://github.com/Nxv201/AI-project`, rồi trong Android Studio chọn **File → Open** và mở thư mục `AI-project/apps/fundmate` (không mở thư mục gốc).
3. Chờ Gradle sync xong. Nếu báo thiếu SDK, bấm link cài `Android SDK Platform 37.2` mà Android Studio gợi ý.
4. **Device Manager → Create Virtual Device** (ví dụ Pixel, hệ điều hành mới nhất), rồi bấm ▶ **Run 'app'**.
5. Muốn chạy trên điện thoại thật: bật **Tùy chọn nhà phát triển → Gỡ lỗi USB**, cắm cáp, chọn máy ở thanh trên rồi bấm ▶.

Dòng lệnh (trong `apps/fundmate`): `gradlew.bat installDebug` khi điện thoại/máy ảo đang kết nối.

## 11. Gợi ý việc tiếp theo

```
/droid-new-feature FundMate: edit a group contribution or group expense
/droid-new-feature FundMate: share the fund report as an image
/droid-new-feature FundMate: due dates and reminders for debts
/droid-bug-fix <mô tả lỗi bạn gặp khi dùng thử APK>
```
APK debug: xem mục 10.
