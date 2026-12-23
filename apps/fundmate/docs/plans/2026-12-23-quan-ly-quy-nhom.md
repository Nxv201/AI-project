# Quản lý quỹ nhóm và đổi thành viên, bản 1.8.0

Chốt ngày 23/12/2026. Mục tiêu: đủ chức năng cho một thủ quỹ quản lý quỹ nhóm, và đổi được thành viên lúc nào cũng được. Làm
trong sáu PR, merge theo thứ tự, merge tới đâu dùng được tới đó.

"Mẫu" trong các tiêu chí là ví dụ của `docs/SPEC.md`: Tôi, An, Bình, Chi mỗi người đóng 200.000đ ngày 16/12; ngày 17/12 thuê sân
300.000đ từ quỹ cho Tôi, An, Bình. Quỹ còn 500.000đ; Tôi, An, Bình mỗi người dư 100.000đ, Chi dư 200.000đ.

Luật phải đúng sau mọi thao tác: **tổng số dư của mọi thành viên, kể cả người đã nghỉ, bằng tiền trong quỹ.**

## Phạm vi

Làm: ghi nhiều người đóng một lần và xoá được cả lần; sửa khoản đã ghi; thêm người, đổi tên, cho nghỉ, cho tham gia lại, đổi thủ
quỹ; xem số dư từ đâu ra; chọn ví khi "tôi" đóng quỹ; trả lại tiền; xoá nhóm; thu khác (tài trợ, tiền phạt, tiền dư cũ); để lại
số dư cho nhóm hoặc nhóm gánh phần nợ của người đã nghỉ.

Để sau: chia không đều (khách trả giá cố định, nam nữ khác mức), ẩn nhóm, đợt thu định kỳ, chi quỹ và thu quỹ bằng QR. "Tôi" không
nghỉ khỏi nhóm được. Không làm nhắc chạy nền, mời, duyệt, đồng bộ hay quyền Internet.

## Quy tắc

**Thành viên**

- Một người đang tham gia hoặc đã nghỉ (có ngày nghỉ). Người mới bắt đầu từ 0đ, đứng cuối, không gánh khoản cũ.
- Bỏ khỏi danh sách: đã có khoản thì thành đã nghỉ, số dư giữ nguyên; chưa có khoản nào thì xoá hẳn. Cho tham gia lại là đúng
  người cũ, cùng mã, vị trí và số dư.
- Tên không trùng nhau, không phân biệt hoa thường, tính cả người đã nghỉ.
- Đúng một thủ quỹ, luôn đang tham gia; bỏ thủ quỹ khỏi danh sách thì vai trò về "tôi". "Tôi" không nghỉ và không xoá được.
- Người đã nghỉ còn số dư thì vẫn hiện ở thẻ thành viên và báo cáo; đã về 0đ thì chỉ hiện khi bấm "Đã nghỉ".

**Khoản**

- Đóng quỹ: chọn một hay nhiều người, số tiền là của mỗi người, lưu tất cả hoặc không lưu gì. Form mở ra chưa chọn ai.
- Đã đóng trong tháng: có khoản đóng trong tháng của ngày đang chọn trên form. Chỉ nhắc, không chặn.
- Ghi cùng lần: các khoản đóng cùng nhóm, cùng `createdAt`. Một lần lưu chỉ lấy giờ một lần.
- Sửa khoản chi thì chia lại từ đầu; cùng số tiền, cùng người thì ra đúng phần cũ tới từng đồng.
- Trả lại tiền: điền sẵn bằng số dư; trả quá số dư hoặc quá quỹ thì báo, không chặn. Không đổi được người, nhầm thì xoá rồi ghi lại.
- Thu khác: vào quỹ, chia đều cho những người được chọn.
- Để lại cho nhóm, nhóm gánh phần nợ: chỉ với người đã nghỉ còn số dư. Số dư của họ về 0đ, phần đó chia đều cho những người được
  chọn, quỹ không đổi. Không sửa được, xoá thì mọi số dư trở lại.

**Sổ cá nhân**

- "Tôi" đóng quỹ thì có khoản chi "Quỹ nhóm"; "tôi" được trả lại thì có khoản thu "Thu khác". Chọn được ví hoặc không ghi sổ. Sửa
  khoản của "tôi" là sửa chính khoản liên kết đó, không tạo khoản thứ hai.
- Lúc "tôi" ứng tiền cho nhóm, sổ cá nhân không ghi gì, nên khi được hoàn cũng không ghi thu: số ghi sổ = số trả lại − phần ứng chưa
  hoàn, không nhỏ hơn 0. Phần ứng chưa hoàn tính theo thứ tự ghi vào app (`createdAt`), chỉ tính khoản ghi trước khoản đang lưu.
- Xoá nhóm thì giữ mọi khoản cá nhân, gỡ liên kết để chúng thành khoản thường.

## Dữ liệu

PR 1 và PR 2 không đổi dữ liệu. PR 3 nâng Room 17 lên 18 và sao lưu 13 lên 14, một lần cho cả đợt:

| Bảng | Cột mới | Nghĩa |
|---|---|---|
| `members` | `leftEpochDay INTEGER` | null: đang tham gia. Có số: ngày nghỉ |
| `group_expenses` | `kind TEXT NOT NULL DEFAULT 'EXPENSE'` | `EXPENSE`, `INCOME` (thu khác), `SHARE_OUT` (để lại hoặc gánh) |

Các loại khoản mới được lưu sao cho công thức quỹ và số dư đang có vẫn đúng mà không phải sửa:

| Loại | Lưu thế nào |
|---|---|
| Trả lại tiền | `contributions` với `amount` âm |
| Thu khác | `group_expenses`, `kind = INCOME`, `amount` âm, không có người trả; phần chia âm hoặc 0 |
| Để lại, gánh | `group_expenses`, `kind = SHARE_OUT`, người trả là người nghỉ, `amount` = −số dư; phần chia cùng dấu hoặc 0 |

File sao lưu phiên bản 1 đến 13 vẫn đọc được: mọi người đang tham gia, mọi khoản là `EXPENSE`, không nhận số âm.

## Tiêu chí

### PR 1: ghi nhiều người đóng một lần

- AC98: Given mẫu, When chọn An, Bình, Chi, nhập 200.000đ và lưu, Then có thêm đúng ba khoản cùng `createdAt`, quỹ
  1.100.000đ, An và Bình 300.000đ, Chi 400.000đ, sổ cá nhân không đổi. Có "Tôi" trong số đó thì sổ cá nhân thêm đúng một
  khoản. Một người không thuộc nhóm thì không khoản nào được lưu. Test: `OfflineFirstGroupRepositoryTest`.
- AC99: Given form vừa mở, Then chưa ai được chọn, nút Lưu mờ; When "Chọn hết" và nhập 200.000, Then cả bốn người được
  chọn, có dòng "Tổng 800.000đ cho 4 người", nút thành "Bỏ chọn hết". Test: `AddContributionViewModelTest`,
  `AddContributionScreenTest`.
- AC100: Given An, Bình đóng ngày 3/12, When chọn hết với ngày 5/12, Then có "An, Bình đã có khoản đóng trong tháng 12."
  mà vẫn lưu được; bấm "Bỏ chọn" thì còn Tôi, Chi; đổi ngày sang 30/11 thì không còn dòng nhắc. Given 20 người đã đóng,
  Then dòng nhắc là "An, Bình và 18 người khác đã có khoản đóng trong tháng 12." Test: `AddContributionViewModelTest`,
  `AddContributionScreenTest`, `OfflineFirstGroupRepositoryTest`.
- AC101: Given 12 người cùng đóng 200.000đ ngày 3/12 và 5 khoản chi, When chia sẻ, Then báo cáo có một dòng "12 người đóng
  quỹ: +200.000đ/người", đủ 5 khoản chi, và dòng "Đã đóng trong tháng 12: ..." đủ tên, không có số đếm người; tháng chưa
  ai đóng thì không có dòng đó. Test: `FundReportFormatterTest`.
- AC102: Given mẫu, rồi ghi một lần 250.000đ cho Tôi, An, Bình, When xoá khoản 250.000đ của An và bấm "Xoá cả 3 khoản",
  Then quỹ về 500.000đ, bốn khoản đóng ban đầu còn nguyên, sổ cá nhân chỉ còn khoản 200.000đ; bấm "Xoá khoản này" thì chỉ
  khoản đó mất, quỹ 1.000.000đ. Khoản ghi một mình thì hộp hỏi như cũ. Test: `OfflineFirstGroupRepositoryTest`,
  `GroupDetailViewModelTest`, `DeleteEntryDialogTest`.
- AC103: Given nhóm 35 người, When "Bỏ chọn hết" rồi chọn 5 người, Then khoản chi chỉ chia cho 5 người đó. Test:
  `AddExpenseViewModelTest`.
- AC104: Given đã mở tab Nợ, When rời tab quá 5 giây, Then không còn ai theo dõi dữ liệu nhóm (`subscriptionCount` của bản
  giả bằng 0). Test: `DebtsViewModelTest`.

### PR 2: sửa khoản đã ghi

- AC105: Given mẫu, When sửa khoản đóng của An thành 250.000đ, Then quỹ 550.000đ, An 150.000đ, người khác không đổi, vẫn 5
  khoản. Test: `OfflineFirstGroupRepositoryTest`.
- AC106: Given mẫu, When sửa khoản chi thành 360.000đ cho cả bốn người và khách Dũng, Then mỗi người gánh 72.000đ, khách
  trả 72.000đ, quỹ 512.000đ ở cả danh sách và chi tiết, không còn phần chia cũ. Test: `OfflineFirstGroupRepositoryTest`.
- AC107: Given khoản 100.000đ cho ba người (33.334, 33.333, 33.333), When chỉ sửa tên khoản, Then phần từng người giữ đúng
  từng đồng. Test: `OfflineFirstGroupRepositoryTest`.
- AC108: Given "tôi" đã đóng 200.000đ, When sửa thành 150.000đ, hôm qua, Then sổ cá nhân vẫn đúng một khoản, cùng mã, cùng
  ví, 150.000đ, hôm qua. Test: `OfflineFirstGroupRepositoryTest`.
- AC109: Given như trên, When đổi người đóng thành An, Then form báo trước, khoản cá nhân mất, quỹ không đổi; đổi lại
  thành "tôi" thì khoản cá nhân được tạo. Test: `OfflineFirstGroupRepositoryTest`, `AddContributionViewModelTest`.
- AC110: Given đang sửa dở, When app bị hệ thống tắt rồi mở lại, Then thấy bản đang sửa, kể cả tên khách; khoản đã bị xoá
  thì form tự đóng. Test: `AddExpenseViewModelTest`, `AddContributionViewModelTest`.
- AC111: Given khoản của "tôi" có khoản liên kết, khoản của "tôi" không có khoản liên kết, khoản của An, When bấm xoá,
  Then chỉ trường hợp đầu nhắc tới sổ cá nhân. Test: `DeleteEntryDialogTest` (gọi `deleteMessage`).
- AC112: Given 300 thao tác ngẫu nhiên, hạt cố định, trên database thật, Then sau mỗi thao tác: tổng số dư = quỹ; quỹ ở
  danh sách = quỹ ở chi tiết. PR 3 đến PR 6 thêm thao tác của mình, và thêm phép kiểm: từ PR 3, số dư bằng SQL = số dư
  bằng Kotlin; từ PR 4, `statement(...).balance` = số dư; từ PR 5, ví trong app − ví thật tính tay = phần ứng chưa hoàn.
  Test: `GroupInvariantTest`.

### PR 3: đổi thành viên

- AC113: Given mẫu, When thêm Dũng, Then Dũng 0đ, đứng cuối; quỹ và số dư người khác không đổi; khoản chi mới chọn sẵn
  Dũng; khoản cũ không có Dũng. Sửa khoản cũ và chọn thêm Dũng thì chia lại cho bốn người. Test:
  `OfflineFirstGroupAdminRepositoryTest`, `AddExpenseViewModelTest`, `GroupFormViewModelTest`, `GroupFormScreenTest`.
- AC114: Given An đã có khoản, When đổi thành "An Lê" và đổi tên nhóm, Then lịch sử, form, báo cáo, danh sách hiện tên
  mới; số dư không đổi; ghi chú khoản cá nhân cũ giữ nguyên. Test: `OfflineFirstGroupAdminRepositoryTest`.
- AC115: Given Chi dư 200.000đ, When bấm × ở dòng Chi, Then form ghi "Chi · sẽ nghỉ khi lưu, đang dư 200.000đ"; lưu xong
  thì quỹ và mọi số dư không đổi, Chi có ngày nghỉ. Tương tự với người nợ và người bằng 0. Test: `GroupFormViewModelTest`,
  `GroupFormScreenTest`, `OfflineFirstGroupAdminRepositoryTest`.
- AC116: Given Dũng chưa có khoản nào, When bỏ Dũng và lưu, Then Dũng bị xoá hẳn, đặt lại tên Dũng cho người khác được.
  Test: `OfflineFirstGroupAdminRepositoryTest`.
- AC117: Given Chi đã nghỉ, When cho tham gia lại và lưu, Then cùng mã, cùng vị trí, cùng số dư, có lại trong form mới.
  Test: `OfflineFirstGroupAdminRepositoryTest`.
- AC118: Given An đang tham gia, Hà đã nghỉ, When thêm " an " hoặc "hà", Then báo đúng câu của từng trường hợp và không
  lưu được; When bấm "Cho tham gia lại" ở dòng Hà, Then ô "hà" vừa gõ được thay bằng đúng Hà cũ. Test:
  `GroupFormViewModelTest`, `GroupFormScreenTest`, `OfflineFirstGroupAdminRepositoryTest`.
- AC119: Given Bình là thủ quỹ, When bỏ Bình, Then có câu "Thủ quỹ sẽ là Tôi."; lưu xong nhóm có đúng một thủ quỹ là
  "tôi". Dòng "tôi" không có nút ×; `updateGroup` thiếu "tôi" thì bị từ chối. Test: `GroupFormViewModelTest`,
  `GroupFormScreenTest`, `OfflineFirstGroupAdminRepositoryTest`.
- AC120: Given Chi đã nghỉ còn dư và Dũng đã nghỉ bằng 0, cả hai có trong khoản cũ, Dũng là người **ứng tiền** của một
  khoản, Then form ghi mới không có hai người; mở khoản cũ rồi lưu không đổi gì thì mọi số dư giữ nguyên, Chi và Dũng có
  trong form kèm "(đã nghỉ)", kể cả ở hàng "Ai trả?", bỏ chọn rồi vẫn còn để chọn lại; thẻ thành viên và báo cáo có Chi,
  không có Dũng; tên Dũng trong lịch sử vẫn đúng, không thành "?". Test: `AddExpenseViewModelTest`,
  `AddExpenseScreenTest`, `AddContributionScreenTest`, `GroupDetailScreenTest`, `FundReportFormatterTest`.
- AC121: Given database v17 có nhóm, thành viên, khoản chi, When nâng lên v18, Then mọi người đang tham gia, mọi khoản là
  `EXPENSE`, số liệu còn nguyên. Test: `MigrationTest`.
- AC122: Given file sao lưu 13, When nhập, Then đọc được với các giá trị mặc định. Given dữ liệu có người nghỉ, khoản đóng
  âm có khoản liên kết, thu khác, để lại phần dư (phần chia âm), gánh nợ (phần chia dương), và một khoản có phần chia 0đ,
  When xuất rồi nhập, Then còn nguyên từng dòng. Các file sau bị từ chối bằng thông báo lỗi, app không sập, dữ liệu cũ giữ
  nguyên: file 13 có số đóng âm; `EXPENSE` âm; phần chia trái dấu; `kind` lạ; phần chia trỏ tới khoản chi không có trong
  file. Test: `BackupRepositoryTest`.
- AC123: Given đang sửa dở danh sách thành viên, When app bị tắt rồi mở lại, Then tên, người đã bỏ, thủ quỹ còn nguyên.
  Test: `GroupFormViewModelTest`.

### PR 4: bảng thành viên, chọn ví

- AC124: Given An đã đóng 400.000đ, ứng 90.000đ, phần chia 280.000đ, nhận lại 50.000đ, When chạm vào An, Then bảng có đúng
  bốn dòng đó và số dư 160.000đ; dòng bằng 0 không hiện. Test: `GroupBalanceCalculatorTest`, `MemberSheetTest`,
  `GroupDetailScreenTest`.
- AC125: Given An đóng 16/12, Bình chưa đóng, Chi đóng 16/12/2025, Then thẻ ghi "Đóng gần nhất 16/12", "Chưa đóng lần
  nào", "Đóng gần nhất 16/12/2025"; khoản trả lại không tính là đóng. Test: `GroupMembersCardTest`.
- AC126: Given An đang nợ 50.000đ, When bấm "Đóng quỹ" trong bảng của An, Then form chọn sẵn An và 50.000đ; An đã nghỉ thì
  nút là "Thu nợ 50.000đ", form vẫn chọn được An. Test: `MemberSheetTest`, `AddContributionViewModelTest`.
- AC127: Given Chi nghỉ từ 12/10/2026, When chạm vào Chi, Then có "Đã nghỉ từ 12/10/2026", "Cho tham gia lại", không có
  "Đóng quỹ"; bấm "Cho tham gia lại" thì form Sửa nhóm mở với Chi đã ở trong danh sách. Test: `MemberSheetTest`,
  `GroupFormViewModelTest`.
- AC128: Given Chi đang tham gia, dư 200.000đ, When bấm "Cho nghỉ" trong bảng của Chi, Then form mở với "Chi · sẽ nghỉ khi
  lưu, đang dư 200.000đ" và Lưu bấm được; quay lại không lưu thì Chi vẫn đang tham gia; Chi là thủ quỹ thì có câu "Thủ quỹ
  sẽ là Tôi." Bấm "Đổi tên" thì con trỏ ở ô tên của Chi. Bảng của "tôi" không có "Cho nghỉ". Test:
  `GroupFormViewModelTest`, `MemberSheetTest`.
- AC129: Given khoản ghi tay gần nhất ở Tiền mặt, When "tôi" đóng quỹ mà không chọn gì, Then vào Tiền mặt; chọn MB thì vào
  MB, và form Thêm khoản sau đó vẫn mặc định Tiền mặt; chọn "Không ghi sổ cá nhân" thì quỹ tăng mà sổ cá nhân không có
  khoản nào. Test: `OfflineFirstGroupRepositoryTest`, `OfflineFirstWalletRepositoryTest`, `AddContributionViewModelTest`,
  `AddContributionScreenTest`.
- AC130: Given khoản của "tôi" ở ví MB đã lưu trữ, When mở ra sửa số tiền, Then giữ được ví MB; khoản đã chọn "Không ghi
  sổ cá nhân" thì mở ra vẫn là lựa chọn đó. Test: `AddContributionViewModelTest`, `OfflineFirstGroupRepositoryTest`.
- AC131: Given nhóm có 300 khoản, When mở chi tiết, Then số dòng lịch sử được dựng dưới 30; dòng đầu và dòng cuối bo góc
  như một thẻ. Test: `GroupHistoryTest`.

### PR 5: trả lại tiền, xoá nhóm

- AC132: Given mẫu, When trả lại An 100.000đ, Then quỹ 400.000đ ở cả danh sách và chi tiết, An 0đ, tổng số dư bằng quỹ, sổ
  cá nhân không đổi. Test: `OfflineFirstGroupRepositoryTest`.
- AC133: Given mẫu ("tôi" chưa từng ứng), When trả lại "tôi" 100.000đ vào MB, Then sổ cá nhân có khoản thu 100.000đ "Thu
  khác" ở MB, không sửa hay xoá được từ Sổ; xoá khoản trả lại thì khoản thu mất theo. Test:
  `OfflineFirstGroupRepositoryTest`.
- AC134: Given "tôi" đóng 2.000.000đ, ứng 500.000đ, phần chia 1.800.000đ, When trả lại 700.000đ vào MB, Then quỹ giảm
  700.000đ, "tôi" về 0đ, MB tăng 200.000đ, form có câu "Trong 700.000đ này có 500.000đ bạn từng ứng ...". Test:
  `OfflineFirstGroupRepositoryTest`, `PayoutViewModelTest`.
- AC135: Given "tôi" ứng 300.000đ, chưa đóng gì, When trả lại 300.000đ, Then sổ cá nhân không có khoản nào. Test:
  `OfflineFirstGroupRepositoryTest`.
- AC136: Given tiếp AC135, sau đó "tôi" đóng 400.000đ, When trả lại 400.000đ, Then ghi thu đủ 400.000đ. Test:
  `OfflineFirstGroupRepositoryTest`.
- AC137: Given "tôi" được trả lại 350.000đ với "Không ghi sổ cá nhân", sau đó ứng 350.000đ, When trả lại 250.000đ, Then
  không ghi khoản thu nào. Test: `OfflineFirstGroupRepositoryTest`.
- AC138: Given "tôi" ứng 300.000đ ngày 17/12, When ghi trả lại 300.000đ với ngày 15/12, rồi trả lại tiếp 400.000đ, Then
  lần đầu không ghi thu, lần sau ghi thu đủ 400.000đ. Test: `OfflineFirstGroupRepositoryTest`.
- AC139: Given từng loại khoản trả lại của "tôi" (tự tách hết, tự tách một phần, không ghi), sau đó "tôi" ứng thêm
  300.000đ, When mở ra rồi lưu không đổi gì, Then khoản cá nhân giữ nguyên số tiền và ví. Given "tôi" ứng 300.000đ, được
  trả lại 300.000đ, rồi khoản ứng được sửa còn 100.000đ, When mở khoản trả lại, chọn ví MB và lưu, Then ghi thu 200.000đ
  vào MB. Test: `PayoutViewModelTest`, `OfflineFirstGroupRepositoryTest`.
- AC140: Given An dư 100.000đ, quỹ 80.000đ, When mở form, Then điền sẵn 100.000; có "Quỹ chỉ còn 80.000đ."; sửa thành
  130.000 thì thêm "Sau khi trả, An sẽ nợ 30.000đ."; vẫn lưu được; để trống thì không lưu được. Test:
  `PayoutViewModelTest`.
- AC141: Given trả lại An và Bình cùng ngày, mỗi người 100.000đ, Then báo cáo có hai dòng "Trả lại ...: −100.000đ", không
  chỗ nào ghi "đóng quỹ"; lịch sử ghi "Trả lại An −100.000đ"; khoản trả lại không làm An được tính là đã đóng trong tháng.
  Test: `GroupHistoryTest`, `FundReportFormatterTest`, `AddContributionViewModelTest`.
- AC142: Given Chi dư 200.000đ đã nghỉ, When trả lại đủ, Then Chi về 0đ và chuyển vào "Đã nghỉ (1)". Test:
  `GroupDetailScreenTest`.
- AC143: Given hai nhóm, nhóm 1 có đủ loại khoản và ba khoản liên kết, When xoá nhóm 1, Then mọi dòng của nhóm 1 mất, nhóm
  2 nguyên vẹn, ba khoản cá nhân còn đủ, số dư ví không đổi, giờ sửa và xoá được từ Sổ. Test:
  `OfflineFirstGroupAdminRepositoryTest`.
- AC144: Given hộp hỏi xoá nhóm, When "Huỷ", Then không đổi gì; When "Xoá nhóm", Then về danh sách, không hiện "Không tìm
  thấy nhóm này". Test: `GroupDetailViewModelTest`.

### PR 6: thu khác, để lại cho nhóm, nhóm gánh phần nợ, tab Nợ nhẹ hơn

- AC145: Given mẫu, When ghi thu khác 500.000đ cho cả bốn, ghi chú "Tài trợ", Then quỹ 1.000.000đ; Tôi, An, Bình 225.000đ,
  Chi 325.000đ; sổ cá nhân không đổi; lịch sử thêm đúng một dòng, dòng đó có "Tài trợ · Chia cho 4 người"; không ai được
  tính là đã đóng. Test: `OfflineFirstGroupRepositoryTest`, `GroupHistoryTest`, `AddContributionScreenTest`,
  `FundReportFormatterTest`.
- AC146: Given mẫu, When ghi thu khác 300.000đ và bỏ chọn Chi, Then quỹ 800.000đ, cả bốn người 200.000đ. Test:
  `AddContributionViewModelTest`, `OfflineFirstGroupRepositoryTest`.
- AC147: Given AC145, sau đó Chi nghỉ và Em vào, When sửa thu khác thành 600.000đ, Then form vẫn chọn Tôi, An, Bình, Chi;
  lưu xong Tôi, An, Bình 250.000đ, Chi 350.000đ, Em 0đ, quỹ 1.100.000đ. Test: `AddContributionViewModelTest`,
  `OfflineFirstGroupRepositoryTest`, `AddContributionScreenTest`.
- AC148: Given mẫu và Chi đã nghỉ, When "Để lại cho nhóm" với mọi người, Then Tôi 166.667đ, An 166.667đ, Bình 166.666đ,
  Chi 0đ, quỹ 500.000đ, sổ cá nhân không đổi. Test: `OfflineFirstGroupAdminRepositoryTest`, `SplitCalculatorTest`,
  `MemberSheetTest`, `GroupDetailViewModelTest`.
- AC149: Given An đã nghỉ còn nợ 50.000đ, Em mới vào, When "Nhóm gánh phần nợ" và bỏ chọn Em, Then An 0đ, Em 0đ, Tôi và
  Bình bị trừ 16.667đ, Chi bị trừ 16.666đ, quỹ không đổi. Nhóm 35 người thì nút thao tác vẫn thấy khi chưa cuộn. Test:
  `OfflineFirstGroupAdminRepositoryTest`, `MemberSheetTest`.
- AC150: Given An đã nghỉ còn dư 1đ, When để lại cho ba người, Then người đầu được 1đ, hai người kia 0đ, An 0đ; xuất rồi
  nhập sao lưu được. Test: `OfflineFirstGroupAdminRepositoryTest`, `BackupRepositoryTest`.
- AC151: Given dòng để lại hoặc gánh trong lịch sử, When chạm vào, Then không mở form; dòng ghi "Quỹ không đổi", không dấu
  cộng trừ, không ghi ai "trả"; xoá dòng thì mọi số dư trở lại như trước. Test: `GroupHistoryTest`,
  `OfflineFirstGroupAdminRepositoryTest`, `FundReportFormatterTest`.
- AC152: Given AC145, When chạm vào An, Then bảng có dòng riêng "Được chia từ thu khác 125.000đ", dòng "Phần chia" vẫn là
  −100.000đ. Test: `GroupBalanceCalculatorTest`, `MemberSheetTest`.
- AC153: Given người đang tham gia, hoặc người đã nghỉ có số dư 0, hoặc không chọn ai, When gọi `shareOutBalance`, Then bị
  từ chối, không dòng nào được ghi. Test: `OfflineFirstGroupAdminRepositoryTest`, `MemberSheetTest`.
- AC154: Given hai nhóm có đủ loại khoản, When mở tab Nợ, Then số của "tôi" ở mỗi nhóm bằng số ở màn chi tiết. Test:
  `GroupInvariantTest`, `DebtsViewModelTest`.

## Việc

Cả sáu PR là 1.8.0, mỗi PR tăng `versionCode` một số; gắn thẻ `v1.8.0` một lần sau PR 6.

- [x] PR 1. Ghi nhiều người đóng một lần, nhắc ghi trùng trong tháng, xoá cả lần ghi, báo cáo gộp dòng đóng quỹ; tab Nợ thôi đọc
  dữ liệu nhóm khi rời tab. versionCode 20.
- [x] PR 2. Sửa khoản đóng và khoản chi đã ghi. versionCode 21.
- [x] PR 3. Thêm người, đổi tên, cho nghỉ, cho tham gia lại, đổi thủ quỹ; Room 18, sao lưu 14. versionCode 22.
- [x] PR 4. Bảng thành viên (số dư từ đâu ra), chọn ví khi "tôi" đóng quỹ, lịch sử dựng từng dòng. versionCode 23.
- [x] PR 5. Trả lại tiền, xoá nhóm. versionCode 24.
- [x] PR 6. Thu khác, để lại cho nhóm, nhóm gánh phần nợ, tab Nợ tính bằng SQL. versionCode 25.
