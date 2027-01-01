#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
从 KHwang9883/MobileModels 的小米国行机型汇总（xiaomi_cn.md）生成
app/src/main/assets/device_profiles.json（机型档案，供「机型伪装」功能动态加载）。

用法：
  python3 tools/gen_device_profiles.py [path/to/xiaomi_cn.md]
不给路径时自动下载：
  https://raw.githubusercontent.com/KHwang9883/MobileModels/master/brands/xiaomi_cn.md

说明：
  - 只写入「机型恒量」：型号代码 / 设备代号 / 产品名 / 品牌 / 名称；
    release / build id / incremental 等版本字段不落盘，运行时由当前系统动态引用。
  - board / platform 仅对已知（真机 build.prop 验证过）的代号填充，缺省则不覆盖。
  - 数据源：MobileModels（CC BY-NC-SA 4.0），本文件为其衍生数据，保留署名。
"""
import json
import re
import sys
import urllib.request
from pathlib import Path

SOURCE_URL = "https://raw.githubusercontent.com/KHwang9883/MobileModels/master/brands/xiaomi_cn.md"
ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app" / "src" / "main" / "assets" / "device_profiles.json"

# 真机 build.prop 已核对过的 SoC 平台代号（ro.product.board / ro.board.platform）
KNOWN_PLATFORM = {
    "dada": ("sun", "sun"),          # Xiaomi 15
    "xuanyuan": ("sun", "sun"),      # Xiaomi 15 Ultra
    "goya": ("goya", "mt6899"),      # Xiaomi 15T
    "klimt": ("klimt", "mt6991"),    # Xiaomi 15T Pro
    "pudding": ("canoe", "canoe"),   # Xiaomi 17
    "nezha": ("canoe", "canoe"),     # Xiaomi 17 Ultra
    "hongkong": ("art", "art"),      # Xiaomi 18 Pro
    "madrid": ("art", "art"),        # Xiaomi 18 Pro Max
}

# 不参与伪装的章节（平板 / 汽车 / 翻译机等非手机品类）
SKIP_SECTIONS = ("平板", "其他系列")


def brand_of(name: str) -> str:
    n = name.lower()
    if n.startswith("redmi") or n.startswith("红米"):
        return "Redmi"
    if n.startswith("poco"):
        return "POCO"
    return "Xiaomi"


def year_of(code: str):
    """从型号代码里粗略取上市年份（如 24129PN74C -> 2024，M261DB -> 2026），取不到返回 0"""
    m = re.match(r"^M?(\d{2})", code)
    if m:
        yy = int(m.group(1))
        if 10 <= yy <= 39:
            return 2000 + yy
    return 0


# 只保留最近两年（含当年）上市的机型
RECENT_SINCE = 2025


def is_new_scheme(code: str) -> bool:
    """新编号体系：M + 3 位数字 + 2~3 位字母（如 M154FF / M261DB），2025 起启用，年份不可从编号推断"""
    return bool(re.match(r"^M\d{3}[A-Z]{2,3}$", code))


def is_recent(code: str) -> bool:
    """最近两年上市的机型：新编号体系，或 4 位年份前缀 >= 2025"""
    if is_new_scheme(code):
        return True
    y = year_of(code)
    return bool(y and y >= RECENT_SINCE)


def sort_year(code: str) -> int:
    if is_new_scheme(code):
        return RECENT_SINCE + 1
    return year_of(code)


def slug(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", "", text.lower())


def parse(md: str):
    profiles = []
    seen = set()
    for sec in re.split(r"^## ", md, flags=re.M)[1:]:
        title, _, body = sec.partition("\n")
        if any(k in title for k in SKIP_SECTIONS):
            continue
        headers = list(re.finditer(r"^\*\*\[`[^`]+`\]\s*(.+?):\*\*\s*$", body, re.M))
        for i, m in enumerate(headers):
            head = m.group(1)
            block = body[m.end(): headers[i + 1].start() if i + 1 < len(headers) else len(body)]
            codenames = re.findall(r"\(`([A-Za-z0-9_]+)`\)", head)
            if not codenames:
                continue
            device = codenames[0]
            name = re.sub(r"\s*\(`[^`]+`\)", "", head).strip()
            models = re.findall(r"^`([^`]+)`:\s*(.+)$", block, re.M)
            for code, desc in models:
                code, desc = code.strip(), desc.strip()
                if not is_recent(code):
                    continue
                key = (code, device)
                if key in seen:
                    continue
                seen.add(key)
                brand = brand_of(name)
                item = {
                    "id": f"{slug(code)}_{slug(device)}",
                    "label": desc,
                    "marketname": name,
                    "brand": brand,
                    "manufacturer": "Xiaomi",
                    "model": code,
                    "device": device,
                    "product": device,
                }
                if device in KNOWN_PLATFORM:
                    item["board"], item["platform"] = KNOWN_PLATFORM[device]
                profiles.append((sort_year(code), item))
    # 新机型排前面；年份未知的排最后
    profiles.sort(key=lambda x: -x[0])
    return [p for _, p in profiles]


def main():
    if len(sys.argv) > 1:
        md = Path(sys.argv[1]).read_text(encoding="utf-8")
    else:
        with urllib.request.urlopen(SOURCE_URL, timeout=60) as resp:
            md = resp.read().decode("utf-8")

    profiles = parse(md)
    data = {
        "version": 1,
        "source": "KHwang9883/MobileModels brands/xiaomi_cn.md (CC BY-NC-SA 4.0)",
        "note": "只存机型恒量；release / build id / incremental 运行时动态引用当前系统并拼装 fingerprint",
        "profiles": profiles,
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"profiles: {len(profiles)} -> {OUT}")


if __name__ == "__main__":
    main()
