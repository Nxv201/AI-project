# FundMate: kiến trúc ban đầu

Tài liệu đi kèm `docs/SPEC.md`. Phạm vi: MVP local-first (lát cắt 1 đến 4), chưa có mạng.

## 1. Ràng buộc và stack

| Chủ đề | Lựa chọn |
|---|---|
| Build | Gradle 9.9.4, AGP 9.5.3 (Kotlin tích hợp sẵn, không cần plugin `kotlin-android`), Kotlin 2.4.21 + plugin `kotlin.plugin.compose`, KSP 2.3.16, version catalog `gradle/libs.versions.toml`. Kotlin 2.5.0 đã ra nhưng Hilt 2.61 chưa đọc được metadata của nó |
| SDK | minSdk 26, compileSdk 37.2 (thư viện AndroidX mới yêu cầu), targetSdk 37 |
| UI | Jetpack Compose + Material 3, một Activity, Navigation Compose route type-safe (`@Serializable`) |
| Kiến trúc | MVVM/UDF: ViewModel expose `StateFlow<UiState>`, nhận sự kiện qua hàm `onXxx()` |
| DI / dữ liệu | Hilt (KSP), Room (KSP, `room { schemaDirectory("$projectDir/schemas") }`), coroutines + Flow |
| Tiền | `Long` đồng VND, không dùng `Double`. Package gốc `com.nxv.fundmate` |

## 2. Cấu trúc: một module `:app`, chia package theo feature

```mermaid
graph TD
  subgraph app[":app  com.nxv.fundmate"]
    MainActivity --> nav[navigation: FundMateNavHost, routes]
    nav --> ledger[feature.ledger]
    nav --> groups[feature.groups]
    ledger --> data[core.data: repositories]
    groups --> data
    ledger --> ds[core.designsystem]
    groups --> ds
    nav --> scan[feature.scan]
    scan --> qr[core.qr: đọc mã QR từ camera và ảnh]
    scan --> payment
    ledger --> payment[core.payment: hiểu mã thanh toán, Kotlin thuần]
    banking[core.banking: mở app ngân hàng] --> payment
    groups --> domain[core.domain: calculators, Kotlin thuần]
    data --> db[core.database: entities, DAOs, FundMateDatabase]
    data --> model[core.model: Kotlin thuần]
    domain --> model
    ledger --> model
    groups --> model
    payment --> model
  end
```

```
com.nxv.fundmate/
  FundMateApplication.kt (@HiltAndroidApp), MainActivity.kt, navigation/
  core/model/         Transaction, Category, Group, Member, Contribution, GroupExpense, ... (không import android.*)
  core/domain/        SplitCalculator, GroupBalanceCalculator (không import android.*)
  core/payment/       PaymentQr (đọc mã VietQR, viết số tiền vào mã), BankDirectory (BIN sang tên ngân hàng), BankApp và BankLauncher (app mở được để trả tiền) (không import android.*)
  core/banking/       AndroidBankLauncher (gọi app ngân hàng bằng intent), di/BankingModule
  core/qr/            QrFrameAnalyzer (khung hình camera, dùng zxing-cpp), QrImageReader (ảnh đã chọn, dùng ZXing); QrDecoder không import android.*
  core/database/      entity/, dao/, FundMateDatabase, Converters, di/DatabaseModule
  core/data/          LedgerRepository, GroupRepository (tiền của nhóm), GroupAdminRepository (tên nhóm, thành viên và số dư của họ, xoá nhóm) (interface) + OfflineFirst*Repository, di/DataModule, TimeProvider
  core/designsystem/  FundMateTheme, MoneyText, AmountField, ActionItem (một việc trong bảng trượt), groupedRowShape, định dạng VND
  feature/ledger/     LedgerScreen + LedgerViewModel, AddTransactionScreen + ViewModel
  feature/scan/       ScanScreen + ScanViewModel, ScanCamera (CameraX), CameraPermission
  feature/groups/     GroupList, GroupDetail, GroupForm (tạo và sửa nhóm), AddContribution (đóng quỹ và thu khác), AddExpense, Payout (trả lại tiền) (Screen + ViewModel), MemberPicker (chọn nhiều người), PersonalWalletPicker và MyWallets (chọn ví của "tôi"), GroupMembersCard, MemberSheet (bảng của một thành viên), GroupHistory, GroupDetailMenu (sửa, xoá nhóm), DeleteEntryDialog, GroupDetailActions
```

Quy tắc phụ thuộc (kiểm tra khi review): `feature.*` không gọi DAO trực tiếp; `feature.ledger` và `feature.groups` không import lẫn nhau; `core.model`, `core.domain` và `core.payment` không import `android.*`, Room hay Hilt.

### Khi nào tách module (trigger)
Tách khi xảy ra **một** trong các điều sau: có feature thứ 3 trở lên (ví dụ ngân sách, báo cáo), bắt đầu làm đồng bộ (thêm `:core:network`), có người thứ hai cùng code, hoặc build incremental `:app` vượt khoảng 1 phút. Khi đó các package hiện có chuyển gần như nguyên vẹn thành module, build logic dùng chung đặt trong convention plugin ở `build-logic/`:

```mermaid
graph TD
  app[":app"] --> fl[":feature:ledger"]
  app --> fg[":feature:groups"]
  fl --> data[":core:data"]
  fg --> data
  fl --> dsys[":core:designsystem"]
  fg --> dsys
  fg --> dom[":core:domain (JVM)"]
  data --> db[":core:database"]
  data --> model[":core:model (JVM)"]
  dom --> model
  data -. "sau này" .-> net[":core:network"]
```

## 3. Trách nhiệm từng lớp

- **UI (Compose)**: Screen stateless nhận `UiState` + lambda; một composable `XxxRoute` lấy ViewModel qua `hiltViewModel()` và `collectAsStateWithLifecycle()`. Không có logic tiền ở UI.
- **ViewModel**: gộp các Flow từ repository bằng `combine` thành `UiState` (`stateIn(viewModelScope, WhileSubscribed(5_000), Loading)`). Dữ liệu form nháp lưu trong `SavedStateHandle` để sống sót khi process bị kill; tham số route đọc qua `savedStateHandle.toRoute<T>()`.
- **Domain (`core.domain`)**: hàm thuần, không I/O. `SplitCalculator.split(amount, participantIds)` áp dụng quy tắc phần dư (người đầu danh sách gánh thêm 1 đồng); số âm thì `signedAmounts` chia trị tuyệt đối rồi đổi dấu. `GroupBalanceCalculator.calculate(contributions, expenses, shares)` trả về `GroupBalance(fund, perMember)`. Chưa tạo lớp use case: chỉ thêm khi cùng một logic lặp ở hai ViewModel.
- **Data (`core.data`)**: repository là nguồn sự thật duy nhất; expose `Flow<List<Model>>` và hàm `suspend` để ghi. Ánh xạ Entity sang Model ở đây. Mọi thao tác ghi nhiều bảng dùng `database.withTransaction { }`. Việc ghép nặng (khoản chi với phần chia của cả nhóm) chạy ở `Dispatchers.Default` bằng `flowOn`, đặt trong repository để test ViewModel vẫn chạy tức thì.
- **Database (`core.database`)**: Room entity, DAO (đọc trả `Flow`, ghi `suspend`), schema xuất ra `app/schemas/` và được commit.

## 4. Room entities (bảng chính)

Khoá chính là `id: String` (UUID) để sau này đồng bộ nhiều máy không bị trùng id. Mọi bảng có `createdAt`, `updatedAt` (epoch millis). Ngày nghiệp vụ là `epochDay: Long` (`LocalDate.toEpochDay()`), lọc theo tháng bằng khoảng `epochDay`.

| Entity | Trường chính | Ghi chú |
|---|---|---|
| `TransactionEntity` | id, type (`INCOME`/`EXPENSE`), amount: Long (> 0), category: String (key của enum `Category`), note, epochDay, sourceContributionId: String?, payeeKey, awaitingQr, askedAt | Index unique trên `sourceContributionId`; FK tới contribution `ON DELETE CASCADE`. Khoản trả bằng QR: `payeeKey` là người nhận; `awaitingQr` là mã đã đưa sang app ngân hàng, khác null khi chưa ai xác nhận đã chuyển; `askedAt` là lần đầu hỏi |
| `GroupEntity` | id, name | |
| `MemberEntity` | id, groupId (FK CASCADE), name, role (`TREASURER`/`MEMBER`), isMe, position: Int, leftEpochDay: Long? | "Đúng một `isMe` mỗi nhóm" được repository đảm bảo (Room không hỗ trợ partial unique index qua annotation) và có test. `leftEpochDay` là ngày nghỉ, null khi đang tham gia |
| `ContributionEntity` | id, groupId (FK CASCADE), memberId (FK RESTRICT), amount, epochDay, note | `amount` âm là tiền trả lại thành viên |
| `GroupExpenseEntity` | id, groupId (FK CASCADE), title, amount, paidByMemberId: String? (FK RESTRICT; `null` = trả từ quỹ), epochDay, note, kind | `kind`: `EXPENSE`, `INCOME` (thu khác, số âm), `SHARE_OUT` (số dư của người đã nghỉ chia cho người ở lại) |
| `ExpenseShareEntity` | expenseId (FK CASCADE), memberId (FK RESTRICT), position: Int, shareAmount: Long | PK (expenseId, memberId); tổng `shareAmount` và tiền khách = `amount`; mỗi phần bằng 0 hoặc cùng dấu với `amount` |

`Category` là enum trong code (ví dụ `FOOD`, `TRANSPORT`, `SALARY`, `GROUP_FUND` hiển thị "Quỹ nhóm"); lưu bằng key String, không lưu ordinal. Enum lưu qua `TypeConverter` dạng tên.

**Liên kết sổ cá nhân**: `GroupRepository.addContributions()` trong cùng một `withTransaction`: chèn mọi `ContributionEntity` của lần lưu; với member có `isMe = true` thì có thêm `TransactionEntity(EXPENSE, GROUP_FUND, note = "Đóng quỹ <tên nhóm>", sourceContributionId = contribution.id)`. Xoá contribution thì khoản chi cá nhân bị xoá theo (CASCADE). Ở sổ cá nhân, khoản có `sourceContributionId` chỉ được sửa và xoá từ phía nhóm. `syncPersonalEntry` (`core/data/GroupPersonalEntry.kt`) là chỗ duy nhất ghi khoản liên kết, luôn chạy trong transaction ghi khoản đóng: đã có thì sửa tại chỗ (giữ mã, giờ tạo, ghi chú), chưa có thì tạo, khoản không còn của "tôi" thì xoá. `NewContribution.personal` (`PersonalEntry`) nói ghi vào đâu: `Default` là ví đang ghi, chưa có thì ví mặc định; `InWallet` là một ví cụ thể, ví đã lưu trữ chỉ nhận khi khoản đang ở đó; `None` là không ghi. `Contribution.personal` cho màn hình biết khoản đó có khoản liên kết hay không. `WalletDao.lastUsedActiveId` bỏ qua khoản liên kết, nên đóng quỹ không làm đổi ví mặc định.

**Sửa khoản của nhóm**: hai form dùng chung cho ghi mới và sửa. Route có thêm `contributionId`, `incomeId` (thu khác) hoặc `expenseId`; ViewModel nạp khoản đó vào bản nháp đúng một lần (khoá `loaded` trong `SavedStateHandle`), còn bản đang lưu thì đọc lại mỗi khi mở để biết khoản đã bị xoá. `updateContribution` và `updateExpense` dùng `@Update`, không `REPLACE`, vì `REPLACE` xoá dòng cũ và kéo theo khoản cá nhân hoặc phần chia. Sửa khoản chi thì xoá hết phần chia và khách rồi chia lại.

**Ghi cùng lần**: một lần gọi `addContributions()` chỉ lấy giờ một lần, nên mọi khoản của nó có cùng `createdAt`. Hộp hỏi xoá dựa vào đó để tìm các khoản ghi cùng lần (`savedTogether`), không cần thêm cột hay bảng.

**Đổi thành viên**: form `GroupForm` dùng chung cho tạo và sửa nhóm. `GroupAdminRepository.updateGroup()` nhận **cả danh sách đang tham gia sau khi sửa** và làm mọi thứ trong một transaction: ai không còn trong danh sách mà đã có khoản thì có `leftEpochDay`, chưa có khoản nào thì xoá; người mới đứng sau vị trí lớn nhất của cả nhóm, kể cả người đã nghỉ. `position` của người cũ không bao giờ đổi, vì nó quyết định ai gánh đồng lẻ khi khoản cũ được lưu lại. `observeMembers()` trả đủ mọi người, kể cả đã nghỉ, để khoản cũ còn tên; màn hình tự lọc (`activeMembers`, `pickable`). Số dư ở form này lấy bằng một câu SQL (`MemberDao.balances`), không nạp lịch sử; `GroupInvariantTest` giữ cho nó luôn bằng `GroupBalanceCalculator`.

**Bảng thành viên và lịch sử**: `GroupBalanceCalculator.statement()` tách số dư của một người thành từng nguồn từ lịch sử đã có sẵn trong `UiState`, chỉ tính khi mở bảng; `GroupInvariantTest` giữ cho tổng luôn bằng số dư. "Đóng gần nhất" (`Success.lastPaid`) tính một lần cho mỗi lần có dữ liệu mới. Lịch sử là từng mục của `LazyColumn` (`groupHistory`), nên nhóm có hàng trăm khoản cũng chỉ dựng các dòng đang thấy. Route `EditGroupRoute` và `AddContributionRoute` nhận việc cần làm sẵn (`leaveId`, `bringBackId`, `renameId`, `forMemberId`, `owed`); ViewModel làm đúng một lần, sau đó bản nháp là chính.

**Trả lại tiền**: là contribution có `amount` âm, ghi qua chính `addContributions()` và `updateContribution()`; sửa thì không đổi dấu, không đổi người. Với "tôi", `syncPersonalEntry` ghi `TransactionEntity(INCOME, OTHER_INCOME)` bằng số trả lại trừ phần ứng chưa hoàn, vì lúc ứng sổ cá nhân không ghi gì. Phần này là `openAdvance` tính trên `MemberDao.advanceMoves`: mỗi lần ứng cộng vào, mỗi lần trả lại trừ phần không ghi sổ, theo `createdAt`, không xuống dưới 0, dừng trước khoản đang lưu. Vì vậy lưu lại một khoản không đổi gì thì số ghi sổ giữ nguyên, dù "tôi" đã ứng thêm sau đó. Form đọc trước cùng số này bằng `GroupAdminRepository.payoutInfo()`, nhưng lúc lưu luôn tính lại trong transaction. `GroupInvariantTest` kiểm: số dư ví trong app lệch tiền thật đúng bằng phần ứng chưa hoàn.

**Xoá nhóm**: `deleteGroup()` gỡ `sourceContributionId` của các khoản cá nhân trước, rồi xoá khoản chi, khoản đóng, thành viên, nhóm. Không xoá thẳng `fund_groups`, vì CASCADE sẽ kéo theo khoản cá nhân. Trong lúc xoá, `GroupDetailViewModel` phát `Loading` rồi `Deleted` thay cho dữ liệu, để màn hình không kịp hiện "Không tìm thấy nhóm này". Khoản đã gỡ liên kết không còn phân biệt được với khoản ghi tay nên `lastUsedActiveId` lại tính nó; chấp nhận, vì chỉ đổi ví chọn sẵn cho tới lần ghi tay tiếp theo, còn muốn tránh thì phải thêm cột.

**Thu khác**: `addExpense()` và `updateExpense()` với `NewGroupExpense.kind = INCOME`. Số tiền đưa vào luôn dương, repository tự đổi dấu khi lưu; không có người trả, không có khách. Sửa thì không đổi `kind`. Màn hình dùng chung form với đóng quỹ (`AddContributionViewModel`); mỗi loại giữ danh sách người được chọn riêng trong bản nháp, của thu khác để null là "mọi người".

**Để lại cho nhóm, nhóm gánh phần nợ**: `GroupAdminRepository.shareOutBalance()` là chỗ duy nhất tạo `kind = SHARE_OUT`. Người đã nghỉ là "người trả" của số −số dư, nên họ về 0 mà quỹ không đổi; số dư đọc bên trong transaction. Chỉ xoá được, không sửa được, vì số tiền là số dư lúc đó. ViewModel chạy nó trong `NonCancellable`, vì bảng thành viên đóng ngay khi bấm.

**Tab Nợ**: số dư của "tôi" ở mọi nhóm lấy bằng một câu SQL (`MemberDao.observeMine`, qua `GroupAdminRepository.observeMyBalances()`), chỉ đọc các dòng của "tôi" qua chỉ mục có sẵn, không nạp lịch sử của nhóm nào.

**Số âm và `kind`**: có từ Room 18 và sao lưu 14. Cách lưu được chọn sao cho công thức quỹ và số dư không phải sửa dòng nào. Màn hình không tự so dấu mà dùng `Contribution.isPayout` và `GroupExpense.kind`. File sao lưu được kiểm dấu theo từng `kind` trước khi ghi (`checkGroupEntries`). `title` của hai `kind` này chỉ để file sao lưu đọc được, màn hình chọn chữ theo `kind`.

**Nếu sau này chi quỹ bằng QR**: khoản đang chờ chuyển tiền không được tính vào quỹ, nên phải lọc ở bốn chỗ: SQL của quỹ (`GroupDao.observeGroupsWithFund`), SQL của số dư (`MEMBER_BALANCE_SQL`), `GroupBalanceCalculator` và báo cáo. Khoản "ứng cho quỹ" đã ghi vào ví cá nhân thì không được tính là phần ứng chưa hoàn (`MemberDao.advanceMoves`).

## 5. Luồng dữ liệu: "ghi một khoản chi nhóm"

1. `AddExpenseScreen` (route `AddExpenseRoute(groupId)`) gửi sự kiện: số tiền, tiêu đề, người trả (quỹ hoặc member), danh sách người tham gia (theo `position`).
2. `AddExpenseViewModel` validate (amount > 0, ít nhất 1 người tham gia), cập nhật `UiState(isSaving = true)`, gọi `groupRepository.addExpense(input)`.
3. `OfflineFirstGroupRepository.addExpense`: gọi `SplitCalculator.signedAmounts` (chia đều, giữ dấu của số tiền: thu khác lưu số âm) để có phần chia từng người, rồi trong `withTransaction` chèn `GroupExpenseEntity` và các `ExpenseShareEntity`.
4. Room phát lại các Flow liên quan; `GroupDetailViewModel` đang `combine(contributions, expenses, shares, members)` gọi `GroupBalanceCalculator` và phát `UiState` mới (quỹ còn lại, số dư từng người, lịch sử).
5. `AddExpenseViewModel` phát sự kiện "đã lưu" qua state (`savedExpenseId != null`), UI gọi `navController.popBackStack()`.

Ví dụ trong spec (quỹ 800.000đ, chi 300.000đ cho 3 người) là test đơn vị đầu tiên của `GroupBalanceCalculator`.

## 6. Quyết định và đánh đổi

| Quyết định | Đánh đổi | Phương án bị loại |
|---|---|---|
| Một module `:app`, package theo feature | Dễ học, ít cấu hình Gradle; nhưng ranh giới chỉ dựa vào quy ước, không do compiler kiểm | Đa module ngay từ đầu: đúng hướng lâu dài nhưng quá nặng cho người mới khi mới có 2 feature |
| Repository là interface + `OfflineFirst*` impl | Thêm một lớp; đổi lại có thể thêm remote source/WorkManager sau và dùng fake trong test ViewModel | ViewModel gọi DAO thẳng: nhanh hơn nhưng khoá chặt vào Room |
| Id UUID String | Index lớn hơn, khó đọc khi debug | `Long` autoGenerate: đơn giản nhưng phải migrate toàn bộ khoá khi có đồng bộ |
| Lưu `shareAmount` khi ghi | Có dữ liệu suy ra; nhưng lịch sử không đổi nếu quy tắc chia thay đổi, và "chia không đều" sau này không cần đổi schema | Tính phần chia lúc đọc: không dư thừa nhưng phụ thuộc thứ tự và quy tắc hiện tại |
| Tính số dư bằng Kotlin thuần ở màn chi tiết nhóm, bằng SQL ở nơi chỉ cần con số (`MEMBER_BALANCE_SQL`: tab Nợ, form Sửa nhóm, trả lại tiền, để lại hoặc gánh nợ) | Màn chi tiết đã nạp cả lịch sử để hiện nên cộng luôn tại chỗ, test JVM dễ. Nơi khác mà nạp cả lịch sử chỉ để lấy một số thì tốn pin và CPU. Đổi lại một luật có hai bản; `GroupInvariantTest` so hai bản sau hàng trăm thao tác ngẫu nhiên | Chỉ Kotlin: tab Nợ phải đọc mọi khoản của mọi nhóm. Chỉ SQL: bảng "số dư từ đâu ra" khó viết và khó test |
| Entity tách khỏi Model | Phải viết mapper | Dùng Entity làm Model: ít code nhưng Room lọt vào domain và UI |
| Danh mục là enum cố định | Không cho người dùng tự tạo danh mục | Bảng `category`: linh hoạt nhưng ngoài phạm vi MVP |
| Chưa có soft delete (`deletedAt`) | Khi làm đồng bộ cần thêm cột và migration | Thêm ngay: mọi query phải lọc thêm, phức tạp không cần thiết lúc này |
| Không có lớp use case | Ít file hơn; logic nằm ở calculator và repository | Use case cho mọi thao tác: chuẩn mực nhưng toàn lớp chuyển tiếp rỗng |

## 7. Chất lượng

Android Lint (`warningsAsErrors`), detekt 1.23.8 (classpath riêng ép về Kotlin 2.0.21 vì detekt 1.x chưa hỗ trợ Kotlin 2.4), Spotless + ktlint (`./gradlew spotlessApply` để tự sửa). CI: `.github/workflows/fundmate.yml`.

## 7b. Chiến lược test

- JVM unit test: `SplitCalculator`, `GroupBalanceCalculator` (ví dụ trong spec, phần dư, người ứng tiền), ViewModel dùng `FakeLedgerRepository`/`FakeGroupRepository` + `kotlinx-coroutines-test` + Turbine.
- Room test với in-memory database (instrumented hoặc Robolectric): DAO, `addContributions` của "tôi" tạo đúng khoản chi cá nhân, CASCADE khi xoá.
- `TimeProvider` được inject để test cố định "hôm nay" và "tháng này". Migration test bằng `MigrationTestHelper` từ schema đã xuất (từ version 2).

## 8. Bước triển khai đầu tiên (cho android-planner)

Lát cắt 1 = sổ cá nhân:
1. (Đã xong trong `/droid-project-setup`) Khởi tạo Gradle root: `settings.gradle.kts`, wrapper, `libs.versions.toml` (AGP, Kotlin, KSP, Compose BOM, Hilt, Room, Navigation, kotlinx.serialization, test libs); kiểm tra `./gradlew assembleDebug` chạy được với app trống.
2. `FundMateApplication` (Hilt), `MainActivity`, `FundMateTheme`, `FundMateNavHost` với bottom bar 2 tab (Cá nhân, Nhóm; tab Nhóm tạm là placeholder).
3. `core.model`: `Transaction`, `TransactionType`, `Category`; formatter VND trong `core.designsystem` + test.
4. `core.database`: `FundMateDatabase` v1 chỉ có `TransactionEntity` (để sẵn cột `sourceContributionId` nullable, FK thêm ở version 2), `TransactionDao`, schema export; DAO test.
5. `core.data`: `LedgerRepository` + `OfflineFirstLedgerRepository`, `TimeProvider`, Hilt modules.
6. `feature.ledger`: `LedgerViewModel` (danh sách + số dư tháng này, xoá), `AddTransactionViewModel` (form trong `SavedStateHandle`); test với fake repository theo tiêu chí chấp nhận 1.
7. Kiểm thủ công: thêm, xoá, xoay màn hình, "Don't keep activities".

Các lát cắt sau: 2 = Group/Member (DB v2 + migration), 3 = Contribution/Expense + `SplitCalculator`, 4 = `GroupBalanceCalculator` + liên kết sổ cá nhân.

## 9. Câu hỏi mở

Không còn câu nào. Câu cũ "khi 'tôi' ứng tiền trả hộ nhóm có ghi khoản chi cá nhân không" đã chốt là không ghi; khi được trả lại phần đó cũng không ghi thu, xem "Trả lại tiền" ở mục 4.
