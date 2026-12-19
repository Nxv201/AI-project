# Kế hoạch: Nguồn tiền (ví), đợt V4: ví thẻ tín dụng (2026-12-19)

Nguồn: tài liệu thiết kế ví đã duyệt (câu hỏi mở "thẻ tín dụng: có, cân nhắc cho đợt sau") và yêu cầu ngày 19/12/2026:
"làm phần ví thẻ tín dụng, còn kết nối nợ/tiết kiệm thì không cần thiết". Các đợt trước ở `2026-12-18-wallets-1.md` đến `-3.md`.

## Quyết định
1. Loại ví mới **Thẻ tín dụng** (`WalletType.CREDIT_CARD`). Thẻ có thêm **hạn mức** (> 0), **ngày sao kê** và **ngày hạn thanh toán** (1 đến 31 hằng tháng; tháng ngắn hơn thì lấy ngày cuối tháng). Ba thông tin này bắt buộc với thẻ và bị bỏ khi đổi sang loại khác.
2. Số dư thẻ dùng đúng công thức của mọi ví; **số dư âm là dư nợ**. Trong form, thẻ nhập "Dư nợ hiện tại" bằng số dương (app lưu thành số âm). Công tắc "Thẻ đang trả dư" dành cho trường hợp hiếm thẻ đang có tiền. "Điều chỉnh số dư" của thẻ cũng nhập "Dư nợ thực tế".
3. Chi bằng thẻ = khoản chi bình thường từ ví thẻ, nên vẫn tính vào tổng tháng và ngân sách như trước.
4. **Thanh toán thẻ** = chuyển tiền (đợt V2) từ ví khác vào thẻ, không tính là thu hay chi. Nút "Thanh toán thẻ" trong hộp thoại sửa thẻ mở sẵn Chuyển tiền: từ ví đầu tiên không phải thẻ, đến thẻ này, số tiền = dư nợ hiện tại.
5. Chi quá hạn mức **không bị chặn** (cùng tinh thần "không chặn chi quá số dư"), dòng thẻ hiện "Vượt hạn mức X" màu đỏ.
6. Dòng thẻ ở màn hình Ví hiện: dư nợ, "còn dùng được X / hạn mức Y", và "Hạn thanh toán dd/MM/yyyy (sao kê dd/MM/yyyy)". Kỳ hiện ra là kỳ sao kê gần nhất nếu chưa qua hạn thanh toán của nó, nếu đã qua thì là kỳ sao kê tới.
7. Thẻ vẫn được cộng vào "Tổng các ví" (dư nợ làm giảm tổng, đúng với tài sản ròng). Ai muốn khác thì bật "Không tính vào tổng".
8. Chưa làm: nhắc hạn thanh toán bằng thông báo, số tiền sao kê theo kỳ, trả góp, phí/lãi thẻ. Nợ và tiết kiệm **không** nối vào ví (người dùng nói không cần).
9. Room v10 (AutoMigration 9→10 thêm 3 cột rỗng `creditLimit`, `statementDay`, `dueDay` vào `wallets`). Sao lưu formatVersion 7: ví thẻ có thêm 3 trường đó; đọc được file 1 đến 6.

## Tiêu chí chấp nhận
- AC26: Given thẻ "Visa" hạn mức 20.000.000đ, dư nợ 0, When chi 1.500.000đ bằng thẻ, Then dư nợ 1.500.000đ và còn dùng được 18.500.000đ. Test: `CreditCardTermsTest.ac26_*`, `OfflineFirstWalletRepositoryTest.ac26_*`, `WalletsViewModelTest.ac26_*`.
- AC27: Given thẻ dư nợ 1.500.000đ và Ngân hàng 5.000.000đ, When thanh toán thẻ 1.000.000đ từ Ngân hàng, Then dư nợ 500.000đ, Ngân hàng 4.000.000đ, tổng thu chi tháng không đổi. Test: `OfflineFirstWalletRepositoryTest.ac27_*`, `WalletsViewModelTest.ac27_*`.
- AC28: Given thẻ hạn mức 20.000.000đ dư nợ 19.800.000đ, When chi thêm 500.000đ, Then app vẫn lưu và báo vượt hạn mức. Test: `CreditCardTermsTest.ac28_*`, `OfflineFirstWalletRepositoryTest.ac28_*`.
- AC29: Given thẻ sao kê ngày 25, hạn thanh toán ngày 10, When hôm nay là 05/12 thì Then hiện hạn 10/12 (sao kê 25/11); When hôm nay là 19/12 thì Then hiện hạn 10/01 (sao kê 25/12). Test: `CreditCardTermsTest.ac29_*`.
- AC30: Given đã sao lưu một thẻ, When nhập lại, Then hạn mức, ngày sao kê, hạn thanh toán và dư nợ giống hệt; file bản 6 vẫn nhập được. Test: `BackupRepositoryTest.ac30_*`, `MigrationTest.migrate9To10_*`.

## Nhiệm vụ
- [x] T1. `CreditCardTerms`, `CardCycle`, `WalletBalance.cardDebt/availableCredit/isOverLimit`. Check: `CreditCardTermsTest`.
- [x] T2. Room v10, `WalletRepository` kiểm tra và lưu điều khoản thẻ, sao lưu v7. Check: `OfflineFirstWalletRepositoryTest`, `BackupRepositoryTest`, `MigrationTest`.
- [x] T3. Form thẻ, dòng thẻ ở màn hình Ví, nút "Thanh toán thẻ", điều chỉnh theo dư nợ. Check: `WalletsViewModelTest`.
