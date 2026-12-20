# Ngân sách nâng cao: ngày bắt đầu tháng, theo ví, cộng dồn, thông báo, chu kỳ

Nối tiếp `2026-12-20-budgets-by-month.md` (bản 1.2.0). Người dùng duyệt ngày 20/12/2026.

## Quyết định

- Ngày bắt đầu tháng ngân sách tuỳ chỉnh 1-28 (mặc định 1 = tháng dương lịch). Lưu trên máy bằng DataStore như cài đặt ẩn số
  dư, không đưa vào file sao lưu. Tháng ngân sách 12 với ngày 5 là 5/12 đến hết 4/1; ngày trước ngày bắt đầu thuộc tháng trước.
- Đổi ngày bắt đầu áp dụng cho mọi tháng (cả tháng cũ): hạn mức vẫn gắn với "tháng ngân sách", chỉ khoảng ngày đổi.
- Thẻ Ngân sách ở Sổ: khi xem tháng hiện tại, hiện tháng ngân sách chứa hôm nay.
- Không còn mức cảnh báo 80%: thông báo chỉ báo khi vượt hạn mức.
- Thứ tự PR: ngày bắt đầu, theo ví, cộng dồn, thông báo, chu kỳ tuần/quý/năm + 1.3.0.

## Tiêu chí

- AC39: Given tháng ngân sách bắt đầu ngày 5, hôm nay 3/12, When mở Ngân sách, Then thấy "Tháng 11/2026", "5/11 – 4/12",
  khoản chi 4/11 không tính, còn 2 ngày. Test: `BudgetViewModelTest.ac39_*`.
- AC40: Given bắt đầu ngày 20, hôm nay 17/12, When mở Sổ tháng 12, Then thẻ Ngân sách tính chi từ 20/11 và còn 3 ngày.
  Test: `LedgerViewModelTest.ac40_*`.

## Việc

- [x] B1. Ngày bắt đầu tháng ngân sách: cài đặt, màn Ngân sách, Chi tiết, thẻ ở Sổ, gợi ý TB 3 tháng theo tháng ngân sách.
- [ ] B2. Ngân sách theo ví.
- [ ] B3. Cộng dồn phần dư sang tháng sau.
- [ ] B4. Thông báo khi vượt hạn mức.
- [ ] B5. Chu kỳ tuần / quý / năm; versionName 1.3.0.
