# Học CI/CD với GitHub Actions (ví dụ: app FundMate)

Tài liệu này giải thích cách repo này tự động **kiểm tra** mỗi Pull Request (CI) và **xuất file APK** sau khi merge (CD),
dùng file thật `.github/workflows/fundmate.yml` làm ví dụ. Đọc xong bạn tự viết được quy tắc tương tự cho project khác.

## 1. CI/CD là gì

- **CI (Continuous Integration)**: mỗi lần có code mới (PR), máy chủ tự build, chạy test và lint. Mục đích: phát hiện lỗi *trước* khi code vào nhánh chính.
- **CD (Continuous Delivery/Deployment)**: sau khi code đã vào nhánh chính, máy chủ tự đóng gói sản phẩm (ở đây là file APK) để dùng hoặc phát hành.

Quy tắc của FundMate:

| Khi nào | Làm gì |
|---|---|
| Mở hoặc cập nhật PR | Chỉ kiểm tra: format, detekt, build, unit test, lint. **Không** xuất APK |
| Merge vào `main` (push) | Kiểm tra như trên, **rồi** xuất APK thành artifact |
| Bấm **Run workflow** bằng tay | Như khi merge: kiểm tra + xuất APK |

Khi đã thêm Secret keystore, lần merge hoặc chạy tay còn xuất thêm APK release **đã ký** (`fundmate-release-apk`). Xem [APK-SIGNING-GUIDE.md](APK-SIGNING-GUIDE.md).

## 2. Cấu trúc một workflow

File workflow là YAML trong `.github/workflows/`. Ba phần chính:

```yaml
name: fundmate          # tên hiện ở tab Actions và ở danh sách Checks của PR
on: ...                 # KHI NÀO chạy (trigger)
jobs:                   # CHẠY GÌ
  build:                # tên job; cũng là tên "check" trên PR
    runs-on: ubuntu-latest   # máy ảo GitHub cấp (đã có sẵn Android SDK, JDK)
    steps: ...          # các bước chạy lần lượt; một bước lỗi thì các bước sau mặc định bị bỏ qua
```

## 3. Trigger: `pull_request`, `push`, `workflow_dispatch`

```yaml
on:
  push:
    branches: [main]
    paths: ['apps/fundmate/**', '.github/workflows/fundmate.yml']
  pull_request:
    paths: ['apps/fundmate/**', '.github/workflows/fundmate.yml']
  workflow_dispatch:
```

- `pull_request`: chạy khi mở PR hoặc push thêm commit vào PR. Kết quả hiện ở tab *Checks* của PR.
- `push` với `branches: [main]`: chạy khi có commit vào `main`. Merge một PR chính là một push vào `main`.
- `workflow_dispatch`: hiện nút **Run workflow** ở tab Actions để chạy bằng tay.
- `paths`: chỉ chạy khi có file trong các đường dẫn này thay đổi. Sửa tài liệu ở `docs/` sẽ không tốn một lần build Android 6 phút.

Tên nhánh phải đúng: repo này đổi nhánh mặc định từ `master` sang `main`, và workflow phải sửa `branches: [main]` theo, nếu không thì merge xong sẽ không có gì chạy.

## 4. Step chỉ chạy trong một số trường hợp: `if`

Đây là chỗ tạo ra quy tắc "PR chỉ kiểm tra, merge mới xuất APK":

```yaml
      - name: Build, test and lint
        run: ./gradlew spotlessCheck detekt assembleDebug testDebugUnitTest lint --continue

      - name: Upload debug APK
        if: success() && github.event_name != 'pull_request'
        uses: actions/upload-artifact@v4
        with:
          name: fundmate-debug-apk
          path: apps/fundmate/app/build/outputs/apk/debug/*.apk
          retention-days: 30

      - name: Upload reports
        if: failure()
        uses: actions/upload-artifact@v4
        with:
          name: reports
          path: apps/fundmate/app/build/reports/
```

- `github.event_name` cho biết trigger nào đang chạy: `pull_request`, `push` hoặc `workflow_dispatch`.
- `success()`: mọi bước trước đều qua. Nhờ vậy, không bao giờ xuất APK từ code đang lỗi.
- `failure()`: có bước trước lỗi. Lúc đó mới tải báo cáo lint/test lên để xem.
- Cách khác để làm cùng việc: tách thành 2 job (`check` và `package`), job `package` có `needs: check` và `if: github.event_name == 'push'`. Một job thì đơn giản hơn, hai job thì dễ đọc hơn khi workflow lớn.

## 5. Artifact: lấy file từ CI

`actions/upload-artifact` lưu file lại sau khi máy ảo bị xoá.
Tải về: tab **Actions** → chọn lần chạy → kéo xuống **Artifacts**. File tải về là `.zip`.
`retention-days` là số ngày GitHub giữ file (repo này đặt 30).

Artifact phù hợp để thử nội bộ. Khi phát hành thật, bước CD sẽ là ký bản release và đẩy lên Google Play (`/droid-release` trong Droid-Team lo phần này).

## 6. Bắt buộc CI xanh trước khi merge (bảo vệ nhánh)

CI chỉ cảnh báo, nó **không tự chặn** nút Merge. Muốn chặn, bạn bật rule cho nhánh `main`:

1. Repo → **Settings** → **Rules** → **Rulesets** → **New ruleset** → **New branch ruleset**.
2. Đặt tên (ví dụ `main-protection`), **Enforcement status: Active**.
3. **Target branches** → **Add target** → **Include default branch**.
4. Tích **Require a pull request before merging**.
5. Tích **Require status checks to pass** → **Add checks** → chọn `validate` (luôn chạy). Có thể thêm `build` (của fundmate) nếu mọi PR đều đụng tới app.
6. Tích **Block force pushes**. Bấm **Create**.

Lưu ý: check `build` của fundmate có `paths`, nên PR chỉ sửa tài liệu sẽ không có check đó. Nếu bắt buộc `build`, những PR đó sẽ kẹt ở "Expected — Waiting for status". Cách xử lý: chỉ bắt buộc `validate`, hoặc bỏ `paths` khỏi `pull_request`.

## 7. Bài học từ repo này

1. **Merge khi CI còn chạy làm hỏng `main`.** PR #3 được merge lúc CI fundmate chưa xong; CI đó đỏ (3 test, detekt, lint), phải mở PR #4 để sửa. Bước 6 ở trên ngăn chuyện này. Thói quen tốt: chỉ merge khi tab *Checks* toàn ✓.
2. **Chạy test ở máy mình trước khi đẩy.** Lỗi do thiếu file sinh tự động (schema Room `2.json`) hay quy tắc lint chỉ hiện khi build đầy đủ.
3. **`actions/checkout` không lấy được repo dùng SHA-256.** Repo này tạo git với định dạng object SHA-256, và action `actions/checkout` chưa hỗ trợ. Vì vậy bước đầu tiên tự `git clone` bằng token có sẵn của workflow:
   ```yaml
   - name: Checkout
     env:
       TOKEN: ${{ github.token }}
       BRANCH: ${{ github.head_ref || github.ref_name }}
     run: git clone --depth 1 --branch "$BRANCH" "https://x-access-token:${TOKEN}@github.com/${GITHUB_REPOSITORY}.git" .
   ```
   `github.head_ref` là nhánh của PR (chỉ có khi chạy cho PR), `github.ref_name` là nhánh khi push. Repo SHA-1 bình thường thì cứ dùng `actions/checkout@v4`.
4. **Không lưu bí mật trong file workflow.** Token, keystore, mật khẩu ký app để trong **Settings → Secrets and variables → Actions**, gọi bằng `${{ secrets.TEN }}`. `github.token` là token tạm GitHub tự cấp cho mỗi lần chạy.
5. **Cache cho nhanh.** `gradle/actions/setup-gradle` tự cache Gradle giữa các lần chạy, build lần sau nhanh hơn nhiều.

## 8. Tự làm: bài tập

- Thêm trigger `schedule` để build mỗi đêm: `schedule: [{ cron: '0 18 * * *' }]` (18:00 UTC = 1 giờ sáng giờ Việt Nam).
- Đặt tên APK theo số lần chạy: thêm `${{ github.run_number }}` vào `name` của artifact.
- Tách workflow thành 2 job `check` và `package` như mục 4, rồi so sánh.
- Nhờ Claude: *"Dùng /droid-release để thêm job build bản release đã ký khi tôi tạo tag v*"*.

Tài liệu GitHub: [Workflow syntax](https://docs.github.com/actions/writing-workflows/workflow-syntax-for-github-actions), [Events](https://docs.github.com/actions/writing-workflows/choosing-when-your-workflow-runs/events-that-trigger-workflows), [Rulesets](https://docs.github.com/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets).
