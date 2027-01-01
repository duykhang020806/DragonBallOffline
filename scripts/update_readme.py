#!/usr/bin/env python3
"""Viết lại bảng tải trong README.md theo các bản phát hành trên GitHub.

Chỉ đụng phần giữa hai dòng <!-- bang-tai:dau --> và <!-- bang-tai:cuoi -->, cùng ngày ở câu "Bảng này cập nhật ngày".
Chạy thử tại chỗ: python3 scripts/update_readme.py
"""
import datetime
import json
import os
import re
import sys
import urllib.request

REPO = os.environ.get("RELEASES_REPO") or "duykhang020806/DragonBallOffline"
BEGIN, END = "<!-- bang-tai:dau -->", "<!-- bang-tai:cuoi -->"
ROWS = [  # đuôi file, tên dòng
    (".apk", "**Android**"),
    (".exe", "**Windows 10/11**"),
    (".ipa", "**iPhone, iPad** (IPA)"),
    (".dmg", "**MacBook, iMac**"),
    (".jar", "**Giả lập Java** (JAR)"),
]
HD_FROM = 100 * 1024 * 1024  # bản có ảnh HD luôn trên 100 MB, bản Pixel dưới 90 MB


def releases():
    req = urllib.request.Request("https://api.github.com/repos/%s/releases?per_page=30" % REPO,
                                 headers={"Accept": "application/vnd.github+json", "User-Agent": "update-readme"})
    if os.environ.get("GH_TOKEN"):
        req.add_header("Authorization", "Bearer " + os.environ["GH_TOKEN"])
    with urllib.request.urlopen(req, timeout=30) as r:
        return [x for x in json.load(r) if not x["draft"]]


def files(release, ext):
    return [a for a in release["assets"] if a["name"].lower().endswith(ext)]


def label(asset, ext):
    """APK và DMG chỉ có một loại; còn lại chia HD / Pixel theo tên, tên không ghi thì theo dung lượng."""
    if ext in (".apk", ".dmg"):
        return ext[1:].upper()
    name = asset["name"].lower()
    if "pixel" in name:
        return "Pixel"
    return "HD" if "hd" in name or asset["size"] >= HD_FROM else "Pixel"


def cell(release, ext):
    links = sorted((label(a, ext), a) for a in files(release, ext)) if release else []
    return "<br>".join("[%s](%s) (%d&nbsp;MB)" % (kind, a["browser_download_url"], round(a["size"] / 1048576)) for kind, a in links)


def table(stable, beta):
    num = lambda r: r["tag_name"].lstrip("v")
    head = ["Máy của bạn", "Bản chính thức **%s**" % num(stable)] + (["Bản thử **%s**" % num(beta)] if beta else [])
    out = ["| " + " | ".join(head) + " |", "|" + "---|" * len(head)]
    for ext, name in ROWS:
        a, b = cell(stable, ext), cell(beta, ext)
        if not a and not b:
            continue
        out.append("| " + " | ".join([name, a or "Chưa có, dùng bản thử"] + ([b or "Chưa có"] if beta else [])) + " |")
    return "\n".join(out)


def day(release):
    """Ngày phát hành theo giờ Việt Nam."""
    t = datetime.datetime.strptime(release["published_at"], "%Y-%m-%dT%H:%M:%SZ") + datetime.timedelta(hours=7)
    return t.strftime("%d/%m/%Y")


def main():
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "README.md")
    with open(path, encoding="utf-8", newline="") as f:
        old = f.read()
    if old.count(BEGIN) != 1 or old.count(END) != 1 or old.index(BEGIN) > old.index(END):
        print("README không có dấu %s ... %s, bỏ qua" % (BEGIN, END))
        return
    found = sorted((r for r in releases() if r["assets"]), key=lambda r: r["published_at"], reverse=True)
    stable = next((r for r in found if not r["prerelease"]), None)
    if not stable:
        sys.exit("Chưa có bản chính thức nào")
    beta = found[0] if found[0]["prerelease"] else None  # bản thử cũ hơn bản chính thức thì thôi
    eol = "\r\n" if "\r\n" in old else "\n"
    a, b = old.index(BEGIN) + len(BEGIN), old.index(END)
    new = old[:a] + eol + table(stable, beta).replace("\n", eol) + eol + old[b:]
    new = re.sub(r"(Bảng này cập nhật ngày )\d\d/\d\d/\d{4}", lambda m: m.group(1) + day(beta or stable), new)
    if new == old:
        print("Bảng tải đã đúng, không đổi gì")
        return
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(new)
    print("Đã sửa bảng tải: %s%s" % (stable["tag_name"], " và " + beta["tag_name"] if beta else ""))


if __name__ == "__main__":
    main()
