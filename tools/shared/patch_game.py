"""Nối mã dùng chung (shared_src/mod) vào smali của game. Chạy lại nhiều lần vẫn an toàn.

  python -I patch_game.py <thư mục smali_c21> <refs.txt>

1. Mở quyền public cho đúng những thành viên mà mã dùng chung chạm tới (refs.txt do SharedTool refs tạo ra).
2. Gắn các điểm móc gọi mod.GameMod / mod.BuyDlg.
"""
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
root, refs = sys.argv[1], sys.argv[2]
files = {}
changed = set()
crlf = set()


def load(cls):
    if cls not in files:
        with open(os.path.join(root, cls + ".smali"), encoding="utf-8", newline="") as f:
            text = f.read()
        if "\r\n" in text:
            crlf.add(cls)
        files[cls] = text.replace("\r\n", "\n")
    return files[cls]


def store(cls, text):
    if files[cls] != text:
        files[cls] = text
        changed.add(cls)


def public(line):
    """'.field private static x:I' -> '.field public static x:I'"""
    head, rest = line.split(" ", 1)
    words = rest.split(" ")
    i = 0
    while i < len(words) and re.fullmatch(r"[a-z-]+", words[i]) and not re.search(r"[:(]", words[i]):
        i += 1
    flags = [w for w in words[:i] if w not in ("private", "protected", "public")]
    return " ".join([head, "public"] + flags + words[i:])


def open_members():
    n = 0
    for row in open(refs, encoding="utf-8").read().split("\n"):
        if not row:
            continue
        p = row.split(" ")
        text = load(p[1])
        if p[0] == "C":
            line = text[: text.index("\n")]
        else:
            key = p[2] + (":" if p[0] == "F" else "") + p[3]
            kind = r"\.field" if p[0] == "F" else r"\.method"
            m = re.search(r"^" + kind + r" (?:[a-z-]+ )*" + re.escape(key) + r"(?= =|$)", text, re.M)
            if not m:
                raise SystemExit("Không thấy " + row)
            line = m.group(0)
        new = public(line)
        if new != line:
            n += 1
            text = text.replace(line, new, 1) if p[0] == "C" else re.sub(r"^" + re.escape(line) + r"(?= =|$)", lambda _: new, text, count=1, flags=re.M)
            store(p[1], text)
    print("mở quyền:", n)


def method(cls, sig):
    """(dau, cuoi) cua than ham co chu ky sig."""
    text = load(cls)
    m = re.search(r"^\.method (?:[a-z-]+ )*" + re.escape(sig) + r"$", text, re.M)
    if not m:
        raise SystemExit("Không thấy hàm " + cls + "." + sig)
    return m.end() + 1, text.index(".end method", m.end())


def entry(cls, sig, code, mark):
    """Chen code ngay dau than ham."""
    a, b = method(cls, sig)
    text = load(cls)
    if mark in text[a:b]:
        return
    at = text.index("\n", text.index(".registers", a)) + 1
    store(cls, text[:at] + "\n" + code.strip("\n") + "\n" + text[at:])
    print("móc:", cls, sig)


def swap(cls, sig, old, new, count=1):
    """Thay câu lệnh trong một hàm (sig = None: cả file)."""
    text = load(cls)
    a, b = method(cls, sig) if sig else (0, len(text))
    body = text[a:b]
    if new.strip() in body:
        return
    if body.count(old) != count:
        raise SystemExit("%s.%s: cần %d chỗ \"%s\", thấy %d" % (cls, sig, count, old, body.count(old)))
    store(cls, text[:a] + body.replace(old, new) + text[b:])
    print("móc:", cls, sig or old)


def hooks():
    # TNSM: hệ số riêng cho người chơi và đệ
    swap("x/x6uu", None, "invoke-static {v0, v9, v10}, Lx/xc40;->xvkd(Lx/x7cd;J)J", "invoke-static {v0, v9, v10}, Lmod/GameMod;->exp(Lx/x7cd;J)J")
    swap("x/xg8h", None, "invoke-static {v0, v3, v4}, Lx/xc40;->xvkd(Lx/x7cd;J)J", "invoke-static {v0, v3, v4}, Lmod/GameMod;->petExp(Lx/x7cd;J)J")
    # Đệ tử tiêu hết tiềm năng
    line = "    invoke-static {p0, p1, p2}, Lx/xg8h;->x3u4(Lx/x7cd;J)V\n"
    swap("x/xg8h", "x3u4(Lx/x7cd;J)Z", line, line + "\n    invoke-static {p0, p1, p2}, Lmod/GameMod;->spend(Lx/x7cd;J)Z\n\n    move-result v0\n\n    return v0\n")
    # Nhiệm vụ 14, 15: tự đánh hoặc đệ đánh đều tính, không cần bang
    swap("x/xeor", "x3u4(Lx/x9io;ZI)V", "    :goto_22\n", "    :goto_22\n    goto :goto_1e\n\n")
    # Rơi đồ nhiều lần
    swap("x/x6uu", None, "invoke-static/range {v3 .. v8}, Lx/x6uu;->x3u4(Lx/x9io;Lx/x7cd;ZZJ)[I", "invoke-static/range {v3 .. v8}, Lmod/GameMod;->drops(Lx/x9io;Lx/x7cd;ZZJ)[I")
    swap("x/x6uu", None, "invoke-static/range {v0 .. v5}, Lx/x6uu;->x3u4(Lx/x9io;Lx/x7cd;ZZJ)[I", "invoke-static/range {v0 .. v5}, Lmod/GameMod;->drops(Lx/x9io;Lx/x7cd;ZZJ)[I")
    # Tỉ lệ đập đồ, pha lê hóa
    entry("x/xv9c", "x3u4(D)Z", "    invoke-static {p0, p1}, Lmod/GameMod;->luck(D)D\n\n    move-result-wide p0\n", "GameMod;->luck")
    # Đồ đã bỏ yêu cầu sức mạnh
    entry("x/x6gh", "x3u4(JLx/xe73;)J", "    invoke-static {p2}, Lmod/GameMod;->freed(Lx/xe73;)Z\n\n    move-result v0\n\n    if-eqz v0, :cond_free\n\n    const-wide/16 p0, 0x0\n\n    return-wide p0\n\n    :cond_free\n", "GameMod;->freed")
    entry("x/x6gh", "xyhq(Lx/xe73;)Z", "    invoke-static {p0}, Lmod/GameMod;->freed(Lx/xe73;)Z\n\n    move-result v0\n\n    if-eqz v0, :cond_free\n\n    const/4 v0, 0x0\n\n    return v0\n\n    :cond_free\n", "GameMod;->freed")
    # Mua nhiều ở cửa hàng (hai hàm menu còn lại đều gọi hàm này)
    entry("x/xvdb", "x3u4(Lx/xfi1;)V", "    invoke-static {p1}, Lmod/BuyDlg;->menu(Lx/xfi1;)V\n", "BuyDlg;->menu")
    # Dòng "Menu cheat" ở đầu tab Chức năng: thêm dòng, rồi bắt lúc bấm
    line = "    invoke-static {v0}, Lx/x2r0;->x3u4([Ljava/lang/String;)[Ljava/lang/String;\n\n    move-result-object v0\n"
    swap("x/xukx", "xpwz()V", line, line + "\n    invoke-static {v0}, Lmod/GameMod;->functionTab([Ljava/lang/String;)[Ljava/lang/String;\n\n    move-result-object v0\n")
    line = "    invoke-static {v0}, Lx/x2r0;->xvkd(Ljava/lang/String;)Z\n"
    swap("x/x9jw", "x1k0()V", line, "    invoke-static {v0}, Lmod/GameMod;->pickFunction(Ljava/lang/String;)Z\n\n    move-result v1\n\n    if-eqz v1, :cond_cheat\n\n    return-void\n\n    :cond_cheat\n" + line)
    # Việc làm mỗi nhịp
    line = "    invoke-static {}, Lx/xg8h;->xyhq()V\n"
    swap("x/x4jp", None, line, "    invoke-static {}, Lmod/GameMod;->tick()V\n\n" + line)
    # Thông báo hiện trên menu admin khi menu đang mở
    entry("x/xab6", "x3u4(Ljava/lang/String;)V", "    invoke-static {p0}, Lmod/GameMod;->toast(Ljava/lang/String;)Z\n\n    move-result v0\n\n    if-eqz v0, :cond_toast\n\n    return-void\n\n    :cond_toast\n", "GameMod;->toast")


open_members()
hooks()
for cls in sorted(changed):
    with open(os.path.join(root, cls + ".smali"), "w", encoding="utf-8", newline="") as f:
        f.write(files[cls].replace("\n", "\r\n") if cls in crlf else files[cls])
print("file sửa:", len(changed))
