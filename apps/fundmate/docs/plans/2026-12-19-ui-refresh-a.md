# Kế hoạch: nâng cấp giao diện FundMate theo phương án A "Tươi sáng có điểm nhấn"

> Ngày soạn: 2026-12-19 · Dành cho: một session Claude Code mới, chưa biết gì về dự án.
> Đọc hết file này trước khi sửa code. Mỗi lần chỉ làm **một bước** (một PR), trừ khi người dùng nói khác.

---

## 0. Cách dùng file này với Claude Code (dành cho bạn, người giao việc)

Phần này để bạn đọc, không phải để Claude làm.

1. **Đặt file vào repo** để mọi session đều đọc được, ví dụ
   `apps/fundmate/docs/plans/2026-12-19-ui-refresh-a.md` (các plan cũ cũng nằm ở đó). Commit file này cùng PR bước 1,
   hoặc dán thẳng nội dung vào tin nhắn đầu tiên nếu bạn chưa muốn commit.
2. **Mỗi bước một session (hoặc `/clear` giữa các bước).** Ngữ cảnh ngắn giúp Claude tập trung và ít nhầm. Tiến độ
   được lưu ở mục "Nhật ký tiến độ" cuối file, nên session sau biết bước nào đã xong.
3. **Dùng plan mode trước khi cho sửa code.** Trong Claude Code CLI bấm `Shift+Tab` để chuyển chế độ cho tới khi thấy
   "plan mode" (trên bản web/app có nút chọn chế độ tương tự). Ở plan mode Claude chỉ đọc code và đề xuất cách làm, không
   sửa file. Bạn đọc đề xuất, góp ý, rồi mới cho chạy. Đây là chỗ bạn học được nhiều nhất: so cách Claude định làm với
   kế hoạch ở dưới.
4. **Giao từng bước bằng prompt mẫu ở mục 8.** Chỉ cần đổi số bước.
5. **Review diff trước khi đồng ý.** Hỏi Claude "tóm tắt diff theo từng file", xem `git diff`, hoặc mở PR trên GitHub
   xem tab *Files changed*. Có thể nhờ Claude review lại chính nó: gõ `/code-review` nếu lệnh đó có, hoặc nói
   "dùng agent android-code-reviewer review thay đổi này" (agent có sẵn trong `.claude/agents/` của repo).
6. **Ngắt và quay lại khi cần.** `Esc` để dừng Claude giữa chừng; `Esc` hai lần để xem lại và quay về một tin nhắn trước.
7. **Chờ CI xanh rồi mới merge.** Workflow `fundmate` chạy trên mọi PR có sửa `apps/fundmate/**`. Muốn cài thử APK của
   nhánh trước khi merge: vào tab *Actions* → workflow *fundmate* → *Run workflow* → chọn nhánh của PR; APK debug nằm ở
   mục *Artifacts* của lần chạy đó.
8. **Không muốn Claude ghi công vào commit/PR?** Prompt mẫu đã có câu dặn. Muốn dặn một lần cho mọi session, thêm câu đó
   vào file `CLAUDE.md` ở gốc repo (repo hiện chưa có file này; `/init` sẽ tạo một bản nháp để bạn sửa).

---

## 1. Mục tiêu

Làm FundMate trông như một app tài chính hiện đại, có bản sắc riêng, **mà không đổi dữ liệu hay nghiệp vụ**:

- Bộ màu riêng (xanh ngọc), tắt màu động theo hình nền làm mặc định.
- Font Be Vietnam Pro đóng gói sẵn, số tiền chữ số đều độ rộng, số dư to và nổi bật.
- Thẻ số dư gradient, thẻ bo tròn thay cho `ListItem` + đường kẻ.
- Mỗi danh mục có biểu tượng và màu riêng.
- Biểu đồ vẽ bằng Canvas của Compose (không thêm thư viện biểu đồ).
- Chuyển động nhẹ, tôn trọng cài đặt "Xoá ảnh động" của máy.

Tài liệu gốc (để người dùng tham khảo; session mới không cần mở được):
- Đề xuất: https://claude.ai/artifact/R8TVrgbMKHGivG8fSZpJnu
- Mockup 4 màn hình: https://claude.ai/artifact/LNsyaYcNkcBR3UDQwPBVxp

### Các quyết định đã chốt

| Câu hỏi | Quyết định |
|---|---|
| Phương án | A "Tươi sáng có điểm nhấn" |
| Màu động theo hình nền | Tắt mặc định (`dynamicColor = false`). Công tắc bật lại để làm sau, **không** nằm trong 6 bước này |
| Font | Be Vietnam Pro, file `.ttf` trong `res/font`, không tải qua mạng lúc chạy |
| Bước 7 (màn Tổng quan, điều hướng 5 mục) | Chưa làm. Giữ 4 tab hiện có |
| Nút ẩn/hiện số dư (con mắt) trên thẻ số dư | Có, mặc định **hiện** số dư |
| Bàn phím số riêng ở màn Thêm giao dịch | Không làm trong đợt này (giữ bàn phím hệ thống, chỉ làm ô số tiền to hơn) |

---

## 2. Bối cảnh repo

- Repo: `Nxv201/AI-project`, nhánh mặc định `main`. App nằm ở `apps/fundmate/` và là **một Gradle root riêng**:
  mọi lệnh `./gradlew` chạy trong `apps/fundmate/`.
- Stack: Kotlin 2.4.21, AGP 9.5.3, Gradle 9.9.4, compileSdk 37.2, minSdk 26, Jetpack Compose (BOM 2026.12.00) +
  Material 3, `material-icons-extended` (đã có), Hilt, Room (v10), Navigation type-safe, DataStore Preferences (đã có
  trong dependencies nhưng chưa dùng ở đâu).
  - **Đừng nâng Kotlin lên 2.5**: Hilt 2.61 chưa đọc được metadata của 2.5.
- Repo dùng git object SHA-256, nên CI tự `git clone` thay vì `actions/checkout`. Đừng sửa phần đó.
- Tài liệu: `apps/fundmate/docs/SPEC.md` (tiêu chí chấp nhận AC1…AC30), `docs/architecture.md`, `docs/plans/`.

### Cấu trúc liên quan đến giao diện

```
apps/fundmate/app/src/main/java/com/nxv/fundmate/
  MainActivity.kt                 gọi FundMateTheme { FundMateApp() }
  navigation/FundMateApp.kt       Scaffold + NavigationBar 4 tab (Cá nhân, Nhóm, Nợ, Tiết kiệm)
  navigation/FundMateNavHost.kt   các route
  core/designsystem/
    Theme.kt                      FundMateTheme(darkTheme, dynamicColor = true); chỉ đặt primary #1B6C4A
    MoneyText.kt                  số tiền: dương = primary, âm = error
    VndFormatter.kt               "1.234.567đ", số âm dùng dấu U+2212 "−"
    AmountField.kt, DateButton.kt, FormLimits.kt
  core/model/Category.kt          enum DefaultCategory (FOOD, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH,
                                  GROUP_FUND, OTHER_EXPENSE, SALARY, BONUS, OTHER_INCOME, ADJUSTMENT_IN/OUT)
                                  + data class Category(id, type, customName)
  feature/ledger/                 LedgerScreen.kt (506 dòng: SummaryCard, BudgetRow, WalletsTotalRow,
                                  TransactionRow, LedgerTestTags), AddTransactionScreen.kt, CategoryLabels.kt,
                                  LedgerWalletRows.kt
  feature/groups/                 GroupListScreen, GroupDetailScreen (GroupTestTags), AddExpense/AddContribution,
                                  CreateGroupScreen, FormScaffold.kt
  feature/debts/                  DebtsScreen (DebtsTestTags), AddDebtScreen
  feature/savings/                SavingsScreen (SavingsTestTags)
  feature/budget/                 BudgetScreen (BudgetTestTags)
  feature/wallets/                WalletsScreen (WalletsTestTags), CreditCardViews.kt
app/src/main/res/values/          strings.xml (mọi chữ hiển thị là tiếng Việt, trong resource), colors.xml, themes.xml
app/src/test/java/...             unit test + Robolectric; LedgerScreenTest, GroupDetailScreenTest là test UI Compose
```

Hiện trạng: hầu hết màn hình dùng `ListItem` + `HorizontalDivider`, tiến độ dùng `LinearProgressIndicator` mặc định,
danh mục chỉ có chữ, không có chuyển động. Các `@Preview` đang gọi `FundMateTheme(dynamicColor = false)`.

---

## 3. Quy ước bắt buộc

- **Kiểm tra trước khi mở PR** (trong `apps/fundmate/`), đúng lệnh CI chạy:
  ```bash
  ./gradlew spotlessCheck detekt assembleDebug testDebugUnitTest lint --continue
  ```
  - Sửa định dạng: `./gradlew spotlessApply` (ktlint; tên hàm `@Composable` được viết hoa).
  - detekt: cấu hình ở `config/detekt/detekt.yml` (`LongMethod` 80 dòng, `MagicNumber` bỏ qua khai báo property và
    `@Preview`). Đặt hằng số màu/kích thước thành `val` cấp file thay vì số trần trong thân hàm.
  - lint: `warningsAsErrors = true`. Lint cấm đọc resource qua `LocalContext` trong Compose: dùng `LocalResources`
    hoặc `stringResource`.
  - Nếu môi trường không có Android SDK (`platforms;android-37.2`) hoặc build quá lâu, **đừng cố cài**: chạy được gì
    thì chạy (ví dụ `spotlessCheck detekt`), nói rõ trong PR là chưa build được, và để GitHub Actions build.
- **Chữ hiển thị** luôn nằm trong `strings.xml`, tiếng Việt. Không viết cứng chuỗi trong code.
- **Mỗi component mới** trong `core/designsystem` có `@Preview` sáng và tối, dùng `FundMateTheme`.
- **Trợ năng**: biểu tượng mang nghĩa có `contentDescription`; biểu tượng trang trí để `null`; biểu đồ có mô tả đọc
  được bằng TalkBack; thu/chi phân biệt bằng dấu và mũi tên, không chỉ bằng màu; vùng chạm tối thiểu 48dp.
- **Nhánh và PR**: một nhánh, một PR cho mỗi bước, ví dụ `ui-a/1-foundation`. Tiêu đề PR dạng
  `FundMate UI A1: nền tảng thiết kế`. Mô tả PR (tiếng Việt): làm gì, ảnh chụp/Preview nếu có, cách kiểm tra, test nào
  thay đổi và vì sao.
- **Không ghi công Claude** trong commit hay PR: không có dòng `Co-Authored-By: Claude`, không "Generated with Claude
  Code", không link session, không dòng "Requested by".
- Cập nhật mục **"Nhật ký tiến độ"** cuối file này trong chính PR của bước đó.

## 4. Ràng buộc (không được vi phạm)

1. **Không đụng dữ liệu**: không sửa entity, DAO, `FundMateDatabase` (giữ version 10), migration, `schemas/`,
   repository, định dạng sao lưu (`core/backup`). Không thêm cột màu/biểu tượng vào DB: màu và biểu tượng tính từ id
   danh mục ở tầng UI.
2. **Không đổi nghiệp vụ**: ViewModel và UiState giữ nguyên hành vi. Được thêm trường chỉ phục vụ hiển thị (ví dụ dữ
   liệu 6 tháng cho biểu đồ cột) nếu thật cần, kèm test.
3. **Giữ test hiện có**: không xoá test, không đánh dấu `@Ignore`, không nới lỏng ý nghĩa của test. Giữ nguyên mọi
   `testTag` hiện có (đặt lên phần tử tương đương trong giao diện mới). Nếu một test UI phụ thuộc vào bố cục (đếm số
   node, chỉ số cuộn) buộc phải đổi, chỉ đổi con số đó, giữ nguyên điều test kiểm chứng, và giải thích trong PR.
   Những chỗ dễ vỡ đã biết:
   - `LedgerScreenTest.ac1_...`: đếm đúng 2 node có chữ "Ăn uống" và 4 node có chữ "−50.000đ"; cuộn tới
     `LAST_ITEM_INDEX = 4`; bấm nút có `contentDescription` "Xoá Ăn uống".
   - `LedgerScreenTest.ac2_1_...`: bấm vào chữ "17/12 · Phở" để mở sửa.
   - `GroupDetailScreenTest`: `GroupTestTags.FUND` phải có text đúng bằng "500.000đ" (không có dấu "+").
   - `VndFormatterTest`: định dạng `VndFormatter.format` giữ nguyên.
4. **Không thêm thư viện** ngoài những gì đã có, trừ khi PR giải thích lý do (biểu đồ vẽ bằng Canvas; biểu tượng dùng
   `material-icons-extended`).
5. **Không đổi điều hướng**: giữ 4 tab và các route hiện có.

---

## 5. Hệ thống thiết kế (giá trị cụ thể)

### Màu

| Vai trò | Sáng | Tối | Dùng cho |
|---|---|---|---|
| Primary (xanh ngọc) | `#0E8A5F` | `#5FD9A6` | Nút chính, tab đang chọn, số dương |
| Gradient thẻ số dư | `#0B6E4F → #0D8259` | `#0F5A42 → #118560` | Thẻ số dư, thẻ quỹ nhóm |
| Thu (income) | `#12A150` | `#6EE7A0` | Số tiền thu, mũi tên lên |
| Chi (expense) | `#E5484D` | `#FF8A8D` | Số tiền chi, mũi tên xuống, vượt ngân sách |
| Cảnh báo | `#F5A524` | `#FFC75F` | Ngân sách từ 80% |
| Nền | `#F6F8F7` | `#0F1412` | `background` |
| Bề mặt thẻ | `#FFFFFF` | `#1A211E` | `surface`, thẻ, bottom sheet |

Màu thu/chi/cảnh báo/gradient không có sẵn trong `ColorScheme` của Material 3: đặt trong một
`data class FundMateColors` cung cấp qua `staticCompositionLocalOf`, truy cập bằng `FundMateTheme.colors` (một
`object FundMateTheme` có property `colors` đọc từ CompositionLocal). Nhớ kiểm tra chữ trắng trên gradient và chữ trên
nền đạt tương phản 4.5:1.

**Màu danh mục** (biểu tượng trong vòng tròn màu nhạt, độ mờ khoảng 15%):

| Danh mục | Màu | Gợi ý biểu tượng (`Icons.Rounded.*`) |
|---|---|---|
| FOOD Ăn uống | `#FF8A3D` | `Restaurant` |
| TRANSPORT Đi lại | `#3B82F6` | `DirectionsCar` |
| SHOPPING Mua sắm | `#EC4899` | `ShoppingBag` |
| BILLS Hoá đơn | `#8B5CF6` | `ReceiptLong` |
| ENTERTAINMENT Giải trí | `#EAB308` | `SportsEsports` |
| HEALTH Sức khoẻ | `#EF4444` | `Favorite` hoặc `LocalHospital` |
| GROUP_FUND Quỹ nhóm | `#14B8A6` | `Groups` |
| SALARY Lương | `#22C55E` | `Payments` |
| BONUS Thưởng | `#6366F1` | `CardGiftcard` |
| OTHER_EXPENSE / OTHER_INCOME Khác | `#64748B` | `MoreHoriz` |
| ADJUSTMENT_IN/OUT Điều chỉnh | `#64748B` | `Tune` |

Danh mục người dùng tự tạo: chọn màu từ bảng 10 màu trên theo `id.hashCode()` (dùng `Math.floorMod` để không ra số
âm), biểu tượng `Label`. Kết quả phải ổn định giữa các lần mở app (không dùng `Random`).

### Kiểu chữ

- Font Be Vietnam Pro, các độ đậm Regular 400, Medium 500, SemiBold 600, Bold 700. Lấy từ repo chính thức
  `github.com/google/fonts` (thư mục `ofl/bevietnampro`), đặt vào `app/src/main/res/font/` với tên chữ thường và gạch
  dưới (ví dụ `be_vietnam_pro_regular.ttf`), kèm file giấy phép OFL (ví dụ `apps/fundmate/third_party/be_vietnam_pro_OFL.txt`).
- Thang chữ: số dư lớn 34sp SemiBold; số tiền trong thẻ 22sp; tiêu đề mục 18sp SemiBold; nội dung 15sp; chú thích 13sp.
  Ánh xạ vào `Typography` của Material 3 (ví dụ `displaySmall` 34, `headlineSmall` 22, `titleMedium` 18,
  `bodyLarge` 15, `bodySmall` 13).
- Số tiền dùng `fontFeatureSettings = "tnum"` để chữ số đều độ rộng.
- Ký hiệu "đ" nhỏ hơn và nhạt hơn phần số một bậc (dùng `AnnotatedString` trong **một** `Text`, để chuỗi văn bản vẫn là
  "−50.000đ" và test cũ vẫn tìm thấy).

### Hình khối

- Bo góc: thẻ 20dp, thẻ số dư 28dp, nút và chip bo tròn hẳn (`CircleShape`/50%). FAB bo vuông mềm (16dp).
- Thay `ListItem` + `HorizontalDivider` bằng nhóm thẻ: mỗi nhóm là một thẻ trắng, các dòng bên trong không kẻ vạch,
  khoảng cách 12dp giữa các thẻ, lề ngang màn hình 16dp.
- Không đổ bóng đậm (elevation 0–1dp); phân lớp bằng màu nền (nền xám rất nhạt, thẻ trắng).

---

## 6. Các bước (mỗi bước một PR)

Trước bước nào cũng: `git checkout main && git pull`, tạo nhánh mới từ `main`, đọc lại mục 3 và 4.

### Bước 1. Nền tảng thiết kế

**Làm gì**
- Tạo `core/designsystem/Color.kt` (bảng màu sáng/tối, `FundMateColors`, CompositionLocal, màu danh mục để dùng ở bước 2),
  `Type.kt` (FontFamily Be Vietnam Pro + `Typography`), `Shape.kt` (`Shapes` của M3 + hằng số bo góc).
- Sửa `Theme.kt`: `dynamicColor` mặc định `false`; dùng `lightColorScheme`/`darkColorScheme` đầy đủ (primary,
  onPrimary, primaryContainer, background, surface, surfaceVariant, error…) theo bảng màu; truyền `typography`,
  `shapes`; cung cấp `FundMateColors`. Giữ chữ ký `FundMateTheme(darkTheme, dynamicColor, content)` để Preview và test
  cũ vẫn biên dịch.
- Nâng cấp `MoneyText.kt`: chữ số `tnum`; "đ" nhỏ và nhạt hơn; màu thu/chi lấy từ `FundMateColors`; tham số tuỳ chọn
  `showSign: Boolean = false` (thêm "+" cho số dương) và `showArrow: Boolean = false` (mũi tên lên/xuống dạng `Icon`
  riêng, `contentDescription` là "Thu"/"Chi"). Mặc định giữ nguyên chuỗi văn bản như cũ.
- Thêm font vào `res/font/` + file giấy phép. Đổi `ic_launcher_background` trong `colors.xml` thành `#0E8A5F`.
- Đổi `themes.xml` nếu cần để status bar/nền khi khởi động khớp màu nền mới (không bắt buộc).

**File**: `core/designsystem/{Color,Type,Shape,Theme,MoneyText}.kt`, `res/font/*`, `res/values/colors.xml`,
file giấy phép font, plan này (nhật ký).

**Xong khi**
- Cả app đổi màu và chữ mà chưa sửa màn hình nào. Chế độ tối dùng bảng màu tối.
- Mọi test cũ xanh, không sửa test nào.
- Có Preview sáng/tối cho `MoneyText` (số dương, âm, 0, có dấu, có mũi tên).
- Thêm unit test nhỏ nếu có hàm thuần (ví dụ hàm tách phần số và "đ").

### Bước 2. Biểu tượng và màu danh mục

**Làm gì**
- Tạo `core/designsystem/CategoryVisuals.kt` (hoặc `feature/ledger/CategoryVisuals.kt` cạnh `CategoryLabels.kt`):
  hàm thuần `categoryVisual(category: Category): CategoryVisual(icon, color)` theo bảng ở mục 5, có nhánh cho danh mục
  tự tạo (màu theo hash).
- Component `CategoryAvatar(category, size = 40.dp)`: vòng tròn nền màu nhạt + icon màu đậm; `contentDescription = null`
  (tên danh mục đã có bên cạnh).
- Áp vào: dòng giao dịch trong `LedgerScreen` (`TransactionRow`), danh sách chi theo danh mục, `BudgetScreen` và
  `BudgetRow`, chọn danh mục trong `AddTransactionScreen`.

**File**: `CategoryVisuals.kt`, `CategoryAvatar.kt`, `feature/ledger/LedgerScreen.kt`, `feature/ledger/AddTransactionScreen.kt`,
`feature/budget/BudgetScreen.kt`, test mới `CategoryVisualsTest.kt`.

**Xong khi**
- Mỗi `DefaultCategory` có biểu tượng và màu; danh mục tự tạo có màu ổn định (test: cùng id → cùng màu; mọi
  `DefaultCategory` đều được ánh xạ, `when` không có `else`).
- Test cũ vẫn xanh, không sửa test.

### Bước 3. Bộ component dùng chung

**Làm gì** (tất cả trong `core/designsystem/`, mỗi cái một file, mỗi cái có Preview sáng/tối):
- `HeroBalanceCard`: nền gradient bo 28dp; nhãn, số dư lớn (dùng `MoneyText`), hàng phụ thu/chi tháng, khe cho nút hành
  động (ví dụ nút "Ví"), nút con mắt ẩn/hiện số dư (khi ẩn hiển thị "••••••"; `contentDescription` "Ẩn số dư"/"Hiện số dư").
  Component nhận `balanceHidden` và `onToggleHidden` từ ngoài (state hoisting).
- `SectionHeader(title, actionLabel?, onAction?)`: tiêu đề mục 18sp + nút chữ "Xem tất cả" tuỳ chọn.
- `GroupedCard`: thẻ trắng bo 20dp chứa các dòng, không đường kẻ.
- `EmptyState(icon/illustration, title, message, action?)`: hình minh hoạ vector đơn giản (vẽ bằng `ImageVector` hoặc
  một drawable vector mới), chữ căn giữa, nút hành động tuỳ chọn.
- `DonutChart(slices, centerLabel)`: Canvas; gộp các lát nhỏ thành "Khác" khi quá 5 lát; chạm một lát để làm nổi bật và
  hiện số; `Modifier.semantics { contentDescription = "Ăn uống 40%, 1.200.000 đồng; …" }`.
- `RingProgress(fraction, label)`: vòng tiến độ, phần trăm ở giữa.
- `MonthBarChart(months)`: hai cột thu/chi cạnh nhau cho mỗi tháng, tháng đang chọn tô đậm, có mô tả TalkBack.
- `BudgetBar(spent, limit)`: thanh màu xanh → vàng (từ 80%) → đỏ (vượt). Dùng lại ngưỡng 80% đã có trong
  `core/model/Budget.kt` (`BudgetStatus.level` trả về `BudgetLevel.OK/NEAR/OVER`, `NEAR_PERCENT = 80`) thay vì viết lại.
- Tách phần tính toán thuần (gộp lát donut, tính phần trăm, chọn màu ngân sách) ra hàm riêng và viết unit test.

**File**: `core/designsystem/{HeroBalanceCard,SectionHeader,GroupedCard,EmptyState,DonutChart,RingProgress,MonthBarChart,BudgetBar}.kt`,
có thể thêm `core/designsystem/ChartMath.kt` + test `ChartMathTest.kt`, chuỗi mới trong `strings.xml`.

**Xong khi**
- Chưa màn hình nào dùng component mới (PR này chỉ thêm), app trông như sau bước 2.
- Preview hiển thị được; test hàm thuần xanh; detekt không báo `LongMethod`/`MagicNumber`.

### Bước 4. Làm lại Sổ cá nhân và màn Thêm giao dịch

**Làm gì**
- `LedgerScreen`:
  - Thay `SummaryCard` + `WalletsTotalRow` bằng `HeroBalanceCard`: tổng số dư các ví, thu/chi tháng, nút "Ví" mở màn Ví
    (thay cho dòng chữ hiện tại), nút con mắt. Trạng thái ẩn số dư lưu bằng DataStore Preferences (đã có dependency)
    qua một lớp nhỏ được Hilt cung cấp, hoặc `rememberSaveable` nếu muốn đơn giản; ghi rõ lựa chọn trong PR. Mặc định hiện.
  - Thẻ "Chi theo danh mục" dùng `DonutChart` + danh sách danh mục bên dưới (giữ `CATEGORY_NAME`, `CATEGORY_TOTAL`).
  - Thẻ ngân sách dùng `BudgetBar` + `SectionHeader` có "Xem tất cả" mở màn Ngân sách (menu ba chấm vẫn giữ mục cũ).
  - Giao dịch nhóm theo ngày: mỗi ngày một `GroupedCard`, tiêu đề ngày kèm tổng ngày; mỗi dòng có `CategoryAvatar`.
  - Xoá: thêm vuốt để xoá (`SwipeToDismissBox`), **vẫn giữ** nút xoá có `contentDescription` "Xoá <danh mục>" (test
    và TalkBack cần nó; có thể chuyển vào menu của dòng nhưng phải bấm được trong test) và vẫn có Hoàn tác ở snackbar.
  - Trạng thái trống dùng `EmptyState` (giữ `LedgerTestTags.EMPTY`).
  - FAB bo 16dp.
- `AddTransactionScreen`: công tắc Chi/Thu dạng segmented button đổi màu nhấn của màn (đỏ/xanh); ô số tiền to ở giữa
  (dùng lại `AmountField`, chỉ đổi giao diện); lưới danh mục có `CategoryAvatar`; ngày, ví, ghi chú hiển thị dạng chip.
  Không đổi `AddTransactionViewModel`.
- Biểu đồ cột 6 tháng (`MonthBarChart`) chỉ thêm nếu lấy được dữ liệu mà không đổi repository; nếu cần thêm truy vấn
  thì để lại, ghi vào "Việc để sau".

**File**: `feature/ledger/{LedgerScreen,LedgerWalletRows,AddTransactionScreen}.kt`, có thể thêm
`feature/ledger/LedgerSections.kt` để chia nhỏ file 506 dòng, `strings.xml`, `LedgerScreenTest.kt` (chỉ khi buộc
phải chỉnh số đếm/chỉ số cuộn, xem mục 4).

**Xong khi**
- Màn Sổ cá nhân giống mockup về bố cục; mọi `LedgerTestTags` còn nguyên.
- AC1 và AC2.1 vẫn được test chứng minh (xoá được, bấm dòng mở sửa).
- Thêm test UI mới: bấm con mắt thì số dư bị ẩn và hiện lại; vuốt/xoá vẫn gọi `onDelete`.
- Chạy thử chế độ sáng và tối (Preview hoặc APK).

### Bước 5. Làm lại Quỹ nhóm, Nợ, Tiết kiệm, Ví

**Làm gì**
- `GroupDetailScreen`: thẻ quỹ gradient (dùng `HeroBalanceCard` hoặc biến thể) với số dư quỹ (giữ
  `GroupTestTags.FUND`, text đúng "500.000đ"), hàng avatar thành viên, hai nút "Nộp quỹ" / "Khoản chi"; số dư thành
  viên dạng thanh hai phía (thiếu bên trái màu chi, dư bên phải màu thu, kèm số tiền có dấu); lịch sử gần đây có chấm
  màu thu/chi. `GroupListScreen`: mỗi nhóm một thẻ.
- Avatar chữ cái có màu cho thành viên và cho người trong màn Nợ: component `InitialAvatar(name)` trong
  `core/designsystem`, màu theo hash tên từ bảng màu danh mục.
- `DebtsScreen`: hai thẻ cạnh nhau "Tôi cho vay" (màu thu) và "Tôi đang nợ" (màu chi) ở đầu, danh sách theo người với
  `InitialAvatar` (giữ `DebtsTestTags.*`).
- `SavingsScreen`: thẻ tổng đã để dành + thanh tiến độ chung; mỗi mục tiêu một thẻ có `RingProgress`, huy hiệu
  "Hoàn thành" khi đạt 100%; ô viền nét đứt "Thêm mục tiêu" (giữ `SavingsTestTags.goal(id)`).
- `WalletsScreen`: mỗi ví là thẻ kiểu thẻ ngân hàng, màu theo `WalletType` (CASH tiền mặt, BANK ngân hàng, E_WALLET ví điện tử, OTHER khác, CREDIT_CARD thẻ tín dụng);
  thẻ tín dụng vẫn hiện hạn mức, dư nợ như `CreditCardViews.kt`. Có thể cuộn ngang ở đầu màn và giữ danh sách chi tiết
  bên dưới (giữ `WalletsTestTags.*`).
- Các màn form (`FormScaffold.kt`, AddExpense, AddContribution, CreateGroup, AddDebt) chỉ cần hưởng theme mới, chỉnh
  khoảng cách nếu thấy lệch; không làm lại.

**File**: `feature/groups/*Screen.kt`, `feature/debts/DebtsScreen.kt`, `feature/savings/SavingsScreen.kt`,
`feature/wallets/{WalletsScreen,CreditCardViews}.kt`, `core/designsystem/InitialAvatar.kt`, `strings.xml`.
Nếu PR quá lớn (trên khoảng 800 dòng diff), tách thành 5a (Nhóm + Nợ) và 5b (Tiết kiệm + Ví).

**Xong khi**
- `GroupDetailScreenTest` xanh không cần sửa; mọi testTag còn nguyên.
- Test mới cho hàm thuần (màu avatar ổn định; tỉ lệ thanh hai phía).

### Bước 6. Chuyển động và hoàn thiện

**Làm gì**
- Hàm `rememberReduceMotion()` trong `core/designsystem` đọc `Settings.Global.ANIMATOR_DURATION_SCALE`
  (bằng 0 nghĩa là người dùng tắt ảnh động). Mọi hiệu ứng dưới đây tắt khi giá trị này bật.
- Số dư trên thẻ đếm từ số cũ đến số mới (~600ms) bằng `animateFloatAsState`/`Animatable` (hiển thị bằng `Long`,
  không sai số làm tròn ở giá trị cuối).
- Donut và vòng tiến độ vẽ dần khi mở màn hình.
- `Modifier.animateItem()` cho các dòng trong `LazyColumn` (thêm/xoá trượt mượt); cần `key` ổn định cho item.
- Nút + biến thành màn thêm giao dịch (container transform bằng shared element của Compose nếu bản Navigation/Compose
  hiện tại hỗ trợ; nếu phức tạp thì dùng hiệu ứng mở màn mặc định và ghi vào "Việc để sau").
- Rung nhẹ khi lưu thành công (`LocalHapticFeedback`, kiểu `HapticFeedbackType.Confirm` nếu có, không cần quyền
  `VIBRATE`).
- Mục tiêu tiết kiệm đạt 100%: hiệu ứng pháo hoa nhỏ một lần (Canvas, vài chục hạt, dưới 1 giây).
- Rà soát: chế độ tối trên mọi màn; tương phản chữ 4.5:1 (đặc biệt chữ trắng trên gradient, chữ trên chip màu); cỡ
  chữ hệ thống 200% không bị cắt chữ số tiền (cho phép xuống dòng hoặc thu nhỏ); TalkBack đọc đúng thứ tự trên Sổ cá
  nhân, biểu đồ có mô tả.

**File**: `core/designsystem/Motion.kt` (hoặc tên tương tự), các màn đã sửa ở bước 4–5, `navigation/*` nếu làm
container transform.

**Xong khi**
- Hiệu ứng chạy khi ảnh động bật và tắt hẳn khi tắt (thêm test cho hàm quyết định có chạy hiệu ứng hay không, nếu tách
  được thành hàm thuần).
- Toàn bộ lệnh CI xanh. Ghi kết quả rà soát trợ năng vào mô tả PR.

---

## 7. Cách kiểm tra mỗi bước

1. `./gradlew spotlessApply` rồi lệnh CI ở mục 3. Nếu chỉ một vài test hỏng, chạy lại riêng chúng khi sửa, ví dụ
   `./gradlew testDebugUnitTest --tests "com.nxv.fundmate.feature.ledger.LedgerScreenTest"`.
2. Xem Preview trong Android Studio (sáng và tối), hoặc cài APK debug (`app/build/outputs/apk/debug/`, hoặc từ CI như
   mục 0.7).
3. Trên máy thật hoặc emulator: bật chế độ tối, đổi cỡ chữ lên lớn nhất, bật TalkBack, bật "Xoá ảnh động" và lướt
   qua các màn đã sửa.
4. Mở PR, chờ workflow `fundmate` xanh. Đừng merge khi CI chưa chạy xong.

---

## 8. Prompt mẫu để dán vào Claude Code

Dán nguyên khối dưới đây, đổi `<N>` thành số bước. Nên bật plan mode trước khi gửi.

```text
Đọc file apps/fundmate/docs/plans/2026-12-19-ui-refresh-a.md (kế hoạch nâng cấp giao diện FundMate theo phương án A).
Làm BƯỚC <N> trong mục 6, chỉ bước đó.

Trước khi sửa code:
1. Đọc mục 3 (quy ước), 4 (ràng buộc), 5 (hệ thống thiết kế) và "Nhật ký tiến độ" để biết các bước trước đã làm gì.
2. Đọc các file được liệt kê ở bước <N> và test liên quan trong app/src/test.
3. Trình bày kế hoạch ngắn: file nào sửa, component nào thêm, test nào thêm, test cũ nào có nguy cơ vỡ và cách giữ
   chúng. Chờ tôi đồng ý rồi mới sửa.

Khi làm:
- Tạo nhánh mới từ main tên ui-a/<N>-<mô tả ngắn>.
- Không đụng DB, repository, sao lưu; không xoá hay @Ignore test; giữ mọi testTag.
- Chạy ./gradlew spotlessApply rồi ./gradlew spotlessCheck detekt assembleDebug testDebugUnitTest lint --continue
  trong apps/fundmate. Nếu môi trường không build được Android thì nói rõ, chạy phần chạy được, để CI build.
- Cập nhật "Nhật ký tiến độ" cuối file plan.
- Commit và mở PR bằng tiếng Việt, tiêu đề "FundMate UI A<N>: ...". KHÔNG thêm bất kỳ dòng ghi công Claude nào vào
  commit hay PR (không Co-Authored-By, không "Generated with Claude Code", không link session, không "Requested by").

Cuối cùng trả lời tôi bằng tiếng Việt: link PR, tóm tắt diff theo từng file, test đã chạy và kết quả, việc còn lại.
```

Một vài biến thể hữu ích:
- Chỉ muốn xem cách làm: "Ở plan mode, đọc plan và cho tôi biết bước 3 nên chia component thế nào, chưa sửa gì."
- Nhờ agent chuyên: "Dùng agent compose-ui-expert làm bước 4 theo plan; xong thì dùng agent android-code-reviewer
  review diff."
- Khi CI đỏ: "CI của PR #… đỏ. Đọc log, tìm nguyên nhân gốc, sửa trên cùng nhánh, không tắt test."

---

## 9. Việc để sau (ngoài phạm vi)

- Công tắc "Dùng màu hình nền" trong cài đặt.
- Bước 7: màn Tổng quan và điều hướng 5 mục "Tổng quan · Sổ · [+] · Nhóm · Kế hoạch".
- Bàn phím số riêng có phím 000 ở màn Thêm giao dịch.
- Chủ đề "Tối huyền ảo" (phương án B) như một lựa chọn trong cài đặt.
- Container transform (shared element) từ nút + sang màn Thêm giao dịch: cần `SharedTransitionLayout` và đưa `AnimatedVisibilityScope` qua `FundMateApp`/`FundMateNavHost`/`LedgerScreen`; bước 6 giữ hiệu ứng mở màn mặc định.
- Cuộn ngang ở đầu màn Ví (từ bước 5b).
- Rà soát trên thiết bị thật: TalkBack, cỡ chữ 200%, chế độ tối từng màn (bước 6 chỉ rà bằng code và Preview).
- Biểu đồ cột 6 tháng (`MonthBarChart`) trên Sổ cá nhân: `LedgerViewModel` chỉ quan sát một tháng, cần thêm truy vấn thu/chi nhiều tháng ở repository (bước 4 không được đụng repository).

---

## Nhật ký tiến độ

Mỗi PR thêm một dòng: bước, link PR, ngày, ghi chú quan trọng (quyết định đã chọn, test nào đã chỉnh và vì sao).

| Bước | PR | Ngày | Ghi chú |
|---|---|---|---|
| 1 | [#17](https://github.com/Nxv201/AI-project/pull/17) | 2026-12-19 | Thêm Color/Type/Shape, `dynamicColor` mặc định `false`, `MoneyText` có `showSign`/`showArrow` và "đ" nhỏ hơn, font Be Vietnam Pro, `values-night`. Không sửa test cũ. Chữ trắng trên đầu sáng của gradient (#1DB980) chưa đạt 4.5:1 → dùng chữ lớn/đậm hoặc làm tối gradient ở bước 3. |
| 2 | [#18](https://github.com/Nxv201/AI-project/pull/18) | 2026-12-19 | Thêm `CategoryVisual.kt` (hàm thuần `categoryVisual`, `when` đủ 13 `DefaultCategory`, danh mục tự tạo: icon `Label`, màu theo `floorMod(id.hashCode(), 10)`) và `CategoryAvatar.kt` trong `core/designsystem`; áp vào dòng giao dịch, "Chi theo danh mục", `BudgetRow` (Sổ), `BudgetScreen` và chip chọn danh mục. Màu danh mục tách thành `val` có tên trong `Color.kt`. Version 0.2.0 (versionCode 2). Không sửa test cũ; thêm `CategoryVisualsTest`. |
| 3 | [#20](https://github.com/Nxv201/AI-project/pull/20) | 2026-12-19 | Thêm `HeroBalanceCard`, `SectionHeader`, `GroupedCard`, `EmptyState`, `DonutChart`, `RingProgress`, `MonthBarChart`, `BudgetBar` và `ChartMath.kt` (hàm thuần) trong `core/designsystem`; chưa màn nào dùng. Làm tối đầu sáng gradient (`#1DB980 → #0D8259`, tối `#138C63 → #118560`) để chữ trắng đạt 4.5:1 (4.82 và 4.62). `MoneyText` thêm tham số `color`. `BudgetBar` nhận `BudgetStatus` thay vì `(spent, limit)` để dùng lại `level`/`progress`. Version 0.3.0. Không sửa test cũ. |
| 4 | [#22](https://github.com/Nxv201/AI-project/pull/22) | 2026-12-19 | `LedgerScreen` dùng `HeroBalanceCard` (tổng ví, thu/chi tháng, nút "Ví", con mắt), thẻ Ngân sách (`SectionHeader` "Xem tất cả" + `BudgetBar`), thẻ "Chi theo danh mục" (`DonutChart` khi có từ 2 danh mục), giao dịch gom theo ngày thành thẻ (`DayHeader`, `groupedRowShape`), vuốt trái để xoá (vẫn giữ nút "Xoá <danh mục>"), `EmptyState`, FAB bo 16dp. Mã tách ra `LedgerSections.kt`, `LedgerTimeline.kt`. Trạng thái ẩn số dư lưu bằng DataStore (`UiPreferences`, `BalanceVisibilityViewModel` riêng, **không sửa `LedgerViewModel`**), mặc định hiện. `AddTransactionScreen`: công tắc Chi/Thu tô màu đỏ/xanh, ô số tiền to ở giữa (`AmountField` thêm `textStyle`), lưới danh mục dạng ô có `CategoryAvatar`, ngày dạng chip (`DateButton(asChip)`). Version 0.4.0 (versionCode 4). Test cũ không đổi điều kiểm chứng: `LedgerScreenTest` chỉ thêm `@Config(qualifiers = "w360dp-h1200dp")` vì thẻ số dư cao hơn làm dòng giao dịch nằm ngoài màn hình test mặc định (Compose chưa dựng); các con số 2/4/`LAST_ITEM_INDEX = 4` giữ nguyên. Biểu đồ cột 6 tháng chưa làm (xem mục 9). |
| 5a | [#23](https://github.com/Nxv201/AI-project/pull/23) | 2026-12-19 | Làm lại Quỹ nhóm và Nợ theo mockup (artifact 9cebab20). Thêm `InitialAvatar` (chữ cái đầu, màu theo hash tên, chữ trắng hoặc tối tuỳ độ tương phản), `BalanceSplitBar` + hàm thuần `splitBar` trong `ChartMath.kt`, gradient teal cho quỹ nhóm (`groupFundGradient`, đầu sáng làm tối `#0F766E → #0D8379` để chữ trắng đạt 4.5:1; mockup dùng `#14B8A6` chỉ đạt ~2.5:1). `GroupDetailScreen`: thẻ quỹ có hàng avatar chồng, nút "Nộp quỹ"/"Khoản chi" nền đen mờ 22% (nền trắng mờ làm chữ trắng tụt dưới 4.5:1), thẻ số dư thành viên có thanh hai phía, lịch sử có chấm thu/chi và dấu +/−. `GroupListScreen`: mỗi nhóm một thẻ + `EmptyState`. `DebtsScreen`: hai thẻ "Tôi cho vay"/"Tôi đang nợ", dòng theo người có `InitialAvatar`, `EmptyState`. Chuỗi mới trong `strings.xml`, bỏ 3 chuỗi không còn dùng. Version 0.5.0 (versionCode 5). Không sửa test cũ; thêm `InitialAvatarTest`, `SplitBarTest`, `GroupRedesignTest`, `DebtsScreenTest`. Tiết kiệm và Ví làm ở 5b. |
| 5b | [#24](https://github.com/Nxv201/AI-project/pull/24) | 2026-12-19 | `SavingsScreen`: thẻ \"Đã để dành\" gradient + thanh tiến độ chung (`SavingsTotals.of`, mỗi mục tiêu chỉ tính tới mức đích của nó, phần trăm làm tròn xuống), mỗi mục tiêu một thẻ có `RingProgress` (màu theo hash id, xanh thu khi đạt), huy hiệu \"Hoàn thành\", ô viền nét đứt \"+ Thêm mục tiêu mới\" (vẫn giữ FAB), `EmptyState`. Bỏ phần \"hạn\" của mockup vì `SavingsGoal` không có trường ngày hạn (không đụng DB). `WalletsScreen`: thẻ tổng gradient, mỗi ví là thẻ kiểu ngân hàng với gradient theo `WalletType` (`walletGradient`, mọi đầu màu đạt 4.5:1 với chữ trắng), thẻ tín dụng vẫn hiện dư nợ, hạn mức, hạn thanh toán (`CardSummary` thêm tham số `overLimitColor`, vượt hạn mức hiện chữ trắng đậm vì chữ đỏ trên nền đỏ không đọc được). Mã danh sách ví tách sang `WalletCards.kt` (detekt `TooManyFunctions`). Chưa làm cuộn ngang ở đầu màn Ví. Version 0.6.0 (versionCode 6). Không sửa test cũ. |
| 6 | [#25](https://github.com/Nxv201/AI-project/pull/25) | 2026-12-19 | Thêm `Motion.kt` (`shouldAnimate`, `countUpValue` thuần; `rememberReduceMotion` đọc `ANIMATOR_DURATION_SCALE`, `rememberCountUp` ~600ms, `rememberDrawProgress` ~700ms, `rememberHapticConfirm` dùng `HapticFeedbackType.Confirm`) và `Confetti.kt` (`confettiParticles` tất định theo seed, `ConfettiBurst` 36 hạt dưới 1 giây). Số dư `HeroBalanceCard` và thẻ "Đã để dành" đếm lên; `DonutChart`, `RingProgress` và thanh tiến độ chung vẽ dần; `animateItem()` cho dòng giao dịch, chuyển khoản, tiêu đề ngày, ví, nhóm, ngân sách, mục tiêu; rung nhẹ khi lưu giao dịch, nộp quỹ, khoản chi, khoản nợ; pháo hoa khi mục tiêu tiết kiệm chạm 100% lúc màn đang mở (mục đã đạt sẵn thì không bắn). Mọi hiệu ứng tắt khi "Xoá ảnh động". Không áp count-up cho thẻ quỹ nhóm và thẻ ví để `GroupTestTags.FUND` luôn là giá trị cuối. Chưa làm: container transform (xem mục 9). Version 0.7.0 (versionCode 7). Không sửa test cũ; thêm `MotionTest`. Môi trường không có JDK nên chưa build/test cục bộ, import sắp xếp tay, để CI kiểm tra. |
| 1.0.0 | [#26](https://github.com/Nxv201/AI-project/pull/26) | 2026-12-19 | Chỉnh cho khớp mockup sau khi người dùng xem bản 0.7.0 thấy chưa giống. So bằng ảnh chụp Robolectric cạnh mockup. Sổ: đầu trang "Xin chào / Tháng 12/2026" với nút tròn trắng, thẻ số dư sáng hơn (`#0B6E4F → #149E6C`) có hai viên thu/chi trắng mờ và nút "Ví" lên hàng trên, thẻ donut nhỏ (112dp, tổng dạng "2,61 tr" qua `VndFormatter.short`) cạnh chú thích tên + %, thẻ "Ngân sách" có tiêu đề và "Xem tất cả" bên trong, cảnh báo "Gần vượt ngân sách" màu cam đậm, bỏ tiêu đề "Giao dịch", bỏ nút thùng rác trên dòng (xoá bằng vuốt hoặc hành động trợ năng "Xoá <danh mục>"), FAB 60dp bo 20dp. Thanh điều hướng: nền trắng, icon tô đặc trên viên bạc hà khi chọn. Thêm giao dịch: công tắc Chi/Thu dạng viên tô đặc, số tiền to dạng chữ, lưới danh mục 4 cột, chip trắng (ngày, "Ví: …", "+ Ghi chú" mở hộp thoại, "+ Thêm danh mục"), **bàn phím số riêng** (1–9, 000, 0, xoá; giữ nút xoá để xoá hết) + nút Lưu cố định ở dưới. Quỹ nhóm: giữ gradient cũ (có test khoá độ tương phản 4.5:1), nút trắng mờ 18% thay vì đen mờ, nút tròn trắng trên thanh tiêu đề. Thanh tiêu đề mọi màn nằm trên nền màn hình; tab chính có tiêu đề đậm. Đánh đổi: chữ trắng nhỏ trên viên/nút trắng mờ chỉ đạt khoảng 3:1 (như mockup), dưới mức 4.5:1. Test: `HeroBalanceCardTest` chờ "+3.000.000đ" (viên thu có dấu +); `LedgerScreenTest` đổi 4 → 3 node "−50.000đ" (thẻ danh mục hiện % thay số tiền), `LAST_ITEM_INDEX` 4 → 3 (bỏ tiêu đề "Giao dịch"), bấm "Xoá Ăn uống" chuyển thành gọi hành động trợ năng cùng tên; thêm test `VndFormatter.short`. Version 1.0.0 (versionCode 8). |
| 1.1.0 | (PR này) | 2026-12-19 | Sửa UX theo góp ý sau 1.0.0. Bỏ hiệu ứng đếm số dư (`rememberCountUp`, `countUpValue`): số dư hiện ngay; biểu đồ chỉ vẽ dần lần đầu (`rememberSaveable`), cuộn lại không vẽ lại. Nhãn thẻ số dư ở Sổ đổi thành "Tổng số dư", cỡ 16sp (màn Ví vẫn là "Tổng các ví"). Chuyển cảnh giữa các màn: mờ vào 150ms, mờ ra 100ms (trước là mặc định 700ms). **Bàn phím tính tiền** `CalculatorKeypad` (+ − × ÷, 000, xoá, "=" gộp kết quả) với `AmountExpression` (BigDecimal, nhân chia trước, chia làm tròn đồng, kết quả âm/chia 0 báo "Không hợp lệ"); dùng ở Thêm giao dịch và mọi `AmountField` (mở bottom sheet thay bàn phím thiết bị). Nợ: thẻ "Tôi cho vay"/"Tôi đang nợ" từ 10 triệu viết gọn ("30 tr", "1,2 tỷ") với số đầy đủ nhỏ bên dưới (`MoneyText(short = true)`). Xoá danh mục tự tạo: nhấn giữ ô danh mục ở Thêm giao dịch, hộp thoại xác nhận; các khoản của danh mục chuyển sang "Khác" cùng loại, ngân sách của nó bị xoá, làm trong một transaction Room (`CategoryDao.deleteMovingTransactions`, không đổi schema). Giao dịch: nhấn giữ dòng mở bảng "Sửa khoản / Sao chép sang ngày khác / Xoá" (`LedgerRowActions.kt`); sao chép chọn ngày (không quá hôm nay), giữ loại, số tiền, danh mục, ghi chú, ví (ví đã lưu trữ thì sang ví mặc định), có snackbar báo. Bấm dòng vẫn mở Sửa, vuốt trái vẫn xoá. Version 1.1.0 (versionCode 9). Không sửa điều kiểm chứng của test cũ; bỏ 3 test count-up cùng code; thêm test cho biểu thức, xoá danh mục, sao chép, bảng thao tác, thẻ nợ. |
