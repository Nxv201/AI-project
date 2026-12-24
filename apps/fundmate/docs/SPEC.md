# FundMate: quản lý tài chính cá nhân và quỹ nhóm

## Vấn đề

Các app hiện có (Money Lover, MISA, Sổ Thu Chi...) chỉ quản lý tiền của **một người**.
Nhưng nhiều người còn giữ hoặc góp tiền cho **quỹ nhóm**: CLB cầu lông, nhóm bạn đi du lịch, quỹ lớp, quỹ phòng trọ.
Quỹ nhóm thường được ghi bằng Excel hoặc tin nhắn Zalo, nên khó biết quỹ còn bao nhiêu, ai đã đóng, ai còn nợ.

## Ý tưởng

Một app có hai "không gian" dùng chung một sổ:
1. **Cá nhân**: thu, chi, phân loại, số dư.
2. **Nhóm**: mỗi nhóm có thành viên, quỹ chung, các khoản đóng góp và chi tiêu, số dư từng người.

Điểm nối hai phần: khi *tôi* đóng quỹ nhóm, app tự ghi một khoản chi cá nhân "Đóng quỹ <tên nhóm>", nên sổ cá nhân luôn đúng mà không phải nhập hai lần.

## Người dùng chính

- **Thủ quỹ** CLB: ghi ai đóng bao nhiêu, mỗi buổi thuê sân hết bao nhiêu, chia cho ai, xem quỹ còn bao nhiêu.
- **Thành viên**: theo dõi chi tiêu cá nhân, biết mình đã đóng bao nhiêu và còn nợ quỹ bao nhiêu.

## Quyết định sản phẩm

| Chủ đề | Quyết định | Ghi chú |
|---|---|---|
| Lưu trữ | **Local-first** (Room trên máy), chưa đồng bộ | Người dùng chọn ngày 2026-12-17. Repository tách lớp để thêm đồng bộ sau |
| Tiền tệ | VND, lưu số nguyên (đồng), không có số lẻ | Đổi được sau bằng cột `currency` |
| Vai trò | Thủ quỹ, Thành viên | MVP chỉ hiển thị; vì local-first nên người dùng máy này là người ghi |
| Sửa/xoá | Sổ cá nhân: sửa và xoá (đợt 1). Nhóm: sửa và xoá khoản, đổi thành viên, xoá nhóm (bản 1.8.0) | Sửa giao dịch theo SPEC cá nhân ngày 16/12/2026 |
| "Tôi" ứng tiền trả hộ nhóm | Không ghi vào sổ cá nhân (chỉ đóng quỹ và tiền trả lại mới ghi) | Chốt mặc định ở lát cắt 2 |
| Phân phối | Cài bằng APK, không lên Google Play; không đăng nhập, không máy chủ; không khoá PIN | Theo SPEC cá nhân ngày 16/12/2026 |
| "Tôi" trong nhóm | Mỗi nhóm có đúng một thành viên `isMe = true` | Dùng để nối sang sổ cá nhân |
| Trả tiền bằng QR | FundMate chỉ chuẩn bị thông tin và ghi khoản chi. App ngân hàng chuyển tiền; FundMate không giữ tiền | Người dùng duyệt ngày 23/12/2026 |

## Mô hình số dư nhóm

- **Quỹ nhóm** = tổng đóng góp − tiền trả lại + thu khác + tiền khách trả − tổng chi tiêu trả *từ quỹ*.
- Một khoản chi nhóm có người trả (quỹ, hoặc một thành viên ứng tiền) và danh sách người tham gia, chia đều.
- **Số dư thành viên** = (đã đóng − đã nhận lại + đã ứng trả hộ) − (phần chia của mình trong các khoản chi) + (phần của mình trong thu
  khác) + (phần nhận từ số dư của người đã nghỉ, âm khi nhóm gánh nợ cho họ; số dư của chính người nghỉ về 0).
  Dương: quỹ/nhóm đang giữ tiền của người đó. Âm: người đó đang nợ.
- Tổng số dư của mọi thành viên, kể cả người đã nghỉ, luôn bằng tiền trong quỹ.
- Phần chia không chia hết: người tham gia đầu danh sách gánh thêm 1 đồng mỗi người cho tới khi đủ, nên tổng luôn khớp.

Ví dụ: CLB 4 người, mỗi người đóng 200.000đ (quỹ 800.000đ). Buổi tối thuê sân 300.000đ trả từ quỹ, 3 người chơi.
Quỹ còn 500.000đ; 3 người chơi mỗi người còn 100.000đ, người nghỉ còn 200.000đ.

## Phạm vi MVP

| # | Lát cắt | Câu chuyện người dùng |
|---|---|---|
| 1 | **Sổ cá nhân** | Thêm khoản thu/chi (số tiền, danh mục, ghi chú, ngày); xem danh sách và số dư tháng này; xoá khoản ghi sai (sửa, danh mục, sao lưu: xem "Phần cá nhân" bên dưới) |
| 2 | **Nhóm và thành viên** | Tạo nhóm, thêm thành viên (có "tôi"), đặt thủ quỹ |
| 3 | **Đóng quỹ và chi nhóm** | Ghi đóng góp; ghi chi tiêu (trả từ quỹ hoặc thành viên ứng, chia đều cho người tham gia); xem quỹ còn bao nhiêu và lịch sử |
| 4 | **Số dư thành viên** | Xem từng người dư/nợ; đóng góp của "tôi" tự vào sổ cá nhân |

Ngoài MVP: đồng bộ nhiều máy, ngân sách theo danh mục, báo cáo biểu đồ, nhắc đóng quỹ định kỳ, xuất báo cáo cho nhóm, nhiều tiền tệ, chia không đều.

## Tiêu chí chấp nhận (tóm tắt)

- Given sổ trống, When thêm khoản chi 50.000đ "Ăn uống", Then danh sách có khoản đó và số dư tháng là −50.000đ.
- Given nhóm có quỹ 800.000đ, When ghi chi 300.000đ từ quỹ cho 3 người, Then quỹ còn 500.000đ và mỗi người tham gia bị trừ 100.000đ.
- Given "tôi" là thành viên nhóm, When ghi "tôi" đóng 200.000đ, Then sổ cá nhân có khoản chi 200.000đ danh mục "Quỹ nhóm".
- Dữ liệu còn nguyên sau khi tắt app hoặc xoay màn hình.

## Phần cá nhân: các đợt phát hành

Theo SPEC "App quản lý tài chính cá nhân" người dùng duyệt ngày 16/12/2026 (một người dùng, Android, offline, VND).
FundMate làm thêm phần quỹ nhóm ở trên; phần cá nhân đi theo các đợt sau.

| Đợt | Nội dung | Trạng thái |
|---|---|---|
| 1 | Ghi, **sửa**, xoá giao dịch; danh mục có sẵn + **tự thêm**; tổng theo tháng (thu, chi, chênh lệch, **chi theo danh mục từ nhiều đến ít**, **chọn tháng**); **xuất/nhập sao lưu** gồm cả dữ liệu nhóm | Xong (PR #8) |
| 2 | Ngân sách theo danh mục và cảnh báo ("vượt ngân sách X"; mức "gần vượt" 80% bỏ từ bản 1.2.0 theo yêu cầu ngày 20/12/2026) | Xong (PR #10) |
| 3 | Theo dõi nợ và cho vay, gộp với số dư của "tôi" trong các quỹ nhóm (tab Nợ) | Xong (PR #11) |
| 4 | Mục tiêu tiết kiệm (tab Tiết kiệm, gửi thêm / rút ra) | Xong (PR #12) |

## Ngân sách theo tháng, giống Money Lover

Thiết kế người dùng duyệt ngày 20/12/2026. Hạn mức có tháng bắt đầu (sửa từ một tháng không đổi các tháng trước), có hạn mức
"Tất cả khoản chi", màn Ngân sách có "Số tiền bạn có thể chi", số ngày còn lại và vạch "Hôm nay". Kế hoạch, công thức và tiêu chí
AC31-AC38 trong `docs/plans/2026-12-20-budgets-by-month.md`. Ngân sách theo ví, ngày bắt đầu tháng tuỳ chỉnh, cộng dồn phần dư và
thông báo đẩy để đợt sau. Bấm một dòng để mở màn Chi tiết: nên chi mỗi ngày, đã chi mỗi ngày, dự kiến cuối tháng, biểu đồ
chi cộng dồn và các khoản chi trong tháng. Phát hành ở bản 1.2.0.

Phần nâng cao (ngày bắt đầu tháng tuỳ chỉnh, theo ví, cộng dồn, thông báo, chu kỳ): `docs/plans/2026-12-20-budgets-advanced.md`,
tiêu chí từ AC39.

## Biểu tượng danh mục tự tạo

Bản 1.4.0: chọn icon (108 icon Material Rounded, 9 nhóm) khi thêm danh mục; nhấn giữ danh mục tự tạo để đổi tên, icon
hoặc xoá. Tiêu chí AC45-AC47 trong `docs/plans/2026-12-20-category-icons.md`. Cách thêm icon mới:
`docs/HOW-TO-ADD-CATEGORY-ICONS.md`.

## Sổ dạng lịch, giống Money Lover

Thiết kế người dùng duyệt ngày 21/12/2026 (mockup bản 2: header giữ nguyên, bỏ 3 tab tháng, thanh điều hướng giữ nguyên).
Bản 1.5.0. Thanh "Danh sách | Lịch" dưới header Sổ cá nhân; app nhớ chế độ đã chọn. Ở chế độ Lịch: ô Thu / Chi /
Chênh lệch của tháng, lưới T2 đến CN, mỗi ngày ghi tổng thu (+, xanh lá) và tổng chi (−, đỏ) dạng rút gọn "250k", "1,53tr",
"11,3tr"; hôm nay tô tròn, ngày đang chọn có viền; bên dưới là các khoản của ngày đang chọn. Điều chỉnh số dư không tính vào ô
ngày (như tổng tháng). Chuyển tiền giữa ví không hiện ở chế độ Lịch.

- AC48: Given chế độ Lịch, When mở tháng hiện tại, Then ngày hôm nay được chọn và danh sách bên dưới là các khoản của hôm nay.
- AC49: Given một ngày có thu 7.190.000đ và chi 355.000đ, Then ô ngày đó ghi "+7,19tr" và "−355k".
- AC50: Given chế độ Lịch, When chạm vào một ngày khác, Then danh sách bên dưới đổi sang các khoản của ngày đó; ngày không có
  khoản nào ghi "Chưa có khoản nào trong ngày này".
- AC51: Given đang chọn một ngày trên lịch, When bấm "+", Then form thêm khoản mở sẵn ngày đó (không quá hôm nay).
- AC52: Given đã chọn Lịch, When mở lại app, Then Sổ vẫn ở chế độ Lịch.

## Màn hình mở app

Thiết kế người dùng duyệt ngày 22/12/2026. Bản 1.6.0, thêm 1 giây tối thiểu ở 1.6.1. Khi mở app: nền xanh FundMate (đậm hơn khi máy ở chế độ tối), ví trắng ở
giữa, tên "FundMate" ở dưới (chỉ từ Android 12). Khoá ví trượt vào trong 0,3 giây (từ Android 12). Màn hình hiện ít nhất
1 giây để kịp nhìn thấy, chờ tới khi Sổ cá nhân có dữ liệu, rồi mờ đi trong 0,15 giây. Xoay máy thì không hiện lại 1 giây này.

- AC53: Given vừa mở app, When Sổ cá nhân tải xong và đã đủ 1 giây, Then màn hình mở app mờ đi và Sổ hiện ngay, không qua vòng xoay.
- AC54: Given dữ liệu tải lâu hơn 1,5 giây, Then màn hình mở app vẫn mờ đi và Sổ hiện vòng xoay như trước.

## Quét QR để ghi khoản chi

Thiết kế người dùng duyệt ngày 23/12/2026, làm dần trong nhiều PR và phát hành ở bản 1.7.0:

| Phần | Nội dung | Trạng thái |
|---|---|---|
| 1 | Chọn ảnh mã QR, form Thêm khoản mở ra với người nhận và số tiền điền sẵn | Xong |
| 2 | Lưu khoản chi rồi mở thẳng app MB, người nhận và số tiền đã điền sẵn | Xong |
| 3 | Quét bằng camera | Xong |
| 4 | Nhớ quán quen: danh mục, ghi chú, ví chọn sẵn như lần trước | Xong |
| 5 | Thẻ "Đã chuyển chưa?", phát hành 1.7.0 | Xong |
| 6 | Ảnh QR có sẵn số tiền, cho app ngân hàng không tự điền | Để bản 1.8.1 |

Nút QR nằm trên nút "+" ở Sổ cá nhân, mở màn "Quét mã QR". Đưa mã vào khung thì máy rung nhẹ và form mở ra ngay. Màn này còn có
"Chọn ảnh" cho mã nằm trong máy, "Ghi tay" và đèn pin. Hình từ camera và ảnh được đọc ngay trên máy, không lưu lại và không gửi đi
đâu. Trên form, thẻ người nhận thay chỗ công tắc Khoản chi / Khoản thu: tên ngân hàng và số tài khoản, thêm tên người nhận nếu mã
có. Tên đó cũng điền sẵn vào ghi chú. Mã sai mã kiểm (CRC) thì không dùng, để không bao giờ đưa nhầm số tài khoản.

Mỗi khoản trả bằng QR nhớ người nhận: ngân hàng và số tài khoản, hoặc tên nếu là mã của cửa hàng. Quét lại người đó thì thẻ người
nhận có nhãn "Quán quen", danh mục, ghi chú và ví chọn sẵn như lần trả gần nhất. Người nhận mới thì lấy danh mục và ví của lần trả
QR gần nhất, vì có cửa hàng dùng một số tài khoản riêng cho mỗi đơn. Chưa trả bằng QR lần nào thì chọn ví Ngân hàng đầu tiên. File
sao lưu từ phiên bản 13 có người nhận, tức là có số tài khoản của người khác.

Máy có app MB thì nút "Lưu" thành "Lưu và mở MB"; muốn chỉ lưu thì chọn "Không mở app" ở nút "Mở: MB". FundMate viết số tiền vào
mã rồi đưa thẳng cho app MB, không qua trang web nào và không cần quyền Internet. App ngân hàng khác được thêm sau khi thử trên
máy thật và thấy tự điền đúng.

FundMate không giữ tiền và không biết bạn đã bấm chuyển hay chưa. Khoản chi được tính ngay khi lưu, rồi đầu Sổ có thẻ hỏi, ví dụ
"Đã chuyển 45.000đ cho Cơm tấm Cô Ba chưa?". Bấm "Chưa" thì có thể mở lại MB, sao chép số tài khoản để trả bằng app khác, sửa số
tiền, hoặc xoá khoản. Mỗi lần chỉ hỏi khoản mới nhất. Không trả lời thì thẻ tự ẩn 24 giờ sau lần đầu nhìn thấy; khoản chi vẫn giữ và
dòng đó ghi "chưa rõ đã chuyển", nhấn giữ dòng để chọn "Đã chuyển". Sửa khoản cũng coi như đã chuyển. Mã đưa sang app ngân hàng nằm
trong máy tới khi xác nhận, để mở lại đúng từng ký tự; mã không phải chuyển khoản thì không giữ, vì có thể chứa số thẻ.

Tiêu chí bị nhảy số thuộc các phần sau hoặc đã bỏ.

- AC55: Given mã VietQR có số tiền 180.000đ và nội dung chuyển khoản, When đọc mã, Then ra đúng ngân hàng, số tài khoản, số tiền và
  nội dung.
- AC56: Given mã sai một ký tự, mã bị cắt cụt, link web hoặc chữ bất kỳ, When đọc mã, Then ra đúng lý do không dùng được, app không
  bị văng.
- AC57: Given mã chuyển khoản không có số tiền hoặc có số tiền khác, When nhập 95.000đ rồi mở app ngân hàng, Then mã đưa đi có đúng
  95.000đ và mã kiểm (CRC) đúng, các trường khác giữ nguyên; số tiền không đổi thì mã giữ nguyên từng ký tự.
- AC59: Given database v15 có khoản thu chi, When nâng lên v17, Then mọi khoản còn nguyên, chưa có người nhận và không khoản nào bị
  hỏi "Đã chuyển chưa?".
- AC60: Given đã trả một tài khoản hai lần, lần sau là "Ăn uống", ghi chú "Cơm tấm Cô Ba", ví MB, When quét lại, Then thẻ người nhận
  có nhãn "Quán quen", ba thứ đó chọn sẵn, chỉ còn gõ số tiền; tài khoản khác cùng ngân hàng thì chỉ lấy danh mục và ví, không lấy
  ghi chú.
- AC61: Given file sao lưu phiên bản 12, When nhập vào, Then đọc được; khoản trả bằng QR xuất rồi nhập lại thì người nhận còn nguyên.
  Khoản chưa xác nhận thì file không chứa mã QR, nhập lại coi như đã chuyển.
- AC62: Given khoản gần nhất trả bằng QR từ ví MB, trước đó ghi tay bằng Tiền mặt, When mở Thêm khoản, Then ví mặc định vẫn là Tiền
  mặt.
- AC63: Given đã cho dùng camera, When camera thấy mã thanh toán, Then máy rung nhẹ và form mở đúng một lần, dù các khung hình sau vẫn
  thấy mã đó.
- AC64: Given chưa cho dùng camera, When mở màn quét, Then thấy lý do và ba nút "Cho phép camera", "Chọn ảnh", "Ghi tay"; đã từ chối
  hẳn thì "Cho phép camera" mở trang cài đặt của app.
- AC65: Given ảnh có mã QR (chụp, chụp màn hình, nhận qua Zalo), When chọn ảnh, Then đọc được mã; ảnh không có mã thì báo "Không thấy mã
  QR trong ảnh".
- AC66: Given mã của cửa hàng (dịch vụ `QRPUSH`), VNPAY-QR hoặc mã chuyển tới thẻ, When quét hoặc chọn ảnh, Then form vẫn mở, điền
  tên và số tiền nếu mã có, không hiện số thẻ; mã QR khác thì báo "Mã QR này không phải mã chuyển khoản".
- AC67: Given manifest đã gộp mọi thư viện, Then app không xin quyền Internet; quyền phải hỏi người dùng chỉ có camera và thông báo.
- AC70: Given mã có số tiền 180.000đ, When mở form, Then số tiền điền sẵn và vẫn sửa được.
- AC71: Given đang nhập trên form mở từ mã QR, When app bị hệ thống tắt rồi mở lại, Then người nhận, số tiền, danh mục và ví còn
  nguyên.
- AC73: Given form mở từ mã QR và máy có app MB, When bấm "Lưu và mở MB", Then khoản chi vào sổ trước rồi app MB mới mở; app không mở
  được thì báo "Đã lưu khoản chi. Không mở được MB." và sổ chỉ có một khoản; chọn "Không mở app" thì chỉ lưu.
- AC77: Given danh sách app ngân hàng trong FundMate, Then app nào cũng được khai trong manifest để Android cho biết máy có cài hay
  không; máy không cài app nào thì form chỉ có nút "Lưu".
- AC81: Given vừa bấm "Lưu và mở MB" cho khoản 45.000đ, When quay lại FundMate, Then đầu Sổ, cả Danh sách và Lịch, có thẻ hỏi; số
  dư, ngân sách và tổng ngày đã tính khoản này.
- AC82: Given thẻ đang hiện, When bấm "Đã chuyển", Then thẻ mất, khoản giữ nguyên; còn khoản khác chưa trả lời thì hỏi tiếp khoản đó.
- AC83: Given chưa trả, When bấm "Chưa" rồi "Xoá khoản này", Then khoản mất; bấm Hoàn tác thì khoản và thẻ trở lại như cũ.
- AC84: Given app bị tắt khi đang ở app ngân hàng, When mở lại, Then thẻ vẫn còn và "Mở lại MB" đưa sang đúng mã ban đầu, kể cả số
  hoá đơn; quá 24 giờ từ lần đầu thấy thẻ thì không hỏi nữa, khoản vẫn được tính và dòng đó ghi "chưa rõ đã chuyển".
- AC86: Given trả số tiền khác, When bấm "Chưa" rồi "Sửa số tiền" và lưu, Then khoản có số tiền mới và không bị hỏi lại.
- AC97: Given trả bằng MB, When bấm "Lưu và mở MB", Then app MB được gọi thẳng với mã có số tiền; mã cửa hàng, VNPAY-QR hoặc mã chuyển
  tới thẻ thì MB mở ở màn hình đầu, dòng dưới nút nhắc quét lại mã và số tiền cần gõ.

## Quản lý quỹ nhóm và đổi thành viên

Người dùng yêu cầu ngày 23/12/2026: đủ chức năng cho một thủ quỹ và đổi được thành viên về sau. Làm trong sáu phần, cả sáu là bản
1.8.0. Phạm vi, quy tắc và tiêu chí AC98-AC154 trong `docs/plans/2026-12-23-quan-ly-quy-nhom.md`.

| Phần | Nội dung | Trạng thái |
|---|---|---|
| 1 | Ghi nhiều người đóng quỹ một lần, xoá được cả lần | Xong |
| 2 | Sửa khoản đóng và khoản chi đã ghi | Xong |
| 3 | Thêm người, đổi tên, cho nghỉ, cho tham gia lại, đổi thủ quỹ | Xong |
| 4 | Xem số dư từng người từ đâu ra, chọn ví khi "tôi" đóng quỹ | Xong |
| 5 | Trả lại tiền cho thành viên, xoá nhóm | Xong |
| 6 | Thu khác, xử lý số dư của người đã nghỉ | Xong |

Form Đóng quỹ mở ra chưa chọn ai. Chọn một hay nhiều người, hoặc bấm "Chọn hết"; số tiền là **của mỗi người**, dòng "Tổng 800.000đ
cho 4 người" cho biết cả lần. Lưu tất cả hoặc không lưu gì. Có "Tôi" trong số đó thì sổ cá nhân thêm đúng một khoản, bằng phần của
"Tôi". Form khoản chi cũng có "Chọn hết" và "Bỏ chọn hết" cho phần "Chia đều cho".

Form cho biết ai đã đóng trong tháng của ngày đang chọn. Chọn lại người đã đóng thì có dòng nhắc màu cảnh báo kèm nút "Bỏ chọn",
vẫn lưu được vì có người đóng nhiều lần một tháng.

Xoá một khoản đóng được ghi cùng lần với khoản khác thì hộp hỏi cho chọn "Xoá khoản này" hoặc "Xoá cả 12 khoản", để gõ sai số tiền
cho cả nhóm thì không phải xoá từng dòng.

Báo cáo gửi nhóm có thêm dòng "Đã đóng trong tháng 12:" với đủ tên người đã đóng, không nêu ai chưa đóng. Những người đóng cùng ngày,
cùng số tiền, cùng ghi chú gộp thành một dòng, ví dụ "12 người đóng quỹ: +200.000đ/người", để 10 dòng gần đây còn chỗ cho khoản chi.
Một người đóng hai lần giống hệt nhau thì vẫn là hai dòng.

Chạm vào một dòng trong lịch sử nhóm để sửa khoản đó, trừ dòng về số dư của người đã nghỉ. Khoản đóng đổi được người, số tiền, ngày, ghi
chú; form sửa chỉ chọn một người và không nhắc ai đã đóng trong tháng. Khoản chi đổi được mọi ô, phần chia tính lại từ đầu; không đổi số
tiền và người thì phần từng người giữ đúng từng đồng. App bị hệ thống tắt giữa chừng thì mở lại vẫn thấy bản đang sửa; khoản đã bị xoá
thì form tự đóng.

Sửa khoản đóng của "tôi" là sửa luôn khoản của nó trong sổ cá nhân, không tạo khoản thứ hai. Đổi người đóng từ "tôi" sang người khác,
hoặc chọn "Không ghi sổ cá nhân", thì khoản trong sổ cá nhân bị xoá, form báo trước; đổi ngược lại thì sổ cá nhân có thêm khoản mới.
Hộp hỏi xoá chỉ nhắc tới sổ cá nhân khi khoản đó có khoản trong sổ thật.

Có "Tôi" trong số người đóng thì form hỏi "Trừ từ ví nào của bạn?", chọn sẵn ví mặc định. Chọn "Không ghi sổ cá nhân" thì quỹ vẫn tăng
mà sổ cá nhân không có khoản nào. Mở khoản cũ ra sửa thì vẫn là lựa chọn lúc ghi: ví đã lưu trữ thì giữ được, nhưng không chuyển sang
một ví lưu trữ khác. Khoản do nhóm ghi vào sổ không làm đổi ví chọn sẵn của form Thêm khoản.

"Sửa nhóm" trong nút ⋮ ở màn nhóm, hoặc "Thêm thành viên" ở thẻ thành viên, mở form "Sửa nhóm": đổi tên nhóm, thêm người, đổi tên,
đổi thủ quỹ, bỏ người khỏi danh sách. Chưa bấm Lưu thì chưa đổi gì. Người mới bắt đầu từ 0đ, đứng cuối, không gánh khoản cũ; muốn tính họ vào
khoản cũ thì mở khoản đó ra sửa. Khoản cũ luôn hiện tên mới nhất; ghi chú đã có trong sổ cá nhân thì giữ nguyên.

Người bị bỏ khỏi danh sách xuống phần "Không tham gia", dòng của họ nói rõ điều sẽ xảy ra khi lưu. Đã có khoản thì thành đã nghỉ từ
hôm nay, dù đang dư hay đang nợ; số dư và lịch sử giữ nguyên, tiền trong quỹ không đổi. Chưa có khoản nào thì xoá hẳn. "Cho tham gia
lại" là đúng người cũ, cùng vị trí và số dư. Tên không được trùng, không phân biệt hoa thường, kể cả với người đã nghỉ. Thủ quỹ luôn
đang tham gia: bỏ thủ quỹ thì "tôi" thành thủ quỹ, form báo trước. "Tôi" không nghỉ và không xoá được.

Người đã nghỉ còn số dư vẫn có trong thẻ thành viên và báo cáo gửi nhóm; đã về 0đ thì chỉ hiện khi bấm "Đã nghỉ (2)". Họ không có
trong form ghi mới. Mở khoản cũ có họ (đã đóng, đã ứng hoặc đã tham gia) thì form vẫn có tên họ kèm "(đã nghỉ)".

Thẻ thành viên ghi mỗi người đóng gần nhất ngày nào; tiền trả lại không tính là đóng. Chạm vào tên để mở bảng của người đó: đã đóng, đã
ứng, phần chia, đã nhận lại, chỉ in dòng khác 0đ và cộng lại đúng bằng số dư. Trong bảng có "Đóng quỹ" (đang nợ thì điền sẵn số nợ),
"Đổi tên", "Cho nghỉ" (trừ "tôi"). Người đã nghỉ thì có "Thu nợ 50.000đ" khi còn nợ, và "Cho tham gia lại". Đổi tên, cho nghỉ và cho tham
gia lại mở form "Sửa nhóm" với việc đó làm sẵn, bấm Lưu mới đổi.

Bảng của người còn dư có "Trả lại tiền", số tiền điền sẵn bằng số dư. Trả nhiều hơn số dư hoặc nhiều hơn tiền trong quỹ thì form báo mà
vẫn lưu được. Quỹ và số dư giảm đúng số đó; lịch sử và báo cáo ghi "Trả lại An −100.000đ", không tính là đóng quỹ. Chạm vào dòng đó để
sửa số tiền, ngày, ghi chú, ví; nhầm người thì xoá rồi ghi lại. Người đã nghỉ được trả hết thì về 0đ và vào phần "Đã nghỉ".

Trả lại cho "tôi" thì form hỏi "Tiền về ví nào của bạn?" và sổ cá nhân có khoản thu "Thu khác", trừ phần "tôi" từng ứng: lúc ứng, sổ cá
nhân không ghi gì, nên khi lấy lại cũng không ghi. Số ghi sổ = số trả lại − phần ứng chưa hoàn, không nhỏ hơn 0; form nói rõ từng phần.
Phần ứng chưa hoàn tính theo thứ tự ghi vào app, không theo ngày của khoản, và chỉ tính khoản ghi trước lần trả lại đó. Ví dụ "tôi" đóng
2.000.000đ, ứng 500.000đ, phần chia 1.800.000đ, được trả lại 700.000đ thì sổ cá nhân ghi thu 200.000đ.

- Chọn "Không ghi sổ cá nhân" thì app coi phần ứng đã được hoàn bằng lần đó.
- Ai đã tự ghi tay khoản ứng vào sổ cá nhân thì khi nhận lại hãy chọn "Không ghi sổ cá nhân", rồi tự ghi tay khoản thu.
- Sửa hoặc xoá một khoản "tôi" ứng, hay một lần trả lại cũ, thì số đã ghi sổ của các lần trả lại ghi sau nó không tự đổi. Muốn đúng lại
  thì mở các lần đó, từ cũ tới mới, và lưu lại; form đang là "Không ghi sổ cá nhân" mà lần đó thật ra có vào ví thì chọn lại ví rồi mới
  lưu.

Form Đóng quỹ có hai loại: "Thành viên đóng" và "Thu khác". Thu khác là tiền không của riêng ai, như tài trợ, tiền phạt, tiền dư cũ: tiền
vào quỹ và chia đều cho những người được chọn, chọn sẵn mọi người đang tham gia. Không ai được tính là đã đóng, sổ cá nhân không đổi.
Lịch sử và báo cáo ghi "Thu khác" kèm ghi chú. Chạm vào dòng đó để sửa: form giữ đúng những người đã được chia, kể cả người đã nghỉ, và
không tự thêm người mới. Khoản đóng và thu khác không đổi qua lại được; nhầm loại thì xoá rồi ghi lại.

Người đã nghỉ còn dư mà không lấy lại thì chọn "Để lại cho nhóm"; còn nợ mà không trả thì chọn "Nhóm gánh phần nợ". Bảng hỏi "Chia cho
ai?" trong số người đang tham gia, chọn sẵn tất cả. Số dư của người nghỉ về 0đ, phần đó chia đều cho những người được chọn, tiền trong quỹ
không đổi, sổ cá nhân không đổi. Ví dụ Chi nghỉ còn dư 200.000đ và để lại cho ba người thì Tôi và An mỗi người thêm 66.667đ, Bình thêm
66.666đ. Lịch sử và báo cáo ghi "Chi để lại phần dư cho nhóm" hoặc "Nhóm gánh phần nợ của An", số tiền không có dấu. Khoản này không
sửa được; xoá đi thì mọi số dư trở lại như trước.

- Người nghỉ nhượng suất cho người mới: dùng "Để lại cho nhóm" và chỉ chọn người nhận.
- Khách trả giá cố định: ghi khoản chi cho riêng thành viên, rồi ghi tiền khách bằng Thu khác chia cho đúng những người đó. Ví dụ khoản
  chi 500.000đ cho 6 người và thu khác 120.000đ: hai người đầu gánh 63.334đ, bốn người sau 63.333đ.

"Xoá nhóm" trong nút ⋮ hỏi lại một lần rồi xoá hết thành viên và mọi khoản của nhóm, không lấy lại được. Các khoản trong sổ cá nhân vẫn
giữ, số dư ví không đổi; chúng thành khoản thường, sửa và xoá được từ Sổ. Vì là khoản thường nên chúng cũng được tính khi chọn sẵn ví:
nếu khoản mới nhất trong sổ là của nhóm đã xoá thì form Thêm khoản chọn sẵn ví của khoản đó, cho tới lần ghi tay tiếp theo.

Đổi thủ quỹ chỉ đổi nhãn, sổ vẫn nằm ở máy này. File sao lưu có cả sổ cá nhân nên không dùng để bàn giao cho thủ quỹ mới. Từ phần 3
file sao lưu là phiên bản 14 và dữ liệu trên máy được nâng cấp: file cũ vẫn nhập được, nhưng không cài lùi về bản cũ hơn được.

## Nguồn tiền (ví), giống Money Lover

Thiết kế người dùng duyệt ngày 18/12/2026. Mỗi giao dịch cá nhân thuộc đúng một ví (Tiền mặt, Ngân hàng, Ví điện tử, Khác).
Số dư ví = số dư ban đầu + thu − chi (± chuyển khoản từ đợt V2). Ví thẻ tín dụng ở đợt V4. Nối nợ/tiết kiệm vào ví: người dùng nói không cần (19/12/2026).

| Đợt | Nội dung | Trạng thái |
|---|---|---|
| V1 | Ví, gắn ví vào giao dịch, màn hình Ví, "Tổng các ví" ở Sổ | Xong. Tiêu chí AC17-AC21, AC25 trong `docs/plans/2026-12-18-wallets-1.md` |
| V2 | Chuyển tiền giữa các ví | Xong. Tiêu chí AC22 trong `docs/plans/2026-12-18-wallets-2.md` |
| V3 | Điều chỉnh số dư, lọc Sổ theo ví | Xong. Tiêu chí AC23, AC24 trong `docs/plans/2026-12-18-wallets-3.md` |
| V4 | Ví thẻ tín dụng: hạn mức, ngày sao kê, hạn thanh toán, thanh toán thẻ | Đang làm. Tiêu chí AC26-AC30 trong `docs/plans/2026-12-19-credit-card-wallet.md` |

Tiêu chí chấp nhận: dùng nguyên văn mục 1-5 (đợt 1) và 6-8 (đợt 2) của SPEC cá nhân; chi tiết kiểm thử trong `docs/plans/`.
Sao lưu là một file JSON chứa **toàn bộ** dữ liệu (giao dịch, danh mục, nhóm, thành viên, đóng góp, chi tiêu, khách). Nhập file sẽ **thay** dữ liệu hiện có sau khi người dùng xác nhận; file hỏng thì báo lỗi và giữ nguyên dữ liệu.
