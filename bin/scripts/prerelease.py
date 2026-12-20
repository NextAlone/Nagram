import argparse
import json
from pathlib import Path
from typing import Any


ZERO_SHA = "0" * 40


def flatten_releases(payload: Any) -> list[dict[str, Any]]:
    if not isinstance(payload, list):
        raise ValueError("Expected releases JSON to be a list or list of pages")
    if payload and all(isinstance(item, list) for item in payload):
        releases: list[dict[str, Any]] = []
        for page in payload:
            releases.extend(item for item in page if isinstance(item, dict))
        return releases
    return [item for item in payload if isinstance(item, dict)]


def select_stale_prerelease_tags(
    payload: Any,
    keep: int = 3,
    protect: str | None = None,
) -> list[str]:
    if keep < 0:
        raise ValueError("keep must be non-negative")

    prereleases = [
        release
        for release in flatten_releases(payload)
        if release.get("prerelease") is True
        and not release.get("draft")
        and release.get("tag_name")
    ]

    protected = [release for release in prereleases if release["tag_name"] == protect]
    others = [release for release in prereleases if release["tag_name"] != protect]

    others.sort(
        key=lambda release: (
            release.get("published_at") or release.get("created_at") or "",
            int(release.get("id") or 0),
        ),
        reverse=True,
    )

    keep_others = max(0, keep - len(protected))
    return [str(release["tag_name"]) for release in others[keep_others:]]


def load_commits(commits_file: Path | None) -> list[dict[str, Any]]:
    if commits_file is None or not commits_file.is_file():
        return []
    raw = commits_file.read_text(encoding="utf-8").strip()
    if not raw:
        return []
    data = json.loads(raw)
    if not isinstance(data, list):
        return []
    return [item for item in data if isinstance(item, dict)]


def first_non_empty_line(text: str) -> str:
    for line in text.splitlines():
        stripped = line.strip()
        if stripped:
            return stripped
    return ""


def render_notes(
    *,
    version: str,
    build: str,
    sha: str,
    repo: str,
    before: str = "",
    server_url: str = "https://github.com",
    commits: list[dict[str, Any]] | None = None,
) -> str:
    base_url = server_url.rstrip("/")
    short_sha = sha[:7]
    commit_url = f"{base_url}/{repo}/commit/{sha}"

    lines = [
        f"Automated pre-release from `dev` ([`{short_sha}`]({commit_url})).",
        "",
        f"- **Version:** `{version} ({build})`",
        f"- **Commit:** [`{short_sha}`]({commit_url})",
    ]

    commit_lines: list[str] = []
    for commit in commits or []:
        commit_id = str(commit.get("id") or "").strip()
        if not commit_id:
            continue
        message = first_non_empty_line(str(commit.get("message") or ""))
        short_id = commit_id[:7]
        url = str(commit.get("url") or f"{base_url}/{repo}/commit/{commit_id}")
        if message:
            commit_lines.append(f"- [`{short_id}`]({url}) {message}")
        else:
            commit_lines.append(f"- [`{short_id}`]({url})")

    if commit_lines:
        lines.extend(["", "## 本次提交 / Commits", "", *commit_lines])

    if before and before != ZERO_SHA and before != sha:
        compare_url = f"{base_url}/{repo}/compare/{before[:7]}...{short_sha}"
        lines.extend(["", f"Compare: {compare_url}"])

    return "\n".join(lines) + "\n"


def _cmd_render_notes(args: argparse.Namespace) -> None:
    commits = load_commits(Path(args.commits_file) if args.commits_file else None)
    notes = render_notes(
        version=args.version,
        build=args.build,
        sha=args.sha,
        before=args.before,
        repo=args.repo,
        server_url=args.server_url,
        commits=commits,
    )
    if args.output:
        Path(args.output).write_text(notes, encoding="utf-8")
    else:
        print(notes, end="")


def _cmd_stale_tags(args: argparse.Namespace) -> None:
    payload = json.loads(Path(args.releases_file).read_text(encoding="utf-8"))
    stale = select_stale_prerelease_tags(payload, keep=args.keep, protect=args.protect)
    for tag in stale:
        print(tag)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Helpers for dev pre-release automation.")
    subparsers = parser.add_subparsers(dest="command", required=True)

    render_parser = subparsers.add_parser("render-notes", help="Render pre-release notes.")
    render_parser.add_argument("--version", required=True)
    render_parser.add_argument("--build", required=True)
    render_parser.add_argument("--sha", required=True)
    render_parser.add_argument("--before", default="")
    render_parser.add_argument("--repo", required=True)
    render_parser.add_argument("--server-url", default="https://github.com")
    render_parser.add_argument("--commits-file")
    render_parser.add_argument("--output")
    render_parser.set_defaults(func=_cmd_render_notes)

    stale_parser = subparsers.add_parser(
        "stale-tags", help="List pre-release tags exceeding retention count."
    )
    stale_parser.add_argument("--releases-file", required=True)
    stale_parser.add_argument("--keep", type=int, default=3)
    stale_parser.add_argument("--protect")
    stale_parser.set_defaults(func=_cmd_stale_tags)

    return parser


def main() -> None:
    parser = build_parser()
    args = parser.parse_args()
    args.func(args)


if __name__ == "__main__":
    main()
