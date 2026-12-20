import json
import tempfile
import unittest
from pathlib import Path

from prerelease import load_commits, render_notes, select_stale_prerelease_tags


def _release(
    release_id: int,
    tag_name: str,
    *,
    prerelease: bool = True,
    draft: bool = False,
    published_at: str | None = None,
    created_at: str | None = None,
) -> dict:
    return {
        "id": release_id,
        "tag_name": tag_name,
        "prerelease": prerelease,
        "draft": draft,
        "published_at": published_at,
        "created_at": created_at,
    }


class PrereleaseRetentionTest(unittest.TestCase):
    def test_keeps_latest_three_and_ignores_stable_and_draft(self):
        releases = [
            _release(10, "1261", prerelease=False, published_at="2026-12-20T00:00:00Z"),
            _release(11, "dev-1267-aaa", published_at="2026-12-19T00:00:00Z"),
            _release(12, "dev-1267-bbb", published_at="2026-12-18T00:00:00Z"),
            _release(13, "dev-1267-ccc", published_at="2026-12-17T00:00:00Z"),
            _release(14, "dev-1267-ddd", published_at="2026-12-16T00:00:00Z"),
            _release(15, "dev-1267-eee", published_at="2026-12-15T00:00:00Z"),
            _release(16, "dev-1267-draft", draft=True, published_at="2026-12-14T00:00:00Z"),
        ]

        stale = select_stale_prerelease_tags(releases, keep=3)

        self.assertEqual(["dev-1267-ddd", "dev-1267-eee"], stale)

    def test_handles_slurped_paginated_json(self):
        pages = [
            [
                _release(1, "dev-1", published_at="2026-12-10T00:00:00Z"),
                _release(2, "dev-2", published_at="2026-12-11T00:00:00Z"),
            ],
            [
                _release(3, "dev-3", published_at="2026-12-12T00:00:00Z"),
                _release(4, "dev-4", published_at="2026-12-13T00:00:00Z"),
            ],
        ]

        self.assertEqual(["dev-1"], select_stale_prerelease_tags(pages, keep=3))

    def test_protects_current_tag_even_when_older(self):
        releases = [
            _release(1, "dev-old", published_at="2026-12-01T00:00:00Z"),
            _release(2, "dev-2", published_at="2026-12-02T00:00:00Z"),
            _release(3, "dev-3", published_at="2026-12-03T00:00:00Z"),
            _release(4, "dev-4", published_at="2026-12-04T00:00:00Z"),
        ]

        stale = select_stale_prerelease_tags(releases, keep=3, protect="dev-old")

        self.assertEqual(["dev-2"], stale)

    def test_returns_empty_when_within_keep_limit(self):
        releases = [
            _release(1, "dev-1", published_at="2026-12-01T00:00:00Z"),
            _release(2, "dev-2", published_at="2026-12-02T00:00:00Z"),
            _release(3, "dev-3", published_at="2026-12-03T00:00:00Z"),
        ]

        self.assertEqual([], select_stale_prerelease_tags(releases, keep=3))

    def test_uses_created_at_fallback_and_id_tiebreaker(self):
        releases = [
            _release(10, "dev-a", published_at=None, created_at="2026-12-01T00:00:00Z"),
            _release(20, "dev-b", published_at=None, created_at="2026-12-01T00:00:00Z"),
            _release(30, "dev-c", published_at="2026-12-02T00:00:00Z"),
            _release(40, "dev-d", published_at="2026-12-03T00:00:00Z"),
        ]

        self.assertEqual(["dev-a"], select_stale_prerelease_tags(releases, keep=3))


class PrereleaseNotesTest(unittest.TestCase):
    def test_renders_commits_first_line_and_compare_link(self):
        notes = render_notes(
            version="13.4.6",
            build="1267",
            sha="e848e781a772385cdfd63b3ae1f367c9de908fe0",
            before="ad2ce8f37183eeb7c1061d08c5c0b5cb4d7bbf40",
            repo="NextAlone/Nagram",
            commits=[
                {
                    "id": "e848e781a772385cdfd63b3ae1f367c9de908fe0",
                    "message": "feat: add toggle\n\nExtra details",
                    "url": "https://github.com/NextAlone/Nagram/commit/e848e781",
                },
                {
                    "id": "1234567890abcdef1234567890abcdef12345678",
                    "message": "fix: handle null",
                },
            ],
        )

        self.assertIn("- **Version:** `13.4.6 (1267)`", notes)
        self.assertIn("## 本次提交 / Commits", notes)
        self.assertIn("[`e848e78`](https://github.com/NextAlone/Nagram/commit/e848e781) feat: add toggle", notes)
        self.assertNotIn("Extra details", notes)
        self.assertIn(
            "[`1234567`](https://github.com/NextAlone/Nagram/commit/1234567890abcdef1234567890abcdef12345678) fix: handle null",
            notes,
        )
        self.assertIn(
            "Compare: https://github.com/NextAlone/Nagram/compare/ad2ce8f...e848e78",
            notes,
        )

    def test_omits_commits_and_compare_for_empty_or_zero_before(self):
        notes = render_notes(
            version="13.4.6",
            build="1267",
            sha="e848e781a772385cdfd63b3ae1f367c9de908fe0",
            before="0" * 40,
            repo="NextAlone/Nagram",
            commits=[],
        )

        self.assertNotIn("## 本次提交 / Commits", notes)
        self.assertNotIn("Compare:", notes)

    def test_load_commits_handles_missing_and_null(self):
        with tempfile.TemporaryDirectory() as tmp:
            missing = Path(tmp) / "missing.json"
            self.assertEqual([], load_commits(missing))

            null_file = Path(tmp) / "null.json"
            null_file.write_text("null", encoding="utf-8")
            self.assertEqual([], load_commits(null_file))

            valid_file = Path(tmp) / "commits.json"
            valid_file.write_text(json.dumps([{"id": "abc1234"}]), encoding="utf-8")
            self.assertEqual([{"id": "abc1234"}], load_commits(valid_file))


if __name__ == "__main__":
    unittest.main()
