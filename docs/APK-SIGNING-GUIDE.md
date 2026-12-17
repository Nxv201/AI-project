# Ký APK release trong CI (ví dụ: app FundMate)

Tài liệu này giải thích **vì sao** phải ký APK, **cách** repo này ký APK release trên GitHub Actions mà không để
lộ khoá, và **các bước bạn tự làm**: tạo keystore, đưa vào GitHub Secrets, kiểm tra chữ ký.
Nên đọc [CI-CD-GUIDE.md](CI-CD-GUIDE.md) trước để biết workflow `fundmate.yml` chạy thế nào.

## 1. Vì sao cần ký APK

Android chỉ cài một APK đã được **ký số**. Chữ ký gắn app với một **khoá riêng (private key)**. Quy tắc quan trọng nhất:

> Một APK mới chỉ cài **đè** được lên bản cũ (giữ nguyên dữ liệu) nếu được ký bằng **cùng một khoá**.

- Bản **debug** được ký bằng *debug keystore* do Android SDK tự tạo trên từng máy (`~/.android/debug.keystore`).
  Máy ảo GitHub Actions mỗi lần chạy là một máy mới, nên debug key **có thể khác nhau giữa các lần build**.
  Khi đó cài APK mới lên bản cũ sẽ báo lỗi kiểu *"App not installed"* / `INSTALL_FAILED_UPDATE_INCOMPATIBLE`,
  và cách duy nhất là gỡ app, tức là **mất dữ liệu** (FundMate lưu sổ thu chi trên máy).
- Bản **release** được ký bằng *keystore của bạn*, cố định mãi mãi. Mọi bản sau ký cùng khoá nên luôn cài đè được.

## 2. Keystore là gì

**Keystore** là một file (thường đuôi `.jks` hoặc `.p12`) chứa một hay nhiều cặp khoá. Bốn thông tin cần nhớ:

| Thông tin | Ý nghĩa | Tên Secret trên GitHub |
|---|---|---|
| File keystore | Chính file `.jks` (lưu dạng base64) | `FUNDMATE_KEYSTORE_BASE64` |
| Store password | Mật khẩu mở file keystore | `FUNDMATE_KEYSTORE_PASSWORD` |
| Key alias | Tên của khoá bên trong keystore, ví dụ `fundmate` | `FUNDMATE_KEY_ALIAS` |
| Key password | Mật khẩu của khoá đó | `FUNDMATE_KEY_PASSWORD` |

Ai có **file + mật khẩu** thì có thể phát hành "bản cập nhật" giả của app bạn. Còn **mất** file hoặc quên mật khẩu thì
bạn **không bao giờ** cập nhật đè được nữa: người dùng phải gỡ app và mất dữ liệu. Vì vậy keystore phải được giữ bí mật
**và** sao lưu cẩn thận.

## 3. Repo này ký APK thế nào

```
Mở / cập nhật PR      ─► build, test, lint + assembleRelease KHÔNG ký (chỉ kiểm tra R8 build được)
                          ► không đọc Secret nào
Merge vào main         ─► như trên, rồi:
hoặc bấm Run workflow      1. giải mã FUNDMATE_KEYSTORE_BASE64 ra file tạm $RUNNER_TEMP/fundmate-release.jks
                           2. ./gradlew assembleRelease với 4 biến môi trường FUNDMATE_*
                           3. apksigner verify --print-certs (in vân tay chứng chỉ ra log)
                           4. tải lên artifact fundmate-release-apk
                           5. xoá file keystore tạm
```

Hai mảnh ghép:

**a) Gradle** (`apps/fundmate/app/build.gradle.kts`) đọc 4 biến môi trường:

```kotlin
val releaseSigningEnv = listOf(
    "FUNDMATE_KEYSTORE_PATH", "FUNDMATE_KEYSTORE_PASSWORD", "FUNDMATE_KEY_ALIAS", "FUNDMATE_KEY_PASSWORD",
).associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotBlank) }
...
signingConfigs { if (hasReleaseSigning) create("release") { storeFile = file(...); ... } }
buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
```

- Có đủ 4 biến → APK được ký: `app/build/outputs/apk/release/app-release.apk`.
- Không có biến nào (PR, máy bạn) → vẫn build được, ra file **chưa ký** `app-release-unsigned.apk` (không cài được, chỉ để kiểm tra).
- Có vài biến nhưng thiếu biến khác → Gradle **báo lỗi** ghi rõ thiếu biến nào, để bạn không vô tình phát hành bản chưa ký.

Mật khẩu **không bao giờ** nằm trong code hay trong file của repo.

**b) Workflow** (`.github/workflows/fundmate.yml`): các bước ký đều có điều kiện

```yaml
if: success() && github.event_name != 'pull_request'
```

nên code trong một PR (có thể do người khác viết) không bao giờ chạy cùng lúc với Secret. Secret chỉ được truyền vào
đúng bước cần nó qua `env:`, và GitHub tự che (`***`) giá trị Secret nếu nó lỡ xuất hiện trong log.
Nếu bạn chưa tạo Secret, workflow chỉ hiện **cảnh báo** vàng và bỏ qua bước ký, không làm đỏ CI; APK debug vẫn được tải lên như cũ.

## 4. Bước 1: tạo keystore (Windows)

`keytool` có sẵn trong JDK. Nếu đã cài Android Studio thì dùng bản đi kèm:

```powershell
# PowerShell. Tạo thư mục riêng, NGOÀI thư mục repo
mkdir $HOME\keys; cd $HOME\keys
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v `
  -keystore fundmate-release.jks -storetype PKCS12 `
  -alias fundmate -keyalg RSA -keysize 4096 -validity 10000
```

- `keytool` hỏi mật khẩu, rồi họ tên, tổ chức, thành phố... (điền gì cũng được, không cần thật, nhưng sẽ hiện trong chứng chỉ).
- `-validity 10000`: khoá có hạn khoảng 27 năm. Google Play yêu cầu hạn sau năm 2033.
- Với kiểu `PKCS12` (mặc định của JDK mới), **mật khẩu khoá = mật khẩu keystore**. Vậy `FUNDMATE_KEY_PASSWORD`
  và `FUNDMATE_KEYSTORE_PASSWORD` là **cùng một giá trị**.
- Alias ở đây là `fundmate` → đó là giá trị của `FUNDMATE_KEY_ALIAS`.

Xem lại thông tin và **vân tay SHA-256** (để lát nữa so với APK):

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore fundmate-release.jks
```

## 5. Bước 2: chuyển keystore sang base64

Secret của GitHub chỉ chứa chữ, nên đổi file nhị phân `.jks` thành chuỗi base64 rồi chép thẳng vào clipboard
(không để lại file trung gian):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\keys\fundmate-release.jks")) | Set-Clipboard
```

Trên macOS/Linux: `base64 -i fundmate-release.jks | pbcopy` hoặc `base64 -w0 fundmate-release.jks`.

Đừng dùng `certutil -encode` trên Windows: nó thêm dòng `-----BEGIN CERTIFICATE-----` làm hỏng file khi giải mã.

## 6. Bước 3: thêm 4 Secret trên GitHub

1. Mở repo trên GitHub → **Settings** → **Secrets and variables** → **Actions**
   (đường tắt: `https://github.com/Nxv201/AI-project/settings/secrets/actions`).
2. Bấm **New repository secret** bốn lần:

| Name | Secret |
|---|---|
| `FUNDMATE_KEYSTORE_BASE64` | Dán chuỗi base64 vừa chép (Ctrl+V) |
| `FUNDMATE_KEYSTORE_PASSWORD` | Mật khẩu keystore |
| `FUNDMATE_KEY_ALIAS` | `fundmate` |
| `FUNDMATE_KEY_PASSWORD` | Mật khẩu khoá (giống mật khẩu keystore nếu dùng PKCS12) |

Sau khi lưu, GitHub **không cho xem lại** giá trị, chỉ cho ghi đè. Đó là lý do bạn phải có bản sao lưu riêng.

Chỉ nhập Secret ở trang Settings này. Không dán mật khẩu hay chuỗi base64 vào chat, issue, PR, commit hay log.

## 7. Bước 4: chạy và tải APK đã ký

1. Tab **Actions** → workflow **fundmate** → **Run workflow** (nhánh `main`). Hoặc chỉ cần merge một PR có sửa `apps/fundmate/`.
2. Chạy xong, mở run đó, kéo xuống phần **Artifacts**, tải **fundmate-release-apk** (file zip chứa `app-release.apk`).
3. Trong log, bước **Verify APK signature** in ra dòng `Signer #1 certificate SHA-256 digest: ...`.
   So với vân tay SHA-256 từ `keytool -list -v` ở bước 1: hai giá trị phải **giống nhau** (keytool viết có dấu `:` và chữ hoa, apksigner viết liền chữ thường).

## 8. Tự kiểm tra chữ ký bằng apksigner

`apksigner` nằm trong Android SDK Build-Tools:

```powershell
$bt = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" | Sort-Object Name | Select-Object -Last 1
& "$($bt.FullName)\apksigner.bat" verify --verbose --print-certs app-release.apk
```

Kết quả tốt có `Verifies` và `Verified using v2 scheme (APK Signature Scheme v2): true`, kèm vân tay SHA-256 như trên.
Nếu thấy `DOES NOT VERIFY` thì APK chưa ký (có thể bạn đang mở `app-release-unsigned.apk`) hoặc file bị hỏng.

## 9. Cài lên điện thoại và cập nhật

- **Lần đầu chuyển từ bản debug sang bản release**: hai bản ký bằng khoá khác nhau (cùng `applicationId`), nên phải **gỡ bản debug
  một lần**. Dữ liệu của bản debug sẽ mất, hãy xuất/ghi lại nếu cần trước khi gỡ. Từ đó trở đi chỉ cài bản release.
- **Các lần sau**: tải `fundmate-release-apk` mới và cài đè, dữ liệu giữ nguyên.
- **`versionCode`** (trong `defaultConfig`): Android **không** cho cài bản có `versionCode` **nhỏ hơn** bản đang có. Bằng nhau thì
  vẫn cài đè được, nhưng nên tăng `versionCode` (1 → 2 → 3...) và `versionName` mỗi khi phát hành để phân biệt các bản.

## 10. Ký trên máy của bạn (tuỳ chọn)

Cùng một cơ chế biến môi trường, không cần sửa code:

```powershell
cd apps\fundmate
$env:FUNDMATE_KEYSTORE_PATH = "$HOME\keys\fundmate-release.jks"
$env:FUNDMATE_KEY_ALIAS = "fundmate"
$env:FUNDMATE_KEYSTORE_PASSWORD = Read-Host "Store password"
$env:FUNDMATE_KEY_PASSWORD = $env:FUNDMATE_KEYSTORE_PASSWORD
.\gradlew assembleRelease
```

`Read-Host` hỏi mật khẩu khi chạy, để mật khẩu không bị lưu vào lịch sử lệnh. Đóng cửa sổ PowerShell là các biến biến mất.

## 11. Cảnh báo, đọc kỹ

- **Không bao giờ commit keystore.** `apps/fundmate/.gitignore` đã chặn `*.jks`, `*.keystore`, `keystore.properties`,
  nhưng hãy để file **ngoài** thư mục repo cho chắc. Lỡ commit thì coi như khoá đã lộ: xoá khỏi git chưa đủ (vẫn còn trong lịch sử),
  phải tạo khoá mới, và người dùng phải gỡ cài lại một lần.
- **Sao lưu ở ít nhất hai nơi riêng tư**: ví dụ trình quản lý mật khẩu (lưu cả file và mật khẩu) và một ổ USB / cloud riêng có mã hoá.
  GitHub Secrets **không phải** bản sao lưu vì không xem lại được.
- **Mất keystore hoặc quên mật khẩu = không bao giờ cập nhật đè được nữa.** Không có cách khôi phục.
- **Secret chỉ dùng khi push `main` hoặc chạy tay.** Đừng sửa workflow để dùng Secret trong bước chạy cho `pull_request`.
  Ai sửa được workflow trên `main` thì đọc được Secret, nên chỉ cho người tin cậy quyền ghi repo, và bật bảo vệ nhánh
  (xem [CI-CD-GUIDE.md](CI-CD-GUIDE.md) mục 6).
- **Đưa lên Google Play sau này**: Play dùng *Play App Signing*. Keystore này sẽ thành **upload key**, Google giữ khoá ký thật.
  Nếu bạn đã phát hành APK ngoài Play cho người dùng, khi đăng ký Play App Signing hãy chọn dùng chính khoá này làm khoá ký để
  bản trên Play cài đè được bản cũ.

## 12. Lỗi thường gặp

| Thông báo | Nguyên nhân | Cách sửa |
|---|---|---|
| Cảnh báo `FUNDMATE_KEYSTORE_BASE64 secret is not set` | Chưa tạo Secret hoặc sai tên | Kiểm tra tên Secret đúng từng chữ ở bước 3 |
| `Release signing is partly configured; missing: ...` | Thiếu một trong các Secret còn lại | Tạo Secret còn thiếu |
| `Keystore was tampered with, or password was incorrect` | Sai mật khẩu keystore | Ghi đè `FUNDMATE_KEYSTORE_PASSWORD` |
| `No key with alias '...' found` | Sai alias | Xem alias bằng `keytool -list`, ghi đè `FUNDMATE_KEY_ALIAS` |
| `base64: invalid input` | Chuỗi base64 bị cắt hoặc có header | Tạo lại chuỗi bằng lệnh PowerShell ở bước 2 |
| Điện thoại báo *App not installed* | Khoá khác bản đang cài, hoặc `versionCode` nhỏ hơn | Xem mục 9 |

## 13. Bài tập

1. Tạo keystore, thêm 4 Secret, bấm **Run workflow** và so vân tay SHA-256 trong log với `keytool -list -v`.
2. Tăng `versionCode` lên 2, merge, cài đè bản mới và kiểm tra dữ liệu cũ vẫn còn.
3. Thử đổi tạm một Secret thành giá trị sai rồi chạy tay: đọc lỗi trong log, sau đó sửa lại.
