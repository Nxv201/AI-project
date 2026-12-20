# Biểu tượng cho danh mục tự tạo (bản 1.4.0)

Người dùng duyệt ngày 20/12/2026: dùng bộ Material Icons Rounded (đã có trong app, cùng kiểu với icon của danh mục
có sẵn), khoảng 100 icon không trùng nhau. Danh mục có sẵn giữ icon cố định; màu vẫn do app chọn theo danh mục.

- 108 icon chia 9 nhóm (Ăn uống, Đi lại, Nhà cửa và hoá đơn, Sức khoẻ, Mua sắm và làm đẹp, Giải trí và thể thao,
  Gia đình và thú cưng, Công việc và học tập, Tiền và khác). Không icon nào trùng nhau hay trùng icon danh mục có sẵn.
- Hộp thoại "Danh mục mới" có ô tên và lưới chọn icon (mặc định là icon nhãn như trước).
- Nhấn giữ danh mục tự tạo mở "Sửa danh mục": đổi tên, đổi icon, hoặc Xoá (vẫn hỏi lại trước khi xoá).
- Room v15: cột `icon` (tên icon, có thể trống) trong `categories`. Sao lưu v12: trường `icon` tuỳ chọn; tệp cũ và
  tên icon lạ đọc thành không có icon.

## Tiêu chí chấp nhận

- AC45. Given thêm danh mục "Cầu lông" chọn icon cầu lông, When ghi một khoản chi vào đó, Then danh mục và khoản chi
  đều hiện icon cầu lông. Test: `OfflineFirstLedgerRepositoryTest.ac45_*`, `CategoryVisualsTest.ac45_*`,
  `CategoryEditorDialogTest.ac45_*`, `AddTransactionViewModelTest.ac45_*`.
- AC46. Given danh mục tự tạo "Cà phê", When nhấn giữ và đổi thành "Trà sữa" với icon trà, Then mọi nơi hiện tên và
  icon mới; tên trùng danh mục khác bị chặn; danh mục có sẵn không sửa được. Test: `*.ac46_*`.
- AC47. Given bản sao lưu có danh mục kèm icon, When nhập lại, Then icon còn nguyên; tệp v11 trở về trước vẫn nhập
  được. Test: `BackupRepositoryTest.ac47_*`, `MigrationTest.migrate14To15_*`.
