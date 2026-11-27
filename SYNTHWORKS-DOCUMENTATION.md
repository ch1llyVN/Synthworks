# Synthworks Wiki (Tiếng Việt)

Wiki này tài liệu hóa các tính năng hiện có trong Synthworks v1.0.9. Có hai mục riêng cho người chơi và quản trị viên/lập trình viên. Bản tiếng Anh: [SYNTHWORKS-WIKI-EN.md](./SYNTHWORKS-WIKI-EN.md).

## Hướng dẫn người chơi

### Menu và công thức

- Quản trị viên có thể mở menu Synthworks cho bạn bằng lệnh `/sw open <player>`.
- **Recipe Book** liệt kê công thức theo danh mục. Công thức yêu cầu blueprint vẫn hiển thị nhưng không thể sử dụng khi chưa mở khóa.
- **Blueprint Storage** hiển thị các công thức bạn đã mở khóa.
- Chọn một công thức để mở màn hình chế tạo. Đặt nguyên liệu vào các ô được chỉ định rồi chọn chế tạo thủ công hoặc Quick Craft.
- Sau khi mở khóa blueprint, cần chế tạo thủ công thành công một lần trước khi dùng Quick Craft. Nguyên liệu sẽ bị tiêu thụ và bạn nhận kết quả đã cấu hình.
- Plugin kiểm tra đúng ID Synthworks của nguyên liệu custom để tránh thay bằng vật phẩm tương tự nhưng khác ID.

### Blueprint

Nhấp chuột phải vào blueprint Synthworks để mở khóa công thức ghi trên blueprint. Blueprint chỉ bị tiêu thụ khi mở khóa thành công; dùng blueprint của công thức đã mở khóa sẽ không tiêu thụ. Quản trị viên cũng có thể cấp hoặc thu hồi mở khóa trực tiếp.

### Trọng lượng vật phẩm

Trọng lượng đã cấu hình hiển thị ở cuối tooltip. Plugin tính tổng đồ trong túi, giáp và tay phụ. Action bar chỉ hiện khi tổng cân nặng vượt ngưỡng quá tải trong config (mặc định 100 kg). Mỗi kg vượt ngưỡng làm giảm tốc chạy và sức bật nhảy theo tỉ lệ cấu hình (mặc định 1%/kg). Vật phẩm có khối lượng riêng sẽ dùng giá trị kg đã cấu hình cho mỗi món.

### Loot chest (looter)

Quản trị viên đặt block looter trong thế giới. Nhấp chuột phải vào looter đã đăng ký để tìm kiếm các ô. Ô trống hiển thị bằng kính đen, ô đang tìm chuyển vàng, vật phẩm tìm thấy chuyển xanh lá. Chờ tìm xong rồi lấy vật phẩm. Người chơi cũng có thể để lại đồ trong looter. Vật phẩm được làm mới theo thời gian restock của profile. Thời gian tìm phụ thuộc cân nặng; item không có weight dùng 1 giây mặc định.

## Hướng dẫn quản trị viên và lập trình viên

### Yêu cầu và cài đặt

- Сервер Minecraft dùng API tương thích Paper/Purpur 1.21.11.
- Cần Java 21 trở lên và Gradle 8.10+ để build từ source.
- Build bằng `gradle build`; file đầu ra là `build/libs/Synthworks-1.0.9.jar`.
- Cài JAR vào `plugins/`, khởi động server, sau đó chỉnh `plugins/Synthworks/config.yml`.
- Lệnh quản trị cần quyền `synthworks.admin` (mặc định: OP). Tính năng người chơi dùng `synthworks.use` (mặc định: true). Plugin vẫn nhận các quyền cũ `synthesis.admin` và `synthesis.use`.

### Lệnh

| Lệnh | Quyền | Chức năng |
| --- | --- | --- |
| `/sw help` | Mọi người | Hiện trợ giúp lệnh |
| `/sw open <player>` | Admin | Mở menu cho người chơi đang online |
| `/sw editor` | Admin | Mở trình chỉnh sửa item/recipe |
| `/sw give item <player> <id> [amount]` | Admin | Cấp custom item đã cấu hình |
| `/sw give crafter <player>` | Admin | Cấp Synthworks Crafter |
| `/sw give blueprint <player> <recipe_id>` | Admin | Cấp blueprint cho recipe |
| `/sw blueprint add <player> [recipe_id]` | Admin | Mở khóa một recipe hoặc tất cả recipe hiện có cho người đang online |
| `/sw blueprint revoke <player> [recipe_id]` | Admin | Thu hồi một hoặc tất cả quyền mở khóa recipe hiện có |
| `/sw looter` | Admin, trong game | Mở trình quản lý profile looter |
| `/sw resource list` | Admin | Liệt kê texture và model đã tìm thấy |
| `/sw resource reload` | Admin | Tạo lại và gửi resource pack |
| `/sw reload` | Admin | Nạp lại config và dữ liệu Synthworks |
| `/sw info` | Admin | Hiện phiên bản và số lượng dữ liệu đã nạp |

`/synthworks` là tên lệnh đầy đủ; `/sw` là alias. Người chơi được chỉnh blueprint phải đang online. Bỏ `recipe_id` sẽ áp dụng cho mọi recipe đang được nạp.

### Trình chỉnh sửa item

Mở `/sw editor`, chọn **Create custom item** hoặc **Manage items**, rồi đặt item mẫu vào ô giữa. Editor hỗ trợ:

- Tùy chọn đặt block, chế tạo vanilla, glint, không thể phá, độ bền, thuộc tính, cân nặng, tên, lore và kích thước stack tối đa.
- **Equipment texture** ở slot 4 với template có thể mặc: elytra, mũ, áo, quần hoặc giày. Nhập tên PNG và loại trong chat, ví dụ `crusaderwing.png elytra`. Loại phải khớp slot trang bị của template. PNG được đọc từ `plugins/Synthworks/resource/equipments/` (có quét thư mục con); từ chối nếu có nhiều file trùng tên.
- **Item model/texture** ở slot 5. Chọn PNG từ `resource/textures/` hoặc JSON model từ `resource/models/`.
- Equipment model được gán riêng cho định nghĩa item Synthworks đó, không thay texture của mọi item vanilla cùng chất liệu.

PNG equipment phải theo UV layout equipment-layer của Minecraft. Elytra dùng layer wings; quần dùng humanoid leggings; mũ, áo và giày dùng humanoid. Texture được đưa vào resource pack khi lưu định nghĩa item hoặc reload pack.

YAML custom item nằm trong `plugins/Synthworks/custom_items/<folder>/<id>.yml`. Các trường gồm `material`, `name`, `lore`, `custom-model-data`, `amount`, `max-stack-size`, `unbreakable`, `glint`, `block-placement`, `vanilla-crafting`, `durability`, `attributes`, `weight`, `resource-model` và `equipment-model`. Ví dụ:

```yaml
material: IRON_CHESTPLATE
name: "&bCustom Vest"
weight: 8.5
equipment-model: "chestplate:vest_layer.png"
```

PNG equipment được chọn phải nằm dưới `resource/equipments`. Equipment model và texture được xuất dưới namespace `synthworks` của plugin.

### Recipe editor và dữ liệu

Tạo/chỉnh recipe trong editor, chọn item kết quả, danh mục, nguyên liệu và yêu cầu blueprint. Recipe YAML nằm trong `plugins/Synthworks/recipes/`. Recipe tham chiếu ID Synthworks cho kết quả custom và xác thực nguyên liệu custom bằng persistent item ID. Người chơi cần chế tạo thủ công thành công một lần sau khi mở khóa blueprint thì mới dùng được Quick Craft.

### Crafter

Cấp Crafter bằng `/sw give crafter <player>`. Đặt block và tương tác để dùng giao diện chế tạo Synthworks. Chất liệu block Crafter và particle được điều khiển trong `settings.crafter`. Particle xuất hiện quanh Crafter đang ở chunk đã load khi có người chơi trong phạm vi cấu hình. Block đã đặt vẫn dùng hình vanilla; model block custom cần cơ chế custom block riêng.

### Trình chỉnh profile looter

Mở `/sw looter` trong game. Menu tổng quan cho phép tạo và chuyển trang profile. Với một profile: chuột trái để sửa, chuột phải để lấy item looter, shift + chuột phải để xóa. Tooltip hiển thị các thao tác này.

Menu sửa profile cấu hình tên hiển thị, số ô có item tối đa, mức giảm tỉ lệ cho các ô tiếp theo, chất liệu/model block, số phút restock và danh sách loot. Mỗi profile được lưu thành file YAML riêng trong `plugins/Synthworks/looters/`, tên file dựa trên tên hiển thị; ID ổn định trong file giữ liên kết với các block đã đặt. Lần đầu nạp, dữ liệu `looters.yml` cũ được chuyển đổi và lưu bản cũ thành `looters.yml.migrated`. Trong loot editor, shift-click item trong túi để thêm, click entry để sửa tỉ lệ, shift-click entry để xóa. Thời gian search cấu hình bằng ms cho mỗi 0,1 kg; item chưa cấu hình cân nặng mặc định 1 giây. Scheduler Bukkit làm tròn thời gian lên đơn vị tick 50 ms. Slot được chọn ngẫu nhiên. Ô có item đầu tiên có tỉ lệ 100%; mỗi ô sau giảm số điểm phần trăm đã cấu hình, tối thiểu 0. Trạng thái vị trí/loot được lưu riêng trong `looter_states.yml` để giữ dữ liệu qua restart.

Looter gần người chơi hiển thị particle viền hình lập phương (mặc định vàng) trong phạm vi 5 block. Chỉ OP thấy timer restock nổi. Đổi màu particle trong menu looter bằng mã hex như `#FFAA00`.

### Resource pack và asset

Synthworks tạo `plugins/Synthworks/resource-pack.zip` và host qua HTTP port cấu hình. Đặt `resource-pack.server-ip` thành địa chỉ người chơi truy cập được và mở TCP port qua firewall. `resource-pack.enforcement` nhận `REQUIRED`, `OPTIONAL` hoặc `NONE`.

| Thư mục nguồn | Nội dung |
| --- | --- |
| `resource/textures/` | Item PNG textures; subdirectories become texture paths |
| `resource/textures/models/` | PNG textures referenced by model JSON |
| `resource/models/` | Item model JSON files |
| `resource/equipments/` | Armor/elytra equipment-layer PNGs |

PNG item và JSON model có thể chọn ở slot 5. PNG equipment-layer chọn ở slot 4 khi template phù hợp. `/sw resource reload` tạo lại ZIP và gửi resource pack cho người đang online. `/sw resource list` liệt kê texture item và model thường.

### Cấu hình

Các khóa chính trong `config.yml`:

| Đường dẫn | Chức năng |
| --- | --- |
| `settings.crafter.material` | Placed Crafter block material |
| `settings.crafter.custom-model-data` | Optional custom model data for the Crafter item |
| `settings.crafter.particle`, `particle-interval-ticks`, `particle-count`, `particle-player-range`, `particle-location`, `particle-delta`, `particle-speed` | Crafter particle effect |
| `settings.blueprint.custom-model-data` | Optional blueprint item model data |
| `settings.items.block-placement-default` | Default for newly created items |
| `settings.items.vanilla-crafting-default` | Default for newly created items |
| `settings.weight.overload-threshold-kg` | Ngưỡng kg trước khi người chơi bị quá tải |
| `settings.weight.speed-and-jump-reduction-percent-per-kg` | Phần trăm giảm tốc chạy và nhảy theo mỗi kg vượt ngưỡng |
| `settings.looter.max-populated-slots` | Default maximum occupied looter slots |
| `settings.looter.slot-chance-decrease` | Default percentage-point reduction per later occupied slot |
| `settings.looter.particle-interval-ticks` | Looter particle refresh interval |
| `settings.looter.particle-color` | Looter cube outline hex color |
| `settings.looter.search-milliseconds-per-0.1kg` | Thời gian search thêm theo ms cho mỗi 0,1 kg item |
| `settings.integrations.executable-items.enabled` | Enable ExecutableItems compatibility import |
| `settings.integrations.executable-items.mode` | Compatibility handling mode |
| `resource-pack.server-ip` | Public hostname/IP serving generated pack |
| `resource-pack.web-server-port` | HTTP port for generated pack |
| `resource-pack.enforcement` | `REQUIRED`, `OPTIONAL`, or `NONE` |

## Bảo trì wiki

Mỗi lần thay đổi tính năng, cập nhật phần người chơi/admin tương ứng, bảng lệnh, cấu hình, ví dụ và phiên bản/build trong wiki tiếng Việt và tiếng Anh. Hướng dẫn người chơi không đưa thao tác chỉ dành cho admin; quyền và quy trình quản trị ghi ở mục admin/dev.
