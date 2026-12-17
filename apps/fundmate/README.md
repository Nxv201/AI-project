# FundMate

App Android quản lý tài chính cá nhân và quỹ nhóm (ví dụ quỹ CLB cầu lông). Được làm bằng bộ Droid-Team, xem [docs/HOW-TO-USE.md](../../docs/HOW-TO-USE.md).

- Spec: [docs/SPEC.md](docs/SPEC.md) · Kiến trúc: [docs/architecture.md](docs/architecture.md) · Kế hoạch: [docs/plans/](docs/plans/)
- Stack: Kotlin, Compose + Material 3, MVVM/UDF, Hilt, Room (local-first), Navigation type-safe.
- Trạng thái: lát cắt 1 (sổ cá nhân) xong; lát 2 đến 4 (nhóm, quỹ, số dư thành viên) chưa làm.

```bash
cd apps/fundmate
./gradlew assembleDebug testDebugUnitTest lint detekt spotlessCheck
```
Cần JDK 17+ và Android SDK có `platforms;android-37.2` (Android Studio tự cài khi mở project).
