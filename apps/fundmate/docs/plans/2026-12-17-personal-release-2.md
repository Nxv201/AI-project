# Kế hoạch: Phần cá nhân, đợt 2: ngân sách và cảnh báo (2026-12-17)

Nguồn: SPEC cá nhân (mục 6-8), nối tiếp đợt 1 (`2026-12-17-personal-release-1.md`).

## Quyết định (mặc định, đổi được sau)
1. Ngân sách là **hạn mức mỗi tháng** cho một danh mục chi (cùng số cho mọi tháng). Lưu ở bảng mới `budgets` (Room **v4 → v5**, `AutoMigration`).
2. Đặt/bỏ ở màn **Ngân sách** (menu ⋮ trên màn Cá nhân): bấm một danh mục, nhập số, Lưu hoặc "Bỏ ngân sách".
3. Màn Cá nhân có mục **Ngân sách tháng**: mỗi danh mục có hạn mức hiện "đã chi / hạn mức", thanh tiến độ, và "Gần vượt" (từ 80%) hoặc "Vượt ngân sách X". Tính theo **tháng đang xem**.
4. Sao lưu lên `formatVersion` 2 (thêm `budgets`); file đợt 1 (`formatVersion` 1) vẫn nhập được, không có ngân sách.

## Tiêu chí chấp nhận (kiểm thử)
- AC6.1: đặt 3.000.000đ cho Ăn uống → màn chính hiện Ăn uống "0đ / 3.000.000đ" khi chưa chi (`BudgetViewModelTest`, `LedgerViewModelTest`, `BudgetStatusTest`).
- AC6.2: số tiền trống, 0 hoặc không phải số → lỗi, không lưu (`BudgetViewModelTest`, repo từ chối số ≤ 0).
- AC6.3: bỏ ngân sách → hết hạn mức, hết cảnh báo.
- AC7.1: hạn mức 1.000.000đ, chi 800.000đ → "Gần vượt".
- AC7.2: chi 1.000.001đ → "Vượt ngân sách 1đ".
- AC7.3: chỉ có chi tháng trước → tháng này không cảnh báo.
- AC8.1: xuất rồi nhập vào app trống → ngân sách còn đủ (`BackupRepositoryTest`).
- AC8.2: nhập file đợt 1 → có danh mục, giao dịch, không có ngân sách.
- AC8.3: cài đè lên đợt 1 → giao dịch, danh mục còn nguyên (`MigrationTest` 4 → 5).

## Nhiệm vụ
- [x] T1. Model `Budget`, `BudgetStatus` (mức OK/NEAR/OVER). Check: `BudgetStatusTest`.
- [x] T2. `BudgetEntity`, `BudgetDao`, DB v5, `5.json`; `LedgerRepository.observeBudgets/setBudget/removeBudget`. Check: repo test, `MigrationTest`.
- [x] T3. Màn Ngân sách + `BudgetViewModel`. Check: `BudgetViewModelTest`.
- [x] T4. Mục Ngân sách tháng trên màn Cá nhân. Check: `LedgerViewModelTest`.
- [x] T5. Sao lưu v2. Check: `BackupRepositoryTest`.
