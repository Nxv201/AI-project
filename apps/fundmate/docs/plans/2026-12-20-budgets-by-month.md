# Kế hoạch: Ngân sách theo tháng, kiểu Money Lover (2026-12-20)

Nguồn: tài liệu thiết kế đã duyệt ngày 20/12/2026 (ảnh mẫu màn "Ngân sách" của Money Lover, giao diện giữ phong cách FundMate 1.1.x).
Người dùng chốt 6 câu hỏi mở: không thêm tab riêng; tổng ngân sách = hạn mức "Tất cả khoản chi" nếu có, không thì cộng các danh mục;
sửa hạn mức áp dụng từ tháng đang xem trở đi; **ngày bắt đầu tháng ngân sách nên tuỳ chỉnh được, chưa làm thì phải dự trù để đổi sau**;
**bỏ mức cảnh báo 80%**; thông báo đẩy và ngân sách theo ví để đợt sau.

## Quyết định
1. Bảng `budgets` (Room v11, migration viết tay `MIGRATION_10_11`): `id` = `<categoryId>@<fromMonth>`, `categoryId`, `fromMonth` (yyyyMM, 0 = mọi tháng), `amount`, `updatedAt`. Hạn mức của một tháng = dòng cùng danh mục có `fromMonth` lớn nhất mà không quá tháng đó; `amount = 0` nghĩa là hết hạn mức từ tháng đó.
2. Hạn mức cho mọi khoản chi lưu với `categoryId = ALL_EXPENSES` (`Budget.ALL_EXPENSES_ID`).
3. Đặt hạn mức từ tháng M: xoá các dòng của danh mục từ M trở đi rồi ghi dòng M. Bỏ hạn mức từ tháng M: xoá các dòng từ M trở đi, ghi dòng 0 ở M nếu tháng trước còn hạn mức. Tháng trước M không đổi.
4. Dữ liệu cũ: mỗi hạn mức thành dòng `fromMonth = 0`, nên vẫn áp dụng mọi tháng như trước.
5. Không còn mức "Gần vượt" (80%): chỉ có trong hạn mức (xanh) và vượt (đỏ). Vạch "Hôm nay" cho biết đang chi nhanh hay chậm.
6. Phép tính ở `BudgetOverview` / `BudgetPace` / `BudgetPeriod` (Kotlin thuần, nhận ngày hôm nay qua tham số). `BudgetPeriod.month(month, startDay)` đã nhận ngày bắt đầu (1 đến 28) để sau này thêm cài đặt "ngày bắt đầu tháng ngân sách"; hiện app luôn dùng 1 (tháng lịch).
7. Sao lưu formatVersion 8: budgets có thêm `fromMonth`, cho phép amount 0 và `ALL_EXPENSES`. File bản 1 đến 7 vẫn đọc được (hạn mức áp dụng mọi tháng).

## Công thức
- Tổng ngân sách = hạn mức "Tất cả khoản chi" nếu có, không thì cộng hạn mức các danh mục.
- Tổng đã chi = mọi khoản chi của tháng (khi có hạn mức tổng) hoặc chi của các danh mục có hạn mức. Chuyển tiền và điều chỉnh số dư không tính.
- Có thể chi = Tổng ngân sách − Tổng đã chi (âm = đã vượt).
- Số ngày còn lại tính cả hôm nay; tháng đã qua 0, tháng sau cả tháng. Vạch Hôm nay = số ngày đã qua (tính cả hôm nay) ÷ số ngày của tháng.
- Nên chi mỗi ngày = phần còn lại ÷ số ngày còn lại. Đã chi mỗi ngày = đã chi ÷ số ngày đã qua. Dự kiến cuối tháng = đã chi × số ngày của tháng ÷ số ngày đã qua.

## Tiêu chí chấp nhận
- AC31: Given hạn mức "Ăn uống" 1.000.000đ từ trước, When nâng app lên bản này, Then mọi tháng vẫn hiện hạn mức 1.000.000đ. Test: `MigrationTest.migrate10To11_*`.
- AC32: Given hạn mức 1.000.000đ từ tháng 11, When sửa thành 1.500.000đ ở tháng 12, Then tháng 11 còn 1.000.000đ, tháng 12 và tháng 1 là 1.500.000đ. Test: `OfflineFirstLedgerRepositoryTest.ac32_*`.
- AC33: Given sao lưu bản cũ có budgets, When nhập, Then hạn mức giữ nguyên và áp dụng mọi tháng. Test: `BackupRepositoryTest.ac33_*`.
- AC34: Given ngân sách 5.000.000đ và 3.000.000đ, đã chi 6.000.000đ, hôm nay 20/12, When mở Ngân sách, Then "Có thể chi 2.000.000đ", "Tổng ngân sách 8 tr", "Còn 12 ngày". Test: `BudgetOverviewTest.ac34_*`.
- AC35: Given đã chi vượt tổng 1.200.000đ, When mở Ngân sách, Then hiện "−1.200.000đ" và "Đã vượt ngân sách". Test: `BudgetOverviewTest.ac35_*`.
- AC36: Given "Ăn uống" đã có ngân sách tháng này, When mở Tạo ngân sách, Then "Ăn uống" hiện "Đã đặt" và không chọn được.
- AC37: Given đang ở tháng 12, When tạo ngân sách áp dụng từ tháng sau, Then tháng 12 không đổi và tháng 1 có ngân sách đó. Test: `OfflineFirstLedgerRepositoryTest.ac37_*`.
- AC38: Given ngân sách 5.000.000đ, đã chi 3.100.000đ, hôm nay 20/12 (tháng 31 ngày), When mở Chi tiết, Then "Nên chi mỗi ngày 158.333đ" và "Dự kiến cuối tháng 4.805.000đ". Test: `BudgetOverviewTest.ac38_*`.

## Nhiệm vụ
- [x] T1. Dữ liệu: Room v11, `BudgetEntry`, `MonthBudgets`, repository theo tháng, `BudgetOverview`/`BudgetPace`/`BudgetPeriod`, sao lưu v8, bỏ mức 80%. Check: `BudgetOverviewTest`, `BudgetStatusTest`, `OfflineFirstLedgerRepositoryTest`, `BackupRepositoryTest`, `MigrationTest`.
- [ ] T2. Màn Ngân sách mới: chọn tháng, thẻ gradient với đồng hồ "Số tiền bạn có thể chi", 3 chỉ số, dòng danh mục có vạch Hôm nay, trạng thái vượt và trống; thẻ Ngân sách ở Sổ dùng cùng số liệu.
- [ ] T3. Tạo / sửa ngân sách trong bảng đáy: lưới danh mục (đã đặt thì mờ), "Tất cả khoản chi", gợi ý trung bình 3 tháng, áp dụng từ tháng này / tháng sau, nhấn giữ Sửa / Xoá có Hoàn tác.
- [ ] T4. Màn Chi tiết ngân sách: 4 chỉ số, biểu đồ chi lũy kế so với nhịp đều, giao dịch của danh mục trong tháng; versionName 1.2.0.
