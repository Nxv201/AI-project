# Kế hoạch: Phần cá nhân, đợt 4: mục tiêu tiết kiệm (2026-12-17)

Nguồn: SPEC cá nhân, đợt 4 "Mục tiêu tiết kiệm". SPEC chưa có tiêu chí chi tiết, nên tiêu chí dưới đây là đề xuất (đánh số tiếp từ 13), người dùng duyệt khi review PR.

## Quyết định (mặc định, đổi được sau)
1. Mỗi mục tiêu có tên và số tiền cần. Tiền **gửi thêm** hoặc **rút ra** từng lần (bảng `savings_moves`, số dương/âm). Không rút quá số đã có.
2. Tab mới **Tiết kiệm**: mỗi mục tiêu có thanh tiến độ, "đã có / cần", "Còn thiếu X (n%)" hoặc "Đạt mục tiêu". Phần trăm làm tròn xuống, nên chưa đủ thì không bao giờ hiện 100%.
3. Gửi/rút **không** tạo khoản thu/chi trong sổ cá nhân (tiền vẫn là của mình). Chưa có hạn chót.
4. Room **v6 → v7**; sao lưu `formatVersion` 4, vẫn đọc file phiên bản 1-3.

## Tiêu chí chấp nhận (đề xuất)
- AC13.1: Given tạo mục tiêu "Mua xe" 20.000.000đ, Then danh sách có "Mua xe" 0đ / 20.000.000đ.
- AC13.2: Given tên trống hoặc số tiền trống/0, When lưu, Then báo lỗi và không lưu.
- AC14.1: When gửi thêm 5.000.000đ, Then đã có 5.000.000đ, còn thiếu 15.000.000đ (25%).
- AC14.2: When rút nhiều hơn số đã có, Then báo lỗi; rút 1.000.000đ thì còn 4.000.000đ.
- AC14.3: When số đã có đạt số cần, Then hiện "Đạt mục tiêu".
- AC15: When xoá và xác nhận, Then mục tiêu và các lần gửi/rút biến mất.
- AC16: xuất rồi nhập lại → mục tiêu còn đủ; file đợt 3 nhập được (không có mục tiêu); cài đè lên đợt 3 giữ nguyên dữ liệu.

## Nhiệm vụ
- [x] T1. Model `SavingsGoal`, `SavingsMove`. Check: `SavingsGoalTest`.
- [x] T2. Entity, `SavingsDao`, DB v7, `7.json`, `SavingsRepository`. Check: `OfflineFirstSavingsRepositoryTest`, `MigrationTest` 6 → 7.
- [x] T3. Tab Tiết kiệm (`SavingsScreen`, `SavingsViewModel`). Check: `SavingsViewModelTest`.
- [x] T4. Sao lưu v4. Check: `BackupRepositoryTest`.
