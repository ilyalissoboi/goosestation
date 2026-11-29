# SPDX-FileCopyrightText: 2026 GooseStation contributors
# SPDX-License-Identifier: GPL-3.0

import pathlib
import unittest

from check_ui_layouts import clashes

REPO = pathlib.Path(__file__).resolve().parents[3]


def ui(layout: str) -> str:
    return f'<?xml version="1.0"?><ui version="4.0"><widget class="QWidget" name="w">{layout}</widget></ui>'


def item(row, column, name, rowspan=None, colspan=None):
    spans = (f' rowspan="{rowspan}"' if rowspan else "") + (f' colspan="{colspan}"' if colspan else "")
    return f'<item row="{row}" column="{column}"{spans}><widget class="QLabel" name="{name}"/></item>'


class ClashesTest(unittest.TestCase):
    def test_a_clean_form_has_none(self):
        text = ui('<layout class="QFormLayout" name="f">' + item(0, 0, "a") + item(0, 1, "b") + item(1, 0, "c") + "</layout>")
        self.assertEqual(clashes(text), [])

    def test_two_widgets_in_one_form_cell(self):
        text = ui('<layout class="QFormLayout" name="f">' + item(0, 0, "a") + item(0, 0, "b") + "</layout>")
        self.assertEqual(clashes(text), [("f", 0, 0, "a", "b")])

    def test_a_spanning_row_clashes_with_a_cell_in_it(self):
        text = ui('<layout class="QFormLayout" name="f">' + item(2, 0, "note", colspan=2) + item(2, 1, "b") + "</layout>")
        self.assertEqual(clashes(text), [("f", 2, 1, "note", "b")])

    def test_two_widgets_in_one_grid_cell(self):
        text = ui('<layout class="QGridLayout" name="g">' + item(1, 2, "a") + item(1, 2, "b") + "</layout>")
        self.assertEqual(clashes(text), [("g", 1, 2, "a", "b")])

    def test_grid_spans_are_followed(self):
        text = ui('<layout class="QGridLayout" name="g">' + item(0, 0, "a", rowspan=2) + item(1, 0, "b") + "</layout>")
        self.assertEqual(clashes(text), [("g", 1, 0, "a", "b")])

    def test_nested_layouts_count_on_their_own(self):
        inner = '<item row="0" column="0"><layout class="QGridLayout" name="inner">' + item(0, 0, "x") + "</layout></item>"
        text = ui('<layout class="QFormLayout" name="f">' + inner + item(1, 0, "y") + "</layout>")
        self.assertEqual(clashes(text), [])

    def test_box_layouts_are_ignored(self):
        text = ui('<layout class="QHBoxLayout" name="h"><item><widget class="QLabel" name="a"/></item>'
                  '<item><widget class="QLabel" name="b"/></item></layout>')
        self.assertEqual(clashes(text), [])

    def test_the_qt_frontends_layouts_have_none(self):
        found = {}
        for path in sorted((REPO / "src").rglob("*.ui")):
            result = clashes(path.read_text(encoding="utf-8"))
            if result:
                found[str(path.relative_to(REPO))] = result
        self.assertEqual(found, {})


if __name__ == "__main__":
    unittest.main()
