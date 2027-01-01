# Bản Windows

Chạy trên Windows 10/11 64-bit. Một file `NgocRongOffline-Windows.exe`, không phải cài Java hay giả lập. Game giống bản J2ME, đồ hoạ HD.

## Cài

1. Mở `NgocRongOffline-Windows.exe`. App chưa mua chứng chỉ ký nên Windows có thể hiện bảng xanh "Windows protected your PC": bấm **More info → Run anyway**.
2. Bộ cài chép game vào `%LOCALAPPDATA%\Programs\DragonBallOffline`, tạo lối tắt **Ngọc Rồng Offline** ở màn hình chính và menu Start. Không hỏi quyền quản trị.
3. Cập nhật: tải bản mới, đóng game, cài đè. Save giữ nguyên.

Tên người dùng Windows có dấu thì bộ cài chuyển sang `C:\Games\DragonBallOffline`, vì Java không mở được file trong thư mục có dấu.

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
| 0 hoặc Ctrl+T | Mở khung chat |
| F1, F2/Esc | Nút trái, nút phải |
| F11 | Toàn màn hình |

Đang ở ô gõ chữ (chat, tên nhân vật, ô tìm) thì các phím là chữ bình thường; ô tìm đang chọn thì đổi mục bằng mũi tên, đồng ý bằng Enter. Trong hành trang, chọn một món rồi bấm trái / phải để sang ngăn 1, 2, 3.

Bộ gõ tiếng Việt như Unikey, EVKey, OpenKey đổi phím trước khi tới game: nếu W A S D không ăn thì chuyển bộ gõ sang tiếng Anh trong lúc chơi.

Ô nhập chữ là ô gõ của Windows, hiện trên nền game: gõ tiếng Việt có dấu bằng bộ gõ quen dùng, Ctrl+C/Ctrl+V hoặc chuột phải để chép, dán. Enter là xong, Esc là huỷ.

## Chơi mạng LAN

Cùng cách với các bản khác, xem [docs/macos.md](macos.md#chơi-mạng-lan). Lần đầu mở máy chủ, Windows hỏi tường lửa: cho phép ở mạng **Private**. Game dùng cổng TCP 22122 và UDP 22123.

## Save

Nằm ở `%APPDATA%\DragonBallOffline`, mở nhanh bằng menu **Trò chơi → Mở thư mục lưu nhân vật**. Gỡ cài đặt không xoá save. Chuyển save từ máy khác: dùng Copy mã / Dán mã trong **Đổi tài khoản**.

## Build

Chạy trên Linux (hoặc WSL), cần JDK 17 trở lên, NSIS, Python 3 + Pillow, git, curl:

```sh
scripts/build_windows.sh --jar <NgocRongOffline.jar> --apk <APK của game>   # -> build/NgocRongOffline-Windows.exe
```

JAR đã có ảnh HD (bản `_HD`) thì không cần `--apk`. Hoặc để GitHub build: tab Actions, chạy workflow "Build J2ME JAR + iOS IPA + macOS app + Windows installer", tải `NgocRongOffline-Windows`.

## Cách hoạt động

JAR J2ME chạy trên phần giả lập của [FreeJ2ME-Plus](https://github.com/TASEmulators/freej2me-plus) 1.53, trong cửa sổ riêng, kèm Java (Temurin JRE 17).

| File | Nội dung |
|---|---|
| `windows/src/NgocRong.java` | Cửa sổ: vẽ, chuột, phím, ô nhập chữ, toàn màn hình, lưu trước khi thoát |
| `windows/src/javax/microedition/io/Connector.java` | Socket cho mạng LAN (FreeJ2ME-Plus không có) |
| `windows/tool/prepare.py` | Lấy Java, giả lập, ảnh HD; sửa chỗ giả lập lưu cấu hình; tạo icon |
| `windows/setup/launcher.nsi`, `setup.nsi` | File mở game và bộ cài |
| `scripts/build_windows.sh` | Chạy tất cả các bước |

FreeJ2ME-Plus dùng giấy phép GPL-3. Bộ cài kèm file giấy phép; mã nguồn đúng bản đang dùng ghi trong `scripts/build_windows.sh`.
