# Kế hoạch: Phần cá nhân, đợt 3: nợ và cho vay (2026-12-17)

Nguồn: SPEC cá nhân, đợt 3 "Theo dõi nợ và cho vay". SPEC chưa có tiêu chí chi tiết cho đợt này, nên tiêu chí dưới đây là đề xuất (đánh số tiếp từ 9), người dùng duyệt khi review PR.

## Quyết định (mặc định, đổi được sau)
1. **Một mô hình "ai nợ ai"**: tab **Nợ** gộp hai nguồn:
   - nợ cá nhân với một người (tôi cho vay / tôi đi vay), trả dần nhiều lần;
   - số dư của "tôi" trong từng quỹ nhóm, lấy đúng phép tính của màn nhóm (`GroupBalanceCalculator`), nên hai nơi luôn khớp. Âm: tôi nợ quỹ; dương: quỹ đang giữ tiền của tôi. Nhóm mà tôi không dư không nợ thì không hiện.
   Tổng "Người khác nợ tôi" và "Tôi nợ" cộng cả hai nguồn.
2. Nợ **không** tạo khoản thu/chi trong sổ cá nhân (cho vay không phải tiêu tiền). Có thể thêm tuỳ chọn sau.
3. Mỗi lần trả là một dòng riêng (bảng `debt_payments`); không trả quá số còn lại. Trả hết thì khoản nợ chuyển sang "Đã xong".
4. Chưa có hạn trả và nhắc nợ.
5. Room **v5 → v6** (bảng `debts`, `debt_payments`); sao lưu `formatVersion` 3, vẫn đọc file phiên bản 1 và 2.

## Tiêu chí chấp nhận (đề xuất)
- AC9.1: Given tôi cho An vay 500.000đ, Then tab Nợ có "An nợ tôi" 500.000đ và tổng "Người khác nợ tôi" 500.000đ.
- AC9.2: Given tôi vay Bình 1.000.000đ, Then có "Tôi nợ Bình" và tổng "Tôi nợ" 1.000.000đ.
- AC9.3: Given tên trống hoặc số tiền trống/0, When lưu, Then báo lỗi và không lưu.
- AC10.1: Given An nợ 500.000đ, When ghi An trả 200.000đ, Then còn 300.000đ.
- AC10.2: When ghi trả nốt 300.000đ, Then khoản chuyển sang "Đã xong"; trả quá số còn lại thì báo lỗi.
- AC10.3: When xoá và xác nhận, Then khoản nợ và các lần trả biến mất.
- AC11: Given trong CLB tôi đang −100.000đ, Then tab Nợ có "Tôi nợ quỹ CLB" 100.000đ và tính vào tổng "Tôi nợ".
- AC12: xuất rồi nhập lại → nợ và các lần trả còn đủ; file đợt 2 nhập được (không có nợ); cài đè lên đợt 2 giữ nguyên dữ liệu.

## Nhiệm vụ
- [x] T1. Model `Debt`, `DebtPayment`, `DebtTotals`, `MyGroupBalance`; `MyGroupBalances.observe`.
- [x] T2. `DebtEntity`, `DebtPaymentEntity`, `DebtDao`, DB v6, `6.json`; `DebtRepository`. Check: `OfflineFirstDebtRepositoryTest`, `MigrationTest` 5 → 6.
- [x] T3. Tab Nợ (`DebtsScreen`, `DebtsViewModel`), form `AddDebtScreen`. Check: `DebtsViewModelTest`, `AddDebtViewModelTest`.
- [x] T4. Sao lưu v3. Check: `BackupRepositoryTest`.
