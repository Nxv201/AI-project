# Kế hoạch: Lát cắt 2, quỹ nhóm (2026-12-17)

Nguồn: `docs/SPEC.md` (lát cắt 2-4 gộp một PR), `docs/architecture.md` mục 4-5, 7b. Lát cắt 1 đã merge (`2026-12-17-personal-ledger.md`). Package gốc `com.nxv.fundmate`, mọi file dưới `app/src/main/java/com/nxv/fundmate/` (test: `app/src/test/java/com/nxv/fundmate/`). Lệnh chạy từ `apps/fundmate`; build/kiểm tra do GitHub Actions chạy (`.github/workflows/fundmate.yml`: `./gradlew spotlessCheck detekt assembleDebug testDebugUnitTest lint`).

## Quyết định đã chốt
Không sửa (chỉ xoá); "tôi" ứng tiền trả hộ thì **không** ghi khoản cá nhân; chưa xoá thành viên; chưa xoá nhóm.

## Câu hỏi mở (đã chọn mặc định, không chặn việc làm)
1. Xoá đóng góp/chi tiêu: hộp thoại xác nhận hay Snackbar hoàn tác? Mặc định: hộp thoại xác nhận, không hoàn tác (hoàn tác phải chèn lại cả contribution lẫn khoản cá nhân liên kết).
2. Tên thành viên trùng nhau trong một nhóm? Mặc định: không cho (so sánh sau `trim`, không phân biệt hoa thường). Tên nhóm tối đa 50 ký tự, tên thành viên 30, tiêu đề chi 100.
3. Thứ tự thành viên (`position`) và quy tắc phần dư: "Tôi" luôn ở `position = 0`, người thêm sau nối tiếp; nên khi "Tôi" tham gia thì "Tôi" gánh 1 đồng dư trước.
4. Ngày tương lai cho đóng góp/chi tiêu: chặn như sổ cá nhân. Danh sách nhóm: mới tạo trước.
5. Thủ quỹ mặc định: "Tôi". Nhãn "Tôi" mặc định là hằng số trong ViewModel (app chỉ có tiếng Việt), người dùng sửa được.

## Tiêu chí chấp nhận
- AC1: Given chưa có nhóm, When tạo "CLB cầu lông" với Tôi (thủ quỹ), An, Bình, Chi, Then danh sách nhóm có "CLB cầu lông" quỹ 0đ; chi tiết có 4 thành viên số dư 0đ, đúng một `isMe`, đúng một thủ quỹ.
- AC2: Given form tạo nhóm, When tên nhóm trống, hoặc có tên thành viên trống/trùng, Then nút Lưu bị vô hiệu kèm lỗi và không ghi gì. Tương tự: số tiền 0/trống, chi tiêu không có người tham gia hoặc tiêu đề trống.
- AC3 (ví dụ spec): Given 4 người mỗi người đóng 200.000đ, When ghi chi 300.000đ trả từ quỹ cho Tôi, An, Bình, Then quỹ còn 500.000đ (cả ở danh sách nhóm), Tôi/An/Bình còn 100.000đ, Chi còn 200.000đ.
- AC4: Given chi 100.000đ từ quỹ cho 3 người, Then phần chia theo `position` là 33.334đ, 33.333đ, 33.333đ; tổng đúng 100.000đ.
- AC5: Given An ứng 90.000đ cho An, Bình, Chi, Then quỹ không đổi, An +60.000đ, Bình −30.000đ, Chi −30.000đ. Nếu người ứng là Tôi thì sổ cá nhân không có khoản mới.
- AC6: Given Tôi thuộc nhóm "CLB cầu lông", When ghi Tôi đóng 200.000đ hôm nay, Then sổ cá nhân tháng này có khoản chi 200.000đ danh mục "Quỹ nhóm", ghi chú "Đóng quỹ CLB cầu lông", không xoá được từ sổ cá nhân; When xoá đóng góp đó ở nhóm, Then khoản cá nhân biến mất và quỹ giảm 200.000đ. Đóng góp của người khác không tạo khoản cá nhân.
- AC7: Given nhóm có đóng góp và chi tiêu, Then lịch sử trộn cả hai, mới nhất trước (epochDay giảm dần, rồi createdAt giảm dần); When xoá một khoản chi, Then phần chia của nó mất và số dư tính lại.
- AC8: Given máy đang có DB v1 với vài khoản cá nhân, When cập nhật app, Then dữ liệu còn nguyên và các bảng nhóm dùng được.
- AC9: Given đang nhập dở form tạo nhóm/đóng góp/chi tiêu, When xoay màn hình hoặc process bị kill, Then form còn nguyên.

## Thay đổi cần lưu ý
- **Room v1 → v2**: thêm `groups`, `members`, `contributions`, `group_expenses`, `expense_shares` (khoá UUID String, `createdAt`/`updatedAt`, `epochDay`); thêm FK `transactions.sourceContributionId → contributions.id ON DELETE CASCADE`. `@Database(version = 2, autoMigrations = [AutoMigration(from = 1, to = 2)])`; Room tự tạo lại bảng `transactions` vì đổi FK (không cần `AutoMigrationSpec`). Commit `app/schemas/com.nxv.fundmate.core.database.FundMateDatabase/2.json`, giữ `1.json`.
- `app/build.gradle.kts`: thêm `app/schemas` vào assets của source set `test` (cho `MigrationTestHelper` dưới Robolectric). **Không thêm dependency** (`room-testing`, Robolectric, Turbine đã có), không thêm permission, không đổi manifest.
- Mọi ghi nhiều bảng dùng `database.withTransaction { }`. Bảng cha (contribution, group, member) ghi bằng `@Insert(onConflict = ABORT)`, **không** dùng `REPLACE` (REPLACE = xoá rồi chèn, sẽ kích hoạt CASCADE xoá khoản cá nhân).

## Nhiệm vụ

- [x] **T1. core.model + core.domain**
  Tạo `core/model/Group.kt` (Group, GroupSummary(group, fund)), `core/model/Member.kt` (Member + `MemberRole` TREASURER/MEMBER, isMe, position), `core/model/Contribution.kt`, `core/model/GroupExpense.kt` (paidByMemberId: String? = quỹ, shares: List<ExpenseShare>), `core/model/GroupBalance.kt` (fund, perMember: Map<String, Long>), `core/model/GroupHistoryItem.kt` (sealed: ContributionItem | ExpenseItem), input `NewGroup`, `NewContribution`, `NewGroupExpense`. Tạo `core/domain/SplitCalculator.kt` (`split(amount, participantIds): List<Pair<id, share>>`, quy tắc phần dư, `require` amount > 0 và danh sách không rỗng/không trùng) và `core/domain/GroupBalanceCalculator.kt` (`calculate(members, contributions, expenses): GroupBalance` theo công thức trong spec). Không import `android.*`.
  Check: `SplitCalculatorTest` (chia hết, AC4, 1 người, amount < số người), `GroupBalanceCalculatorTest` (AC3, AC5, không có giao dịch → 0, bất biến: tổng `perMember` luôn bằng `fund`); `./gradlew :app:testDebugUnitTest --tests "*SplitCalculatorTest" --tests "*GroupBalanceCalculatorTest"`.

- [x] **T2. core.database: entity, DAO, DB v2**
  Tạo `core/database/entity/GroupEntity.kt`, `MemberEntity.kt`, `ContributionEntity.kt`, `GroupExpenseEntity.kt`, `ExpenseShareEntity.kt` theo bảng mục 4 (FK CASCADE theo groupId/expenseId, RESTRICT theo memberId, index cho mọi cột FK để Room không cảnh báo). Sửa `TransactionEntity.kt` thêm `foreignKeys` tới `ContributionEntity`. Tạo `core/database/dao/GroupDao.kt` (`observeGroupSummaries()` có quỹ tính bằng subquery: tổng đóng góp − tổng chi `paidByMemberId IS NULL`; `observeGroup(id)`, `observeMembers(groupId)` ORDER BY position, insert group/members, `getMe(groupId)`), `ContributionDao.kt` (observe theo nhóm, insert, getById, deleteById), `GroupExpenseDao.kt` (observe chi + shares theo nhóm, insert expense/shares, deleteById). Sửa `FundMateDatabase.kt` (v2, autoMigrations, DAO mới), `core/database/di/DatabaseModule.kt` (provide 3 DAO).
  Check: `GroupDaoTest` (Robolectric, in-memory): tổng quỹ trong `observeGroupSummaries` khớp AC3; xoá contribution xoá `transactions` liên kết (CASCADE); xoá expense xoá shares; insert member với groupId không tồn tại ném `SQLiteConstraintException`; `./gradlew :app:testDebugUnitTest --tests "*GroupDaoTest"` và `2.json` được sinh ra.

- [x] **T3. Migration test 1 → 2**
  Sửa `app/build.gradle.kts` (schemas vào test assets). Tạo test `core/database/MigrationTest.kt`: `MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), FundMateDatabase::class.java)`, tạo DB v1, chèn 2 dòng `transactions` bằng SQL thô, `runMigrationsAndValidate(2, validateDroppedTables = true)`, kiểm dữ liệu còn nguyên và `PRAGMA foreign_key_list(transactions)` có `contributions`; thêm ca mở DB thật bằng `Room.databaseBuilder` sau migration (AC8).
  Check: `./gradlew :app:testDebugUnitTest --tests "*MigrationTest"`.

- [x] **T4. core.data: GroupRepository**
  Tạo `core/data/GroupRepository.kt` (`observeGroups(): Flow<List<GroupSummary>>`, `observeGroup/observeMembers/observeContributions/observeExpenses(groupId)`, `suspend createGroup(NewGroup): String`, `addContribution`, `addExpense`, `deleteContribution`, `deleteExpense`), `core/data/OfflineFirstGroupRepository.kt` (UUID, timestamps qua `TimeProvider`, mapper; `createGroup` validate đúng một isMe và đúng một thủ quỹ, gán `position`; `addContribution` trong `withTransaction` chèn contribution và nếu member `isMe` thì chèn `TransactionEntity(EXPENSE, GROUP_FUND, note = "Đóng quỹ <tên nhóm>", sourceContributionId)`; `addExpense` gọi `SplitCalculator` rồi chèn expense + shares trong một transaction; validate member thuộc đúng nhóm). Sửa `core/data/di/DataModule.kt` (`@Binds`).
  Check: `OfflineFirstGroupRepositoryTest` (Robolectric, in-memory DB thật + `OfflineFirstLedgerRepository`): AC1, AC6 (kể cả `ledgerRepository.observeMonth` thấy/không thấy khoản), AC5 (Tôi ứng tiền không tạo khoản cá nhân), `createGroup` với 0 hoặc 2 isMe ném lỗi, shares tổng bằng amount; `./gradlew :app:testDebugUnitTest --tests "*OfflineFirstGroupRepositoryTest" :app:assembleDebug`.

- [x] **T5. Fake + GroupListViewModel + CreateGroupViewModel**
  Tạo test `testing/FakeGroupRepository.kt` (MutableStateFlow, dùng `SplitCalculator` thật). Tạo `feature/groups/GroupListUiState.kt` + `GroupListViewModel.kt` (Loading | Success(groups), rỗng hiện trạng thái trống). Tạo `feature/groups/CreateGroupUiState.kt` + `CreateGroupViewModel.kt`: form trong `SavedStateHandle` chỉ kiểu nguyên thủy (groupName, `ArrayList<String>` memberNames với phần tử 0 là "Tôi", treasurerIndex Int); `onAddMember`, `onRemoveMember` (không xoá được "Tôi"), `onRename`, `onSetTreasurer`, `onSave` → `savedGroupId`.
  Check: `GroupListViewModelTest`, `CreateGroupViewModelTest` (AC1, AC2, AC9 bằng `SavedStateHandle` dùng lại, xoá thành viên đang là thủ quỹ thì thủ quỹ về "Tôi"); `./gradlew :app:testDebugUnitTest --tests "*GroupListViewModelTest" --tests "*CreateGroupViewModelTest"`.

- [x] **T6. GroupDetail/AddContribution/AddExpense ViewModel**
  Tạo `feature/groups/GroupDetailUiState.kt` + `GroupDetailViewModel.kt` (`toRoute<GroupDetailRoute>()`, `combine(group, members, contributions, expenses)` → `GroupBalanceCalculator` + lịch sử gộp sắp xếp; `onDeleteContribution`, `onDeleteExpense`). Tạo `AddContributionUiState.kt` + `AddContributionViewModel.kt` (memberId, amountText ≤ 12 chữ số, epochDay, note ≤ 200 trong `SavedStateHandle`; mặc định member là "Tôi", hôm nay). Tạo `AddExpenseUiState.kt` + `AddExpenseViewModel.kt` (title, amountText, epochDay, payer: `""` = quỹ hoặc memberId, `ArrayList<String>` participantIds mặc định tất cả; xem trước phần chia bằng `SplitCalculator`). Route class đặt ở T9 nhưng tạo trước trong `navigation/Routes.kt` ngay task này vì ViewModel cần `toRoute`.
  Check: `GroupDetailViewModelTest` (AC3, AC7, xoá gọi repository), `AddContributionViewModelTest`, `AddExpenseViewModelTest` (AC2, AC4 preview, AC9); `./gradlew :app:testDebugUnitTest --tests "*GroupDetailViewModelTest" --tests "*AddContributionViewModelTest" --tests "*AddExpenseViewModelTest"`.

- [x] **T7. UI danh sách, tạo nhóm, chi tiết**
  Tạo `feature/groups/GroupListScreen.kt`, `CreateGroupScreen.kt`, `GroupDetailScreen.kt` (stateless + `XxxRoute` dùng `hiltViewModel`/`collectAsStateWithLifecycle`). Chi tiết: thẻ quỹ (`MoneyText`), danh sách số dư thành viên (dương "đang dư", âm "đang nợ", nhãn "(Tôi)", "Thủ quỹ"), lịch sử `LazyColumn` `key = id`, nút xoá + `AlertDialog` xác nhận, 2 nút "Đóng quỹ"/"Ghi chi". Chuỗi vào `res/values/strings.xml`, `testTag` cho danh sách/trạng thái trống.
  Check: `GroupListScreenTest`, `GroupDetailScreenTest` (Robolectric + `createComposeRule`: trạng thái trống; quỹ "500.000đ", số dư "−30.000đ"); `./gradlew :app:testDebugUnitTest --tests "*GroupListScreenTest" --tests "*GroupDetailScreenTest"`.

- [x] **T8. UI đóng quỹ và ghi chi**
  Tạo `feature/groups/AddContributionScreen.kt` (chọn thành viên bằng `FilterChip`, `AmountField`, `DatePickerDialog` chặn tương lai, ghi chú, dòng "Sẽ ghi vào sổ cá nhân" khi chọn "Tôi") và `feature/groups/AddExpenseScreen.kt` (tiêu đề, số tiền, ngày, người trả: "Quỹ" + từng thành viên, checkbox người tham gia, xem trước phần chia). Nút Lưu disable khi không hợp lệ; gọi `onSaved` khi lưu xong.
  Check: `AddExpenseScreenTest` (bỏ chọn hết người tham gia thì Lưu bị vô hiệu); `./gradlew :app:testDebugUnitTest --tests "*AddExpenseScreenTest" :app:lintDebug`.

- [x] **T9. Navigation + dọn placeholder**
  Sửa `navigation/Routes.kt` (`CreateGroupRoute`; các route có `groupId` đã thêm ở T6), `navigation/FundMateNavHost.kt` (tab Nhóm → `GroupListRoute` của feature, alias import như ledger; tạo xong thì `popUpTo(GroupsRoute)` rồi mở chi tiết; form `popBackStack` khi lưu), xoá `feature/groups/GroupsPlaceholderScreen.kt` và chuỗi không dùng (lint `UnusedResources`). Bottom bar tự ẩn ở màn chi tiết/form (logic `currentTab` trong `FundMateApp.kt` giữ nguyên).
  Check: CI xanh với `./gradlew spotlessCheck detekt assembleDebug testDebugUnitTest lint`; kiểm thủ công trên APK debug từ artifact CI: AC1-AC7, xoay màn hình, "Don't keep activities" (AC9), cài đè lên bản v1 có dữ liệu (AC8).

## Ghi chú khi làm
- T2: không viết `GroupDaoTest` riêng; DAO được test qua `OfflineFirstGroupRepositoryTest` (Room in-memory thật), gồm quỹ tính bằng SQL và CASCADE.
- Bảng nhóm tên `fund_groups` (không dùng `groups` vì `GROUPS` là từ khoá SQLite).
- ViewModel đọc `groupId` thẳng từ `SavedStateHandle` (Navigation lưu thuộc tính route theo tên) để test JVM không cần `toRoute`.
- Build và test chạy trên GitHub Actions theo yêu cầu của người dùng.

## Rủi ro
- **Migration**: auto-migration tạo lại bảng `transactions`; nếu bản v1 nào có `sourceContributionId` khác null (code hiện tại không tạo) thì `foreign_key_check` làm migration thất bại. Thiếu `1.json` hoặc quên commit `2.json` thì CI đỏ ở `MigrationTest`. DSL assets của AGP 9 có thể khác (`directories.add` thay `srcDir`).
- **CASCADE ngoài ý muốn**: `REPLACE` trên bảng cha xoá khoản cá nhân liên kết; `restore` khoản liên kết ở sổ cá nhân sẽ vi phạm FK (sổ cá nhân đã chặn xoá khoản liên kết, giữ nguyên).
- **Process death**: danh sách thành viên/người tham gia lưu dạng `ArrayList<String>` trong `SavedStateHandle`; không lưu object. `groupId` đọc từ route.
- **Tính nhất quán**: quỹ ở danh sách tính bằng SQL, ở chi tiết bằng `GroupBalanceCalculator`; T2 và T1 test cùng ví dụ AC3 để hai nơi khớp.
- **Tràn số**: tổng nhiều khoản 12 chữ số vẫn trong `Long`; SQL `SUM` bọc `COALESCE(..., 0)` để nhóm rỗng ra 0.
- **Danh sách lớn**: chi tiết tải toàn bộ lịch sử nhóm vào bộ nhớ (chấp nhận cho nhóm nhỏ, chưa Paging); `LazyColumn` có `key`.
- **Chuỗi cứng trong data**: ghi chú "Đóng quỹ <tên nhóm>" sinh ở repository, không theo ngôn ngữ máy; chấp nhận vì app chỉ tiếng Việt.
- **Robolectric + SQLite**: FK chỉ có hiệu lực khi `PRAGMA foreign_keys` bật (Room tự bật khi schema có FK); test CASCADE ở T2 xác nhận. Có thể cần `robolectric.properties` (`sdk=36`) như lát cắt 1.
- **Sang tháng**: khoản "Đóng quỹ" với ngày tháng trước không hiện ở sổ tháng này (đúng theo AC5 lát cắt 1).
- **PR lớn** (3 lát cắt spec): commit theo từng task để review được; CI phải xanh ở mỗi commit.
