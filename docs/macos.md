# Bản macOS

Chạy trên macOS 12 trở lên, máy Apple Silicon và Intel. Game giống bản J2ME và iOS.

## Cài

1. Mở file `.dmg`, kéo **NgocRongOffline** vào **Applications**.
2. App chưa ký bằng tài khoản Apple Developer nên lần đầu macOS sẽ chặn. Mở app một lần, rồi vào **System Settings → Privacy & Security**, kéo xuống và bấm **Open Anyway**. Hoặc chạy lệnh:

```sh
xattr -dr com.apple.quarantine /Applications/NgocRongOffline.app
```

## Điều khiển

| Phím | Việc |
|---|---|
| Chuột | Như chạm trên điện thoại |
| W A S D hoặc mũi tên | Đi, bay (giữ phím); trong menu, hội thoại, hành trang thì chọn mục, đổi thẻ |
| Shift + W A S D | Lướt nhanh một đoạn, không xuyên tường |
| Space hoặc Enter | Đánh, nói chuyện với NPC, đồng ý |
| Tab | Đổi mục tiêu (ngoài map: nút trái) |
| 1–9 | Ô kỹ năng |
| R | Ăn đậu |
| B | Mở hành trang |
| J, K, L | Qua map trái, giữa, phải |
| T | Tàn sát mọi quái trong map |
| Q | Tự đánh |
| E | Auto hồi sinh |
| N | Auto nhặt |
| I | Focus boss |
| V | Bay tới boss (theo luật của menu Boss) |
| F | Bông tai |
| C | Capsule |
| G | Giao dịch với người đang chọn |
| M | Menu mod |
| H | Xem bảng phím tắt |
| 0 | Mở khung chat |
| F1, F2/Esc | Nút trái, nút phải; Esc còn huỷ ô nhập chữ |
| ⌃⌘F | Toàn màn hình |
| ⌘R | Lưu và vẽ lại theo cỡ cửa sổ |

Đang ở ô gõ chữ (chat, tên nhân vật, ô tìm) thì các phím là chữ bình thường; ô tìm đang chọn thì đổi mục bằng mũi tên, đồng ý bằng Enter. Trong hành trang, chọn một món rồi bấm trái / phải để sang ngăn 1, 2, 3.

Bộ gõ tiếng Việt như Unikey, EVKey, OpenKey đổi phím trước khi tới game: nếu W A S D không ăn thì chuyển bộ gõ sang tiếng Anh trong lúc chơi.

Game chọn độ nét một lần lúc mở. Đổi cỡ cửa sổ thì hình được phóng theo; bấm ⌘R để vẽ lại cho nét (game lưu rồi về màn hình đầu).

Cửa sổ bị thu nhỏ hoặc bị che kín thì game tự lưu và tạm dừng, như khi app điện thoại xuống nền. Đang chơi mạng LAN thì game vẫn chạy tiếp để các máy khác không mất kết nối.

## Chơi mạng LAN

Các máy phải chung Wi-Fi hoặc mạng dây và dùng cùng phiên bản game. macOS, iOS, Android và J2ME dùng chung một giao thức.

1. Máy chủ: ở màn hình đầu bấm **Máy chủ → Máy chủ: Tắt** để bật, rồi mở **Thông tin máy chủ** xem IP.
2. Máy khách: **Máy chủ → Nhập IP**, gõ IP đó và bấm **Kết nối**.
3. Máy chủ vào game trước, máy khách vào sau.

Lần đầu macOS (từ bản 15) hỏi quyền **Mạng cục bộ**: bấm cho phép rồi kết nối lại. Lỡ từ chối thì bật lại ở **System Settings → Privacy & Security → Local Network**. Nếu đang bật tường lửa của macOS, cho phép NgocRongOffline nhận kết nối đến. Game dùng cổng TCP 22122 và UDP 22123.

## Save

Nằm trong `~/Library/Application Support/NgocRongOffline/save`, mở nhanh bằng menu **Game → Mở thư mục save**. File `.rms` cùng định dạng với bản iOS. Thoát app trước khi chép file vào.

## Build

Cần máy Mac có Xcode Command Line Tools, JDK 17 trở lên, Maven (lần đầu) và Python 3 + Pillow. Tải `.jar` và `.apk` ở trang Releases rồi chạy:

```sh
scripts/build_macos.sh --jar <NgocRongOffline.jar> --apk <APK của game>   # -> build/NgocRongOffline-macOS.dmg
```

Hoặc để GitHub build: tab Actions, chạy workflow "Build J2ME JAR + iOS IPA + macOS app", tải `NgocRongOffline-macOS`.

## Cách hoạt động

Dùng chung phần web với bản iOS (xem [ios/README.md](../ios/README.md)): jar J2ME được TeaVM chuyển thành `game.js`, chạy trong một WKWebView. Phần riêng của macOS:

| File | Nội dung |
|---|---|
| `macos/shell/main.m` | App bọc ngoài: cửa sổ, menu, đọc file game, ghi save |
| `ios/shell/net.c` | Socket cho mạng LAN, dùng chung với bản iOS |
| `macos/web/desktop.js` | Đổi cỡ cửa sổ, bàn phím, chạy tiếp khi bị che lúc chơi LAN, lưu trước khi thoát; nạp thêm vào trang web của bản iOS |
| `macos/tool/pack_app.py` | Dựng `.app`: `Info.plist`, icon, trang web |
| `scripts/build_macos.sh` | Chạy tất cả các bước, ký ad-hoc và tạo `.dmg` |
