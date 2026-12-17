# Kế hoạch: Phần cá nhân, đợt 1 (2026-12-17)

Nguồn: SPEC cá nhân người dùng duyệt ngày 16/12/2026 (mục 1-5), đã gộp vào `docs/SPEC.md`. Package `com.nxv.fundmate`. Build/kiểm tra chạy trên GitHub Actions.

## Đã có từ trước
Ghi giao dịch (AC1.1), lỗi khi số tiền trống/0 (AC1.2), xoá (AC2.2, xác nhận bằng "Hoàn tác" thay vì hộp thoại), danh mục có sẵn (AC3.1), thu/chi/chênh lệch tháng này (AC4.1).

## Quyết định (mặc định, đổi được sau)
1. **Danh mục**: danh mục có sẵn vẫn là enum (tên lấy từ `strings.xml`, nên không lưu vào DB); danh mục tự thêm lưu ở bảng mới `categories` (Room **v3 → v4**, chỉ thêm bảng nên `AutoMigration`). Giao dịch vẫn lưu mã danh mục dạng chuỗi (`FOOD` hoặc UUID). Tên tự thêm: 1-30 ký tự, không trùng (không phân biệt hoa thường) trong cùng loại thu/chi. Chưa có xoá/đổi tên danh mục.
2. **Sửa**: bấm vào một dòng để mở form (cùng form với "Thêm"). Khoản sinh từ quỹ nhóm không sửa được ở đây.
3. **Tháng**: mũi tên trước/sau trên thanh trên; không đi quá tháng hiện tại. Tháng đang xem lưu trong `SavedStateHandle`.
4. **Chi theo danh mục**: dưới thẻ tổng, mỗi dòng tên + số tiền, sắp từ nhiều đến ít.
5. **Sao lưu**: file JSON (`org.json`, không thêm thư viện), chọn chỗ lưu/mở bằng trình chọn file của Android. Có `formatVersion` = 1. Nhập: đọc và kiểm tra cả file trước, rồi xoá và ghi lại toàn bộ trong **một transaction**; lỗi ở bất kỳ đâu thì rollback, dữ liệu cũ còn nguyên. Hỏi xác nhận trước khi nhập vì nhập sẽ thay dữ liệu hiện có.

## Tiêu chí chấp nhận (kiểm thử)
- AC1.1/1.2: như cũ (`AddTransactionViewModelTest`).
- AC2.1: Given khoản chi 50.000đ, When sửa thành 80.000đ, Then tổng chi tháng là 80.000đ và vẫn chỉ có 1 khoản.
- AC2.2: Given một khoản đã lưu, When xoá, Then biến khỏi danh sách và tổng tháng.
- AC3.1: Given app mới, Then form có sẵn các danh mục chi (Ăn uống...) và thu (Lương...).
- AC3.2: Given thêm danh mục chi "Cầu lông", Then chọn được nó khi ghi và danh sách hiện tên "Cầu lông".
- AC4.1: thu 10.000.000đ, chi 3.000.000đ → chênh lệch 7.000.000đ.
- AC4.2: chi theo danh mục sắp từ nhiều đến ít.
- AC4.3: Given có giao dịch tháng 11 và 12, When chọn tháng 11, Then chỉ tính tháng 11.
- AC5.1: xuất ra JSON chứa mọi giao dịch, danh mục tự thêm, nhóm, thành viên, đóng góp, chi tiêu, phần chia, khách.
- AC5.2: nhập file đó vào DB trống → dữ liệu giống hệt (so sánh lại bằng xuất lần hai).
- AC5.3: file hỏng (không phải JSON, thiếu trường, sai phiên bản, khoá ngoại sai) → báo lỗi, dữ liệu cũ còn nguyên.
- Nâng cấp: DB v3 có dữ liệu → v4 còn nguyên (`MigrationTest`).

## Nhiệm vụ
- [x] T1. Danh mục: model `Category` (data class) + `DefaultCategory`; `CategoryEntity`, `CategoryDao`, DB v4, `4.json`; `CategoryRepository`; form có nút "Thêm danh mục". Check: `OfflineFirstLedgerRepositoryTest`, `MigrationTest`, `AddTransactionViewModelTest`.
- [x] T2. Sửa giao dịch: `LedgerRepository.update`, `getById`; `EditTransactionRoute(transactionId)`; form nạp khoản cũ. Check: repo test AC2.1, VM test.
- [x] T3. Tháng + chi theo danh mục: `MonthSummary.expenseByCategory`; `LedgerViewModel` chọn tháng. Check: `MonthSummaryTest`, `LedgerViewModelTest`.
- [x] T4. Sao lưu: `BackupDao`, `BackupSerializer`, `BackupRepository`, menu Xuất/Nhập trên màn Cá nhân. Check: `BackupRepositoryTest` (AC5.1-5.3).
- [x] T5. Tài liệu + CI xanh.

## Rủi ro
- Đổi `Category` từ enum sang data class chạm nhiều file và test; giữ hằng `Category.FOOD`... trong companion để ít sửa.
- Nhập sao lưu là thao tác thay toàn bộ dữ liệu: bắt buộc hộp thoại xác nhận, và transaction để không bao giờ ghi dở.
