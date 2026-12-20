# Ngân sách nâng cao: ngày bắt đầu tháng, theo ví, cộng dồn, thông báo, chu kỳ

Nối tiếp `2026-12-20-budgets-by-month.md` (bản 1.2.0). Người dùng duyệt ngày 20/12/2026.

## Quyết định

- Ngày bắt đầu tháng ngân sách tuỳ chỉnh 1-28 (mặc định 1 = tháng dương lịch). Lưu trên máy bằng DataStore như cài đặt ẩn số
  dư, không đưa vào file sao lưu. Tháng ngân sách 12 với ngày 5 là 5/12 đến hết 4/1; ngày trước ngày bắt đầu thuộc tháng trước.
- Đổi ngày bắt đầu áp dụng cho mọi tháng (cả tháng cũ): hạn mức vẫn gắn với "tháng ngân sách", chỉ khoảng ngày đổi.
- Thẻ Ngân sách ở Sổ: khi xem tháng hiện tại, hiện tháng ngân sách chứa hôm nay.
- Ngân sách theo ví: mỗi ví có bộ hạn mức riêng (cả "Tất cả khoản chi"), chỉ tính khoản chi của ví đó; "Tất cả ví" giữ
  các hạn mức cũ và tính mọi ví. Room v12 thêm cột `walletId` (null = mọi ví), sao lưu bản 9. Chọn ví bằng hàng chip trên màn
  Ngân sách, chỉ hiện khi có từ 2 ví đang dùng. Lọc Sổ theo ví thì thẻ Ngân sách hiện hạn mức của ví đó. Xoá ví thì xoá luôn
  hạn mức của ví; ví lưu trữ thì ẩn khỏi hàng chip.
- Cộng dồn phần dư: công tắc trong bảng Tạo/Sửa, lưu trên từng hạn mức (Room v13 cột `rollover`, sao lưu bản 10). Hạn mức tháng
  = hạn mức đặt + phần còn lại của tháng trước (đã gồm phần nó được cộng), chỉ cộng tiền còn dư, không trừ phần chi lố, nhìn lại
  tối đa 12 tháng. Dòng ngân sách và màn Chi tiết ghi "+X dư tháng trước"; bảng Sửa hiện hạn mức đặt, không gồm phần cộng dồn.
- Không còn mức cảnh báo 80%: thông báo chỉ báo khi vượt hạn mức. Kiểm tra ngay lúc lưu khoản chi (Thêm/Sửa, Sao chép sang
  ngày khác), không cần chạy nền: so các hạn mức đang vượt trước và sau khi lưu, báo những cái mới vượt. Chỉ tháng ngân sách
  hiện tại, cả "Tất cả ví" lẫn ví của khoản chi. Bật/tắt trong hộp Cài đặt ngân sách (mặc định bật, lưu DataStore). Android 13+
  cần quyền thông báo: màn Ngân sách hiện thẻ "Cho phép" khi đã có hạn mức mà chưa có quyền.
- Thứ tự PR: ngày bắt đầu, theo ví, cộng dồn, thông báo, chu kỳ tuần/quý/năm + 1.3.0.

## Tiêu chí

- AC39: Given tháng ngân sách bắt đầu ngày 5, hôm nay 3/12, When mở Ngân sách, Then thấy "Tháng 11/2026", "5/11 – 4/12",
  khoản chi 4/11 không tính, còn 2 ngày. Test: `BudgetViewModelTest.ac39_*`.
- AC40: Given bắt đầu ngày 20, hôm nay 17/12, When mở Sổ tháng 12, Then thẻ Ngân sách tính chi từ 20/11 và còn 3 ngày.
  Test: `LedgerViewModelTest.ac40_*`.

- AC41: Given ví "Ngân hàng" có hạn mức "Ăn uống" 2.000.000đ, chi 500.000đ từ ví đó và 300.000đ tiền mặt, When chọn ví
  "Ngân hàng" trên màn Ngân sách, Then đã chi 500.000đ; "Tất cả ví" không có hạn mức đó.
  Test: `BudgetViewModelTest.ac41_*`, `OfflineFirstLedgerRepositoryTest.ac41_*`.
- AC42: Given "Ăn uống" 1.000.000đ có cộng dồn từ tháng 11, tháng 11 chi 700.000đ, When mở Ngân sách tháng 12, Then hạn mức
  1.300.000đ và "+300.000đ dư tháng trước". Test: `BudgetCarryTest.ac42_*`.
- AC43: Given "Ăn uống" 100.000đ, đã chi 80.000đ, When lưu khoản chi 50.000đ hôm nay, Then có một thông báo "Vượt ngân sách
  Ăn uống: Đã chi 130.000đ / 100.000đ"; khoản chi sau đó không báo lại. Test: `AddTransactionViewModelTest.ac43_*`.
- AC44: Given hạn mức tháng "Ăn uống" 5.000.000đ, hôm nay Chủ nhật 20/12, When chọn "Tuần" và đặt "Ăn uống" 1.000.000đ, Then
  tuần 14/12 – 20/12 chỉ có hạn mức 1.000.000đ, tính chi từ thứ Hai 14/12, còn 1 ngày; hạn mức tháng giữ nguyên. Quý và
  năm theo lịch; mỗi loại chu kỳ có hạn mức, cộng dồn và thông báo riêng. Test: `BudgetViewModelTest.ac44_*`,
  `BackupRepositoryTest.periodLimits_*`.

## Việc

- [x] B1. Ngày bắt đầu tháng ngân sách: cài đặt, màn Ngân sách, Chi tiết, thẻ ở Sổ, gợi ý TB 3 tháng theo tháng ngân sách.
- [x] B2. Ngân sách theo ví.
- [x] B3. Cộng dồn phần dư sang tháng sau.
- [x] B4. Thông báo khi vượt hạn mức.
- [x] B5. Chu kỳ tuần / quý / năm (Room v14, sao lưu v11); versionName 1.3.0.
