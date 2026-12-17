# Kế hoạch: Chia sẻ báo cáo quỹ nhóm (2026-12-17)

Nguồn: mục "xuất báo cáo cho nhóm" (ngoài MVP trong `docs/SPEC.md`), người dùng bảo "tiếp tục". Package `com.nxv.fundmate`, file dưới `app/src/main/java/com/nxv/fundmate/` (test: `app/src/test/java/com/nxv/fundmate/`). Build/kiểm tra chạy trên GitHub Actions.

## Câu chuyện người dùng
Là thủ quỹ, tôi muốn gửi tình hình quỹ vào nhóm Zalo bằng một lần bấm, để mọi người thấy quỹ còn bao nhiêu và ai đang nợ mà không phải tự gõ lại.

## Quyết định (mặc định, không chặn việc làm)
1. Báo cáo là **văn bản thuần** (Zalo, Messenger, SMS đều dán được), gửi qua bảng chia sẻ của Android (`Intent.ACTION_SEND`, `text/plain`). Chưa làm ảnh.
2. Nội dung: tên nhóm + ngày lập, quỹ còn, số dư từng thành viên (theo thứ tự trong nhóm, ghi "thủ quỹ", "đang dư"/"đang nợ"), tối đa **10 khoản gần nhất**, dòng cuối "Gửi từ FundMate".
3. Không ghi hậu tố "(tôi)": người nhận không biết "tôi" là ai.
4. Không cần quyền, dependency hay thay đổi database.

## Tiêu chí chấp nhận
- AC1: Given CLB 4 người mỗi người đóng 200.000đ, chi 300.000đ từ quỹ cho 3 người, When lập báo cáo ngày 17/12/2026, Then văn bản có "Quỹ CLB cầu lông (17/12/2026)", "Quỹ còn: 500.000đ", "- Chi: 200.000đ (đang dư)" và dòng chi "Thuê sân: −300.000đ".
- AC2: Given một thành viên đang nợ, Then dòng của họ có "(đang nợ)" và số âm; người số dư 0đ không có chú thích.
- AC3: Given nhóm có 12 khoản, Then báo cáo chỉ liệt kê 10 khoản mới nhất và ghi "10 khoản gần nhất".
- AC4: Given khoản chi có 2 khách, Then dòng chi có "+2 khách, khách trả 200.000đ vào quỹ".
- AC5: Given màn hình chi tiết nhóm đã tải, Then thanh trên có nút "Chia sẻ báo cáo quỹ"; bấm vào mở bảng chia sẻ với văn bản ở trên. Khi đang tải hoặc không tìm thấy nhóm thì không có nút.

## Nhiệm vụ
- [x] **T1. Định dạng báo cáo** — tạo `feature/groups/FundReportFormatter.kt` (`format(resources, state, today): String`, dùng chuỗi trong `res/values/strings.xml`, `VndFormatter`).
  Check: `FundReportFormatterTest` (Robolectric) cho AC1-AC4; `./gradlew :app:testDebugUnitTest --tests "*FundReportFormatterTest"`.
- [x] **T2. Ngày lập báo cáo** — `GroupDetailViewModel` nhận `TimeProvider`, thêm `reportDate()`.
  Check: sửa `GroupDetailViewModelTest` dùng `FakeTimeProvider`.
- [x] **T3. Nút Chia sẻ** — `GroupDetailScreen` thêm `onShare` vào `TopAppBar.actions` (chỉ khi `Success`); `GroupDetailRoute` dựng văn bản và mở `Intent.createChooser`.
  Check: `GroupDetailScreenTest` (AC5: nút hiện, bấm gọi `onShare`); `./gradlew :app:lintDebug`.
- [x] **T4. Tài liệu** — `docs/HOW-TO-USE.md` thêm ví dụ thứ tư; CI xanh.
  Check: CI `spotlessCheck detekt assembleDebug testDebugUnitTest lint`; thử trên APK: bấm Chia sẻ, chọn Zalo.

## Rủi ro
- Văn bản dài khi nhóm đông: chỉ 10 khoản, thành viên thường < 30 nên chấp nhận được.
- Chuỗi tiếng Việt cứng trong resource: đúng cách làm của app, sau này dịch được.
