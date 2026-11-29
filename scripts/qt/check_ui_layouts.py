#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 GooseStation contributors
# SPDX-License-Identifier: GPL-3.0

"""Fails when two items of a Qt Designer form or grid layout claim the same cell.

Qt places the first and leaves the second unplaced at its parent's top-left corner, drawn over whatever is there, and
only warns at run time ("Cell (0, 0) already occupied"), so a renumbering mistake in a `.ui` file goes unseen until
someone opens the page.

    check_ui_layouts.py [folder or .ui file ...]   (default: src)
"""

import pathlib
import sys
import xml.etree.ElementTree as ET

GRID_LAYOUTS = ("QFormLayout", "QGridLayout")


def _name(item: ET.Element) -> str:
    child = item.find("widget")
    if child is None:
        child = item.find("layout")
    if child is None:
        child = item.find("spacer")
    return child.get("name", "?") if child is not None else "?"


def clashes(text: str) -> list[tuple[str, int, int, str, str]]:
    """(layout, row, column, first, second) for every cell claimed twice, in the file's order."""
    found = []
    for layout in ET.fromstring(text).iter("layout"):
        if layout.get("class") not in GRID_LAYOUTS:
            continue
        form = layout.get("class") == "QFormLayout"
        owners: dict[tuple[int, int], str] = {}
        for item in layout.findall("item"):
            if item.get("row") is None:
                continue
            row, column = int(item.get("row")), int(item.get("column", "0"))
            rowspan, colspan = int(item.get("rowspan", "1")), int(item.get("colspan", "1"))
            name = _name(item)
            columns = range(0, 2) if form and colspan > 1 else range(column, column + colspan)
            for r in range(row, row + rowspan):
                for c in columns:
                    if (r, c) in owners:
                        found.append((layout.get("name", "?"), r, c, owners[(r, c)], name))
                    else:
                        owners[(r, c)] = name
    return found


def main(arguments: list[str]) -> int:
    paths = []
    for argument in arguments or ["src"]:
        path = pathlib.Path(argument)
        paths += sorted(path.rglob("*.ui")) if path.is_dir() else [path]
    failed = False
    for path in paths:
        for layout, row, column, first, second in clashes(path.read_text(encoding="utf-8")):
            print(f"{path}: layout {layout}: row {row}, column {column} holds both {first} and {second}")
            failed = True
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
