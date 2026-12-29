#!/usr/bin/env python3
"""Apply PolyStudio branding to the pinned upstream mobile start page."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1])
mobile = root / "src/start_page/mobile.rs"
icons = root / "src/icons.rs"

mobile_source = mobile.read_text(encoding="utf-8")
old_label = 'RichText::new("rustudio")'
count = mobile_source.count(old_label)
if count == 2:
    mobile_source = mobile_source.replace(old_label, 'RichText::new("PolyStudio")')
elif count != 0:
    raise SystemExit(f"Expected 2 mobile brand labels, found {count}; refusing partial patch.")
mobile.write_text(mobile_source, encoding="utf-8")

icon_source = icons.read_text(encoding="utf-8")
helper = """fn paint_polystudio_mark(p: &Painter, r: Rect) {
    let radius = ((r.width() * 0.22).round() as u8).clamp(4, 14);
    p.rect_filled(
        r,
        egui::CornerRadius::same(radius),
        egui::Color32::from_rgb(54, 91, 255),
    );
    p.text(
        r.center() - egui::vec2(0.5, 0.0),
        egui::Align2::CENTER_CENTER,
        "P",
        egui::FontId::proportional(r.width() * 0.70),
        egui::Color32::WHITE,
    );
    p.circle_filled(
        r.right_bottom() - egui::vec2(r.width() * 0.13, r.height() * 0.13),
        (r.width() * 0.095).max(2.0),
        egui::Color32::from_rgb(182, 243, 107),
    );
}

"""
if "fn paint_polystudio_mark(" not in icon_source:
    marker = "pub fn paint_menu_logo("
    if icon_source.count(marker) != 1:
        raise SystemExit("Could not locate unique menu-logo insertion point.")
    icon_source = icon_source.replace(marker, helper + marker, 1)

menu_pattern = r"pub fn paint_menu_logo\(p: &Painter, badge: Rect\) \{.*?\n\}"
menu_replacement = """pub fn paint_menu_logo(p: &Painter, badge: Rect) {
    paint_polystudio_mark(p, badge.shrink(1.5));
}"""
icon_source, menu_count = re.subn(menu_pattern, menu_replacement, icon_source, count=1, flags=re.S)
if menu_count != 1:
    raise SystemExit("Could not safely replace menu logo renderer.")

logo_pattern = r"pub fn paint_logo\(p: &Painter, r: Rect\) \{.*?\n\}"
logo_replacement = """pub fn paint_logo(p: &Painter, r: Rect) {
    paint_polystudio_mark(p, r);
}"""
icon_source, logo_count = re.subn(logo_pattern, logo_replacement, icon_source, count=1, flags=re.S)
if logo_count != 1:
    raise SystemExit("Could not safely replace start-page logo renderer.")

icons.write_text(icon_source, encoding="utf-8")
print("PolyStudio mobile wordmark and vector logo applied.")
