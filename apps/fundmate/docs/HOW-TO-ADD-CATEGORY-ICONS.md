# Thêm icon mới cho danh mục tự tạo

Hướng dẫn này chỉ cách thêm một icon vào bộ chọn icon của danh mục tự tạo (bản 1.4.0 trở đi). Hiện app có 108 icon
Material Icons **Rounded**, chia 9 nhóm. Thêm một icon chỉ cần sửa **2 tệp Kotlin**: không cần migration Room, không cần
đổi định dạng sao lưu.

## 1. App lưu icon thế nào (đọc trước khi sửa)

| Tệp | Vai trò |
|---|---|
| `app/src/main/java/com/nxv/fundmate/core/model/CategoryIcon.kt` | `enum class CategoryIcon`: danh sách icon. Mỗi mục có **tên** (ví dụ `BADMINTON`) và **nhóm** (`CategoryIconGroup.FUN`). Cũng chứa `enum class CategoryIconGroup` (các nhóm và thứ tự nhóm). |
| `app/src/main/java/com/nxv/fundmate/core/designsystem/CategoryIcons.kt` | `CategoryIcon.vector`: mỗi tên trỏ tới một hình vẽ, ví dụ `CategoryIcon.BADMINTON -> Icons.Rounded.SportsTennis`. |
| `app/src/main/java/com/nxv/fundmate/core/designsystem/CategoryVisual.kt` | `categoryVisual()`: nơi duy nhất quyết định icon và màu của danh mục. Sổ, Ngân sách, Thêm giao dịch, biểu đồ đều gọi hàm này, nên icon mới tự hiện ở mọi nơi. |
| `app/src/main/java/com/nxv/fundmate/feature/ledger/CategoryEditorDialog.kt` | Hộp thoại thêm/sửa danh mục và lưới chọn icon. Lưới tự lấy mọi mục của `CategoryIcon`, nhóm theo `group`, theo thứ tự trong enum. |

Điểm quan trọng: database (cột `categories.icon`) và tệp sao lưu (trường `icon`) chỉ lưu **tên** icon dạng chữ, ví dụ
`"BADMINTON"`. Khi đọc lại, `CategoryIcon.fromKey()` tìm mục cùng tên; không thấy thì danh mục hiện icon nhãn mặc định.

Vì vậy:

- **Thêm** mục mới: an toàn. Bản app cũ đọc phải tên lạ (ví dụ nhập bản sao lưu từ máy đã cập nhật) chỉ hiện icon nhãn,
  không lỗi.
- **Không bao giờ đổi tên hay xoá** một mục đã phát hành. Đổi `BADMINTON` thành `SHUTTLECOCK` thì mọi danh mục người dùng
  đã chọn cầu lông sẽ lặng lẽ quay về icon nhãn. Muốn đổi **hình** thì giữ tên, chỉ đổi dòng trong `CategoryIcons.kt`.
- Thứ tự trong enum chỉ quyết định thứ tự hiện trên lưới, không ảnh hưởng dữ liệu. Thêm vào giữa nhóm cũng được.

## 2. Tìm icon ở đâu

1. Mở [fonts.google.com/icons](https://fonts.google.com/icons).
2. Ở bộ lọc bên trái chọn **Material Icons** (không phải Material Symbols) và kiểu **Rounded**.
   Material Symbols là bộ mới hơn; nhiều icon ở đó **không có** trong thư viện app đang dùng.
3. Gõ từ khoá tiếng Anh (ví dụ `volleyball`, `wallet`, `gift`). Bấm vào icon để xem tên, ví dụ `sports_volleyball`.
4. Đổi tên sang Kotlin: bỏ dấu gạch dưới, viết hoa chữ đầu mỗi từ.
   `sports_volleyball` → `Icons.Rounded.SportsVolleyball`. Tên bắt đầu bằng số thì thêm `_`: `10k` → `Icons.Rounded._10k`.

### Kiểm tra icon có trong app không

App dùng thư viện `androidx.compose.material:material-icons-extended` (bản 1.7.8, thư viện này đã ngừng thêm icon mới).
Cách kiểm tra nhanh nhất:

- **Android Studio**: mở `CategoryIcons.kt`, gõ `Icons.Rounded.` rồi tên icon. Có gợi ý là có. Gạch đỏ là không có.
- Gạch ngang kèm cảnh báo "deprecated, use the AutoMirrored version": icon có bản tự lật cho ngôn ngữ viết từ phải sang
  trái. Dùng `Icons.AutoMirrored.Rounded.X` và import `androidx.compose.material.icons.automirrored.rounded.X`
  (app đang dùng cách này cho `Label`, `MenuBook`, `TrendingUp`, `DirectionsBike`).
- Không có Android Studio: cứ thêm rồi để CI biên dịch. Tên sai thì bước build báo `Unresolved reference`.

Icon chỉ có ở Material Symbols (không có trong thư viện) cần thêm tệp vector vào `res/drawable` và đổi cách
`CategoryIcon.vector` lấy hình. Việc này lớn hơn hướng dẫn này: nhờ Claude làm riêng.

## 3. Quy tắc khi thêm

- **Tên mục** trong `CategoryIcon`: tiếng Anh, CHỮ_HOA_GẠCH_DƯỚI, nói nghĩa của danh mục chứ không phải tên hình. Ví dụ
  `BADMINTON` (dù hình là `SportsTennis`), `INSURANCE` (hình `Shield`). Tên phải chưa có trong enum.
- **Không trùng hình**: mỗi hình (`Icons.Rounded.X`) chỉ dùng cho một mục.
- **Không trùng icon danh mục có sẵn**: Ăn uống, Đi lại, Mua sắm... đã dùng `Restaurant`, `DirectionsCar`, `ShoppingBag`,
  `ReceiptLong`, `SportsEsports`, `Favorite`, `Groups`, `Payments`, `CardGiftcard`, `MoreHoriz`, `Tune`. Không dùng lại
  các hình này để danh mục tự tạo không trông giống danh mục có sẵn.
- **Chỉ dùng kiểu Rounded**, không trộn `Filled`/`Outlined`, để giống phần còn lại của app.
- `LABEL` phải luôn đứng **đầu** enum: đó là icon mặc định.

Hai quy tắc "không trùng" có test tự kiểm tra (mục 5), nên lỡ trùng thì CI sẽ đỏ.

## 4. Ví dụ: thêm icon "Bóng chuyền" vào nhóm Giải trí và thể thao

**Bước 1. Tìm icon.** Trên fonts.google.com/icons (Material Icons, Rounded) tìm `volleyball` → `sports_volleyball` →
`Icons.Rounded.SportsVolleyball`. Kiểm tra: chưa mục nào dùng hình này, và nó không phải icon danh mục có sẵn.

**Bước 2. Thêm tên vào `CategoryIcon.kt`**, trong khối nhóm `FUN` (ví dụ ngay sau `SWIMMING`):

```kotlin
    SWIMMING(CategoryIconGroup.FUN),
    VOLLEYBALL(CategoryIconGroup.FUN),
```

**Bước 3. Thêm hình vào `CategoryIcons.kt`.** Thêm import (giữ thứ tự chữ cái, hoặc để `spotlessApply` sắp lại):

```kotlin
import androidx.compose.material.icons.rounded.SportsVolleyball
```

và một nhánh trong `when` (thiếu nhánh này thì Kotlin báo lỗi `'when' expression must be exhaustive`, nên không thể quên):

```kotlin
        CategoryIcon.SWIMMING -> Icons.Rounded.Pool
        CategoryIcon.VOLLEYBALL -> Icons.Rounded.SportsVolleyball
```

**Bước 4. Kiểm tra** (mục 5), rồi commit và mở PR. Không cần đổi Room, sao lưu hay chuỗi.

## 5. Chạy kiểm tra

Trong thư mục `apps/fundmate`:

```bash
./gradlew spotlessApply                                  # sắp import, định dạng code
./gradlew detekt
./gradlew testDebugUnitTest --tests '*CategoryVisualsTest' --tests '*CategoryEditorDialogTest'
```

`CategoryVisualsTest` kiểm tra:

- có ít nhất 100 icon;
- không hai mục nào trùng hình;
- không mục nào trùng icon danh mục có sẵn;
- `LABEL` là icon nhãn mặc định;
- mọi tên đọc lại được bằng `CategoryIcon.fromKey()`.

Thêm icon thì không cần sửa test. Nếu bạn **bỏ bớt** icon (chỉ được làm với icon chưa phát hành) làm tổng xuống dưới 100,
test sẽ đỏ; khi đó sửa con số trong test cho có chủ ý.

Không muốn chạy ở máy thì cứ đẩy lên: CI chạy đủ các bước trên. Chờ CI xanh rồi mới merge.

## 6. Xem trước

- **Android Studio**: mở `CategoryEditorDialog.kt`, chọn chế độ Split/Design để xem `CategoryEditorDialogPreview`
  (hộp thoại "Sửa danh mục" với lưới icon). Icon mới hiện ở cuối nhóm của nó.
- **Trên điện thoại**: cài APK debug từ lần chạy CI sau khi merge (trang Summary của workflow, mục Artifacts), vào Thêm
  giao dịch, bấm "+ Thêm danh mục" và cuộn lưới icon.

## 7. Thêm một nhóm mới (ít khi cần)

1. Thêm tên nhóm vào `enum class CategoryIconGroup` trong `CategoryIcon.kt`. Vị trí trong enum là thứ tự nhóm trên lưới.
   Nhóm chỉ dùng cho hiển thị, không được lưu, nên đổi tên hay sắp lại nhóm đều an toàn.
2. Thêm chuỗi tên nhóm vào `app/src/main/res/values/strings.xml`, ví dụ
   `<string name="category_icons_travel">Du lịch</string>`.
3. Thêm nhánh vào `CategoryIconGroup.labelRes` cuối tệp `CategoryEditorDialog.kt`:
   `CategoryIconGroup.TRAVEL -> R.string.category_icons_travel`.
4. Gán nhóm mới cho các icon trong `CategoryIcon.kt`. Chuyển một icon sang nhóm khác cũng an toàn, vì chỉ tên icon
   được lưu.

## Tóm tắt nhanh

1. Tìm icon ở fonts.google.com/icons, chọn Material Icons, kiểu Rounded, rồi đổi tên sang `Icons.Rounded.TenIcon`.
2. Thêm `TEN_MUC(CategoryIconGroup.NHOM)` vào `CategoryIcon.kt`.
3. Thêm import và nhánh `CategoryIcon.TEN_MUC -> Icons.Rounded.TenIcon` vào `CategoryIcons.kt`.
4. Chạy `spotlessApply`, `detekt` và `CategoryVisualsTest`, hoặc để CI chạy.
5. Không đổi tên, không xoá mục cũ.
