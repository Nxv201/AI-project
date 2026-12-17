# Kế hoạch: Lát cắt 1, sổ cá nhân (2026-12-17)

Nguồn: `docs/SPEC.md`, `docs/architecture.md` mục 8 (bước 1 Gradle đã xong). Package gốc `com.nxv.fundmate`, mọi file dưới `app/src/main/java/com/nxv/fundmate/` (test: `app/src/test/java/com/nxv/fundmate/`). Lệnh chạy từ `apps/fundmate`.

## Câu hỏi mở (đã chọn mặc định, không chặn việc làm)
1. Xoá: vuốt hoặc nút xoá, có Snackbar "Hoàn tác" hay xoá ngay? Mặc định: xoá ngay + Snackbar hoàn tác (chèn lại cùng entity).
2. Cho chọn ngày tương lai? Mặc định: không (DatePicker chặn ngày > hôm nay).
3. Ghi chú có bắt buộc/giới hạn độ dài? Mặc định: tuỳ chọn, tối đa 200 ký tự.
4. Số tiền tối đa? Mặc định: 999.999.999.999đ (12 chữ số, tránh tràn `Long` khi cộng tổng).

## Tiêu chí chấp nhận
- AC1: Given sổ trống, When thêm khoản chi 50.000đ danh mục "Ăn uống" (FOOD) ngày hôm nay, Then danh sách tháng này có khoản đó và tóm tắt: thu 0đ, chi 50.000đ, số dư −50.000đ.
- AC2: Given form thêm khoản, When số tiền trống hoặc 0, Then nút Lưu bị vô hiệu/hiện lỗi "Số tiền phải lớn hơn 0" và không có gì được ghi.
- AC3: Given tháng có thu 100.000đ và chi 50.000đ, When xoá khoản chi, Then khoản đó biến mất và số dư thành 100.000đ.
- AC4: Given đang nhập dở form (loại, số tiền, danh mục, ghi chú, ngày), When xoay màn hình hoặc process bị kill rồi mở lại, Then form còn nguyên; các khoản đã lưu vẫn còn sau khi tắt app.
- AC5: Given khoản thuộc tháng trước, When mở sổ, Then không hiện trong danh sách và không tính vào tóm tắt tháng này. Danh sách sắp xếp mới nhất trước (epochDay giảm dần, rồi createdAt giảm dần).

## Thay đổi cần lưu ý
- Room: tạo `FundMateDatabase` **version 1**, `exportSchema = true`, commit `app/schemas/com.nxv.fundmate.core.database.FundMateDatabase/1.json`. Chưa có migration (FK `sourceContributionId` thêm ở v2).
- Không thêm permission, không đổi manifest (Application đã khai báo), **không thêm dependency** (catalog đã có Room, Hilt, Turbine, Robolectric, compose-ui-test).
- Thêm `app/src/test/resources/robolectric.properties` (`sdk=36`) nếu Robolectric 4.18.1 chưa hỗ trợ targetSdk 37.

## Nhiệm vụ

- [x] **T1. core.model + định dạng VND**
  Tạo `core/model/TransactionType.kt` (INCOME, EXPENSE), `core/model/Category.kt` (enum có thuộc tính `type`; chi: FOOD, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH, GROUP_FUND, OTHER_EXPENSE; thu: SALARY, BONUS, OTHER_INCOME; hàm `forType(type)`), `core/model/Transaction.kt` (id, type, amount: Long, category, note, date: LocalDate, sourceContributionId: String?), `core/model/MonthSummary.kt` (income, expense, balance + `from(List<Transaction>)` thuần Kotlin). `core/designsystem/VndFormatter.kt`: `format(Long)` → "50.000đ", âm → "−50.000đ" (U+2212), tự chèn dấu chấm, không phụ thuộc `Locale` máy. Không import `android.*` trong `core.model`.
  Check: `VndFormatterTest` (0, 50_000, 1_234_567, âm, 999_999_999_999), `MonthSummaryTest` (AC1, AC3 ở mức số); `./gradlew :app:testDebugUnitTest --tests "*VndFormatterTest" --tests "*MonthSummaryTest"`.

- [x] **T2. core.database: entity, DAO, DB v1**
  Tạo `core/database/entity/TransactionEntity.kt` (bảng `transactions`: id String PK UUID, type String, amount Long, category String (tên enum), note String, epochDay Long, sourceContributionId String? + unique index, createdAt, updatedAt; index `epochDay`), `core/database/dao/TransactionDao.kt` (`observeBetween(startEpochDay, endEpochDay): Flow<List<TransactionEntity>>` ORDER BY epochDay DESC, createdAt DESC; `suspend upsert`, `suspend deleteById`), `core/database/FundMateDatabase.kt` (v1, exportSchema), `core/database/di/DatabaseModule.kt` (Hilt, singleton DB + DAO). Lưu enum bằng tên (mapper ở T3, không cần TypeConverter cho v1).
  Check: `TransactionDaoTest` (Robolectric + `Room.inMemoryDatabaseBuilder`): lọc đúng khoảng tháng, thứ tự mới nhất trước, xoá; `./gradlew :app:testDebugUnitTest --tests "*TransactionDaoTest"` và file schema `1.json` được sinh ra.

- [x] **T3. core.data: repository + TimeProvider**
  Tạo `core/data/TimeProvider.kt` (interface `today(): LocalDate`, `nowMillis(): Long` + `SystemTimeProvider`), `core/data/LedgerRepository.kt` (`observeMonth(YearMonth): Flow<List<Transaction>>`, `suspend add(NewTransaction)`, `suspend delete(id)`, `suspend restore(Transaction)`), `core/data/OfflineFirstLedgerRepository.kt` (sinh UUID, set createdAt/updatedAt, mapper Entity ↔ Model, `require(amount > 0)`), `core/data/di/DataModule.kt` (`@Binds` repository, TimeProvider).
  Check: `OfflineFirstLedgerRepositoryTest` (Robolectric, in-memory DB, fake TimeProvider): add rồi observe trả về model đúng; `./gradlew :app:testDebugUnitTest --tests "*OfflineFirstLedgerRepositoryTest" :app:assembleDebug` (Hilt graph biên dịch được).

- [x] **T4. Hạ tầng test + LedgerViewModel**
  Tạo test `testing/MainDispatcherRule.kt`, `testing/FakeLedgerRepository.kt` (MutableStateFlow), `testing/FakeTimeProvider.kt`. Tạo `feature/ledger/LedgerUiState.kt` (Loading | Success(summary, items)), `feature/ledger/LedgerViewModel.kt` (`observeMonth(YearMonth.from(today))` → `map` thành UiState, `stateIn(WhileSubscribed(5_000), Loading)`; `onDelete(id)`, `onUndoDelete()`; khoản có `sourceContributionId` không cho xoá).
  Check: `LedgerViewModelTest` (Turbine): sổ trống → Success rỗng; AC1; AC3; AC5; `./gradlew :app:testDebugUnitTest --tests "*LedgerViewModelTest"`.

- [x] **T5. AddTransactionViewModel**
  Tạo `feature/ledger/AddTransactionUiState.kt`, `feature/ledger/AddTransactionViewModel.kt`. Form nháp trong `SavedStateHandle` (type, amountText chỉ chữ số tối đa 12, category tên enum, note, epochDay; mặc định EXPENSE, FOOD, hôm nay); đổi type thì reset category về mặc định của type; `onSave()` validate amount > 0, set `isSaving`, gọi repository, đặt `saved = true`.
  Check: `AddTransactionViewModelTest`: AC2 (0/trống không gọi repo, có lỗi), AC1 lưu đúng, AC4 (tạo VM mới từ cùng `SavedStateHandle` giữ nguyên form), đổi type reset category; `./gradlew :app:testDebugUnitTest --tests "*AddTransactionViewModelTest"`.

- [x] **T6. UI sổ cá nhân**
  Tạo `core/designsystem/MoneyText.kt` (màu thu/chi, dùng VndFormatter), `feature/ledger/CategoryLabels.kt` (`@StringRes` cho từng Category), `feature/ledger/LedgerScreen.kt` (stateless: thẻ tóm tắt, `LazyColumn` với `key = id`, `SwipeToDismissBox` + nút xoá, trạng thái trống, FAB, Snackbar hoàn tác) + `LedgerRoute` (`hiltViewModel`, `collectAsStateWithLifecycle`). Chuỗi vào `res/values/strings.xml`; thêm `testTag` cho danh sách/trạng thái trống.
  Check: `LedgerScreenTest` (Robolectric + `createComposeRule`): trạng thái trống hiện thông báo; Success hiện "−50.000đ" và dòng "Ăn uống"; `./gradlew :app:testDebugUnitTest --tests "*LedgerScreenTest"`.

- [x] **T7. UI thêm khoản**
  Tạo `feature/ledger/AddTransactionScreen.kt` (SegmentedButton Thu/Chi, ô số tiền bàn phím số hiển thị phân cách nghìn, `FilterChip` danh mục theo type, ghi chú, `DatePickerDialog` chặn ngày tương lai, nút Lưu disable khi không hợp lệ) + `AddTransactionRoute` (gọi `onSaved` khi `saved == true`). Tạo `core/designsystem/AmountField.kt`.
  Check: `./gradlew :app:assembleDebug :app:lintDebug` (warningsAsErrors), xem `@Preview`.

- [x] **T8. Navigation + bottom bar**
  Sửa `navigation/FundMateNavHost.kt`, xoá `navigation/HomeRoute.kt`, tạo `navigation/Routes.kt` (`LedgerRoute`, `GroupsRoute`, `AddTransactionRoute` `@Serializable`), `navigation/FundMateApp.kt` (Scaffold + `NavigationBar` 2 tab "Cá nhân"/"Nhóm", `saveState/restoreState`, `launchSingleTop`, ẩn bar ở AddTransaction), `feature/groups/GroupsPlaceholderScreen.kt`; sửa `MainActivity.kt` gọi `FundMateApp()`.
  Check: `./gradlew :app:testDebugUnitTest :app:lintDebug detekt spotlessCheck :app:assembleDebug`; kiểm thủ công: AC1, AC3, xoay màn hình giữa form, bật "Don't keep activities" rồi quay lại form (AC4), kill app rồi mở lại.

## Rủi ro
- **Process death**: chỉ lưu kiểu nguyên thủy trong `SavedStateHandle` (epochDay Long, tên enum String), không lưu `LocalDate`/object.
- **Sang tháng mới khi app đang mở**: tháng tính lúc subscribe; chấp nhận cho v1, ghi chú để lát sau dùng flow tháng hiện tại theo `TimeProvider`.
- **Tràn số/định dạng**: giới hạn 12 chữ số; không dùng `NumberFormat` theo Locale (JVM test và máy thật khác dấu phân cách).
- **Danh sách lớn**: chỉ tải một tháng, `LazyColumn` có `key`; chưa cần Paging.
- **Robolectric và SDK 37**: có thể phải ép `sdk=36` qua `robolectric.properties`.
- **Xoá khoản liên kết nhóm**: v1 chưa có, nhưng ViewModel/UI đã chặn xoá khi `sourceContributionId != null` để khớp kiến trúc mục 4.
- **Schema**: `1.json` phải được commit; mọi thay đổi entity sau này cần bump version + migration test (từ v2).
- **API level**: `java.time` dùng được từ minSdk 26, không cần desugaring.
