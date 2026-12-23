# FundMate

App Android quản lý tài chính cá nhân và quỹ nhóm (ví dụ quỹ CLB cầu lông). Được làm bằng bộ Droid-Team, xem [docs/HOW-TO-USE.md](../../docs/HOW-TO-USE.md).

- Spec: [docs/SPEC.md](docs/SPEC.md) · Kiến trúc: [docs/architecture.md](docs/architecture.md) · Kế hoạch: [docs/plans/](docs/plans/)
- Stack: Kotlin, Compose + Material 3, MVVM/UDF, Hilt, Room (local-first), Navigation type-safe.
- Trạng thái: sổ cá nhân và quỹ nhóm (tạo nhóm, đóng quỹ cho nhiều người một lần, chi nhóm chia đều, sửa khoản đã ghi, đổi thành viên, số dư từng người và số đó từ đâu ra, trả lại tiền, thu khác, xử lý số dư của người đã nghỉ, xoá nhóm, liên kết sổ cá nhân với ví tự chọn) đã có. Chưa có: đồng bộ nhiều máy.

```bash
cd apps/fundmate
./gradlew assembleDebug testDebugUnitTest lint detekt spotlessCheck
```
Chạy thử (cài APK hoặc Android Studio): xem mục 10 của [docs/HOW-TO-USE.md](../../docs/HOW-TO-USE.md).

Cần JDK 17+ và Android SDK có `platforms;android-37.2` (Android Studio tự cài khi mở project).
