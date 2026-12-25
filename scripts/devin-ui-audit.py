#!/usr/bin/env python3
"""
Static UI, Animation, Visibility & Stuck-State Auditor for Zenith Launcher.

Scans Compose UI files under app/src/main/java/com/zenith/launcher/ui/ and MainActivity.kt
to flag areas for Devin (or a human reviewer) to inspect:
  1. Abrupt show/hide (raw `if (...)` wrapping overlay/card/dialog UI without AnimatedVisibility/Crossfade)
  2. Non-reactive/static `.clickable(` controls (missing reactiveGlassTouch / springPressScale)
  3. Stuck/non-disappearing risks (AnimatedVisibility missing `exit =`, Dialog missing `onDismissRequest`)
  4. List animation & key gaps (`items(` missing `key =` or `animateItem`)
  5. Hardcoded `Color(0x...)` outside theme/token files (theme parity risks)
  6. Unused `produceState` imports, `TODO`/`FIXME`, or empty callback stubs

Outputs:
  - build/devin-audit/static-ui-audit.md
  - build/devin-audit/static-ui-audit.json
"""

from __future__ import annotations

import json
import os
import re
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UI_DIR = ROOT / "app/src/main/java/com/zenith/launcher/ui"
MAIN_ACTIVITY = ROOT / "app/src/main/java/com/zenith/launcher/MainActivity.kt"
OUT_DIR = ROOT / "build/devin-audit"

THEME_COLOR_EXEMPT = {
    "ZenithTokens.kt",
    "Theme.kt",
    "WeatherBackdrop.kt",
    "BirthdayComponents.kt",
    "ChargingStandbyScreen.kt",
}

UI_CONTAINERS_RE = re.compile(
    r"\b(LiquidGlassDialog|LiquidGlassSurface|ModalBottomSheet|AlertDialog|Dialog|Surface|Card|ElevatedCard)\s*\("
)
IF_RE = re.compile(r"^\s*if\s*\((.+)\)\s*\{\s*$")
ANIM_WRAPPER_RE = re.compile(r"\b(AnimatedVisibility|AnimatedContent|Crossfade|animateColorAsState|animateFloatAsState|animateDpAsState|animateContentSize)\b")
CLICKABLE_RE = re.compile(r"\.(clickable|combinedClickable)\s*(\(|\{)")
FEEDBACK_RE = re.compile(r"\b(reactiveGlassTouch|springPressScale|indication\s*=\s*ripple|IconButton|TextButton|Button|Surface\s*\()\b")
COLOR_HEX_RE = re.compile(r"Color\(0x[0-9A-Fa-f]{6,8}\)")
ITEMS_RE = re.compile(r"\bitems\s*\(")
ANIM_VIS_RE = re.compile(r"\bAnimatedVisibility\s*\(")
EXIT_RE = re.compile(r"\bexit\s*=")
DISMISS_RE = re.compile(r"\bonDismissRequest\s*=")
DIALOG_RE = re.compile(r"\b(LiquidGlassDialog|ModalBottomSheet|AlertDialog|Dialog)\s*\(")
TODO_RE = re.compile(r"\b(TODO|FIXME|HACK|XXX)\b")
EMPTY_CLICK_RE = re.compile(r"onClick\s*=\s*\{\s*\}")
PRODUCE_STATE_IMPORT_RE = re.compile(r"^import\s+androidx\.compose\.runtime\.produceState\s*$")
PRODUCE_STATE_USE_RE = re.compile(r"\bproduceState\s*(<|\()")
LAUNCHED_LOOP_RE = re.compile(r"\bwhile\s*\(\s*true\s*\)")
SMALL_SIZE_RE = re.compile(r"\.size\(\s*([1-9]|[12][0-9]|3[0-5])(?:\.0)?\.dp\s*\)")


def scan_file(path: Path) -> list[dict]:
    rel = str(path.relative_to(ROOT))
    name = path.name
    text = path.read_text(encoding="utf-8", errors="replace")
    lines = text.splitlines()
    findings: list[dict] = []

    def add(category: str, severity: str, line_no: int, message: str, snippet: str = "") -> None:
        findings.append({
            "file": rel,
            "line": line_no,
            "category": category,
            "severity": severity,
            "message": message,
            "snippet": snippet.strip()[:140],
        })

    # Unused produceState import check
    has_import = any(PRODUCE_STATE_IMPORT_RE.match(l) for l in lines)
    if has_import and not PRODUCE_STATE_USE_RE.search(text):
        add("code_hygiene", "low", 1, "Unused `produceState` import left after migration.", "import androidx.compose.runtime.produceState")

    for i, line in enumerate(lines):
        lineno = i + 1
        window_prev = "\n".join(lines[max(0, i - 6):i + 1])
        window_next = "\n".join(lines[i:min(len(lines), i + 14)])
        window_around = "\n".join(lines[max(0, i - 6):min(len(lines), i + 6)])

        # 1. Abrupt show/hide around major surfaces/dialogs/overlays
        m_if = IF_RE.match(line)
        if m_if and UI_CONTAINERS_RE.search("\n".join(lines[i + 1:min(len(lines), i + 6)])):
            cond = m_if.group(1)
            if not ANIM_WRAPPER_RE.search(window_prev) and not re.search(r"\b(else|when)\b", line):
                # Skip simple boolean styling branches (e.g. inside modifier expressions)
                if not cond.strip().startswith(("dark", "isDark", "liquidGlass")):
                    add(
                        "abrupt_visibility",
                        "medium",
                        lineno,
                        f"Conditional UI block `if ({cond.strip()[:60]})` mounts/unmounts a container without `AnimatedVisibility`/`Crossfade` — may pop in/out abruptly.",
                        line,
                    )

        # 2. AnimatedVisibility without explicit exit transition
        if ANIM_VIS_RE.search(line) and not EXIT_RE.search(window_next):
            add(
                "exit_transition",
                "low",
                lineno,
                "`AnimatedVisibility` does not specify an explicit `exit =` transition (uses default fade+shrink, verify disappearance feels right).",
                line,
            )

        # 3. Dialogs / sheets missing onDismissRequest
        if DIALOG_RE.search(line) and not re.search(r"^\s*fun\s+", line) and not re.search(r"^\s*import\s+", line):
            if not DISMISS_RE.search(window_next) and "Dialog(" in line and "LiquidGlassDialogButton" not in line:
                add(
                    "stuck_overlay_risk",
                    "high",
                    lineno,
                    "Dialog/Sheet call has no `onDismissRequest` in the next 14 lines — risk of stuck overlay that user cannot dismiss.",
                    line,
                )

        # 4. Non-reactive clickable controls (no press/glow feedback nearby)
        if CLICKABLE_RE.search(line) and not FEEDBACK_RE.search(window_around):
            # Ignore `indication = null` only when no reactiveGlassTouch/springPressScale exists
            add(
                "static_interaction",
                "low",
                lineno,
                "`.clickable` / `.combinedClickable` has no nearby `reactiveGlassTouch`, `springPressScale`, or button feedback.",
                line,
            )

        # 5. Small touch targets on clickable modifiers
        if CLICKABLE_RE.search(line):
            m_sz = SMALL_SIZE_RE.search("\n".join(lines[max(0, i - 5):i + 2]))
            if m_sz:
                add(
                    "small_touch_target",
                    "medium",
                    lineno,
                    f"Clickable control may have a small touch target (`{m_sz.group(1)}dp`, recommended >= 40–48dp).",
                    line,
                )

        # 6. Lazy lists missing key or animateItem
        if ITEMS_RE.search(line) and not re.search(r"\b(fun|val|var)\b", line) and "Lazy" in "\n".join(lines[max(0, i - 12):i + 1]):
            block = "\n".join(lines[i:min(len(lines), i + 10)])
            if "key =" not in block and "key=" not in block:
                add(
                    "list_animation",
                    "low",
                    lineno,
                    "`items(...)` inside Lazy list appears to omit `key =` — reordering/removal animations and state stability may suffer.",
                    line,
                )

        # 7. Hardcoded colors outside exempt theme/weather files
        if name not in THEME_COLOR_EXEMPT and COLOR_HEX_RE.search(line):
            add(
                "hardcoded_color",
                "low",
                lineno,
                "Hardcoded `Color(0x...)` outside theme/token files — verify Light/Dark/AMOLED/Material You parity.",
                line,
            )

        # 8. Infinite coroutine loops (verify lifecycle cancellation & non-static updates)
        if LAUNCHED_LOOP_RE.search(line) and "LaunchedEffect" in "\n".join(lines[max(0, i - 6):i + 1]):
            add(
                "background_loop",
                "info",
                lineno,
                "`while (true)` loop inside `LaunchedEffect` — verify it pauses when off-screen/backgrounded and mutates visible state cleanly.",
                line,
            )

        # 9. TODO/FIXME & empty click stubs (ignore disabled buttons & indication=null click swallowers)
        if TODO_RE.search(line):
            add("missing_feature", "medium", lineno, "TODO/FIXME marker found.", line)
        if EMPTY_CLICK_RE.search(line) and "enabled = false" not in window_prev and "indication = null" not in window_prev:
            add("missing_feature", "high", lineno, "Empty `onClick = {}` stub found — button may be inert.", line)

    return findings


def main() -> None:
    files = sorted(UI_DIR.rglob("*.kt"))
    if MAIN_ACTIVITY.exists():
        files.append(MAIN_ACTIVITY)

    all_findings: list[dict] = []
    for f in files:
        all_findings.extend(scan_file(f))

    by_cat: dict[str, list[dict]] = defaultdict(list)
    by_sev: dict[str, int] = defaultdict(int)
    for item in all_findings:
        by_cat[item["category"]].append(item)
        by_sev[item["severity"]] += 1

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / "static-ui-audit.json").write_text(
        json.dumps({"files_scanned": len(files), "summary": dict(by_sev), "findings": all_findings}, indent=2),
        encoding="utf-8",
    )

    category_titles = {
        "stuck_overlay_risk": "Stuck / Non-Disappearing Overlay Risks",
        "missing_feature": "Missing Features / Inert Stubs",
        "abrupt_visibility": "Abrupt Mount/Unmount (Missing Enter/Exit Animations)",
        "small_touch_target": "Small Clickable Touch Targets (< 36dp)",
        "static_interaction": "Potentially Static Clickable Controls",
        "exit_transition": "AnimatedVisibility Without Explicit `exit =`",
        "list_animation": "Lazy Lists Missing Stable `key =`",
        "hardcoded_color": "Hardcoded Colors (Theme Parity Check)",
        "background_loop": "Active Coroutine Loops (Battery/Lifecycle Check)",
        "code_hygiene": "Code Hygiene",
    }

    md = [
        "# Zenith Launcher — Static UI, Animation & Visibility Audit",
        "",
        f"- **Files scanned:** {len(files)}",
        f"- **Total findings:** {len(all_findings)} "
        f"(high: {by_sev.get('high', 0)}, medium: {by_sev.get('medium', 0)}, "
        f"low: {by_sev.get('low', 0)}, info: {by_sev.get('info', 0)})",
        "",
        "> Note: Heuristic scan — treat findings as prioritized leads for visual/runtime verification in `DevinAnimationAndStateAuditTest` and screenshots.",
        "",
        "## Summary by Category",
        "",
        "| Category | Count |",
        "| --- | ---: |",
    ]
    for cat, title in category_titles.items():
        if by_cat.get(cat):
            md.append(f"| {title} | {len(by_cat[cat])} |")

    for cat, title in category_titles.items():
        items = by_cat.get(cat)
        if not items:
            continue
        md.append("")
        md.append(f"## {title} ({len(items)})")
        md.append("")
        limit = 35
        for item in items[:limit]:
            md.append(f"- **[{item['severity'].upper()}]** `{item['file']}:{item['line']}` — {item['message']}")
            if item["snippet"]:
                md.append(f"  - `{item['snippet']}`")
        if len(items) > limit:
            md.append(f"- _…and {len(items) - limit} more in `static-ui-audit.json`._")

    (OUT_DIR / "static-ui-audit.md").write_text("\n".join(md) + "\n", encoding="utf-8")
    print(f"STATIC UI AUDIT COMPLETE: {len(files)} files scanned, {len(all_findings)} findings -> build/devin-audit/static-ui-audit.md")


if __name__ == "__main__":
    main()
