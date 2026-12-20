#!/usr/bin/env python3
# Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0
"""Review Google Santa Tracker Web without updating the Android project's import pin."""

import argparse
from collections import Counter, defaultdict
import json
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
LEGAL = ROOT / "santa-tracker/src/main/assets/legal"
TRACKER_LEGAL = ROOT / "tracker/src/main/assets/legal"
CHECKOUT = ROOT / "santa-tracker-web-reference"
URL = "https://github.com/google/santa-tracker-web.git"
BRANCH = "refs/remotes/origin/main"
NO_PUSH = "file:///dev/null/push-disabled"
PIN = (ROOT / "tools/web-revision.txt").read_text(encoding="ascii").strip()
LEGAL_PATH = re.compile(
    r"licen[cs]e|copying|copyright|notice|attribution|trademark|authors|credits?|"
    r"patents?|legal|(^|/)(ofl|readme|terms)([./]|$)", re.I)
LEGAL_TEXT = (r"copyright|SPDX-License|licenses?|attribution|trademark|rights reserved|"
              r"creativecommons|Apache-2\.0|CC BY|third.party|patents?")
TEXT_TYPES = ("html", "md", "txt", "js", "mjs", "css", "svg", "scss", "ts", "py",
              "json", "yaml", "yml", "xml", "sh", "cjs", "jsx", "tsx", "go", "java")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def git(repo, *args, online=False):
    # A partial clone may otherwise download blobs implicitly during an offline check.
    env = dict(os.environ, GIT_TERMINAL_PROMPT="0", GIT_NO_REPLACE_OBJECTS="1",
               GIT_ALLOW_PROTOCOL="https" if online else "",
               GIT_NO_LAZY_FETCH="0" if online else "1", GIT_OPTIONAL_LOCKS="0")
    for name in ("GIT_DIR", "GIT_WORK_TREE", "GIT_INDEX_FILE", "GIT_COMMON_DIR",
                 "GIT_OBJECT_DIRECTORY", "GIT_ALTERNATE_OBJECT_DIRECTORIES"):
        env.pop(name, None)
    cmd = ["git", "-c", "credential.helper=", "-c", "http.followRedirects=false",
           "-C", str(repo), *args]
    p = subprocess.run(cmd, env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if p.returncode:
        reason = p.stderr.decode(errors="replace").strip()
        raise ValueError(f"Git {args[0]} failed. {reason or 'Check history and local objects.'}")
    return p.stdout.decode("utf-8", errors="surrogateescape").rstrip("\n")


def validate_source(repo):
    """Importers may read a clean pinned checkout, never an archive or a floating ref."""
    require(re.fullmatch("[0-9a-f]{40}", PIN), "Invalid Web revision.")
    require(not repo.is_symlink() and (repo / ".git").exists(),
            "Missing Web checkout. Run python3 tools/web_reference.py check.")
    require(Path(git(repo, "rev-parse", "--show-toplevel")).resolve() == repo.resolve(),
            "The Web reference must be a separate Git checkout.")
    require(git(repo, "remote", "get-url", "--all", "origin") == URL,
            "Unexpected Web origin. Check the official HTTPS URL and Git URL rewrites.")
    require(git(repo, "rev-parse", "HEAD") == PIN, "Web checkout differs from the approved pin.")
    require(not git(repo, "status", "--porcelain=v1", "--untracked-files=all", "--ignored=matching"),
            "The Web checkout has local files or edits. Preserve them and use a clean checkout.")
    return repo.resolve()


def reference(offline):
    if not CHECKOUT.exists():
        require(not offline, "No local Web checkout. An online check is needed once.")
        require(not CHECKOUT.is_symlink(), "Refusing to clone into a symlink.")
        require(git(ROOT, "ls-remote", "--get-url", URL) == URL, "Unexpected Web URL rewrite.")
        git(ROOT, "clone", "--no-checkout", "--no-tags", "--single-branch", "--branch", "main",
            "--filter=blob:none", "--config", "remote.origin.pushurl=" + NO_PUSH,
            "--config", "core.autocrlf=false", URL, str(CHECKOUT), online=True)
        require(git(CHECKOUT, "remote", "get-url", "--all", "origin") == URL,
                "Unexpected Web URL rewrite.")
        git(CHECKOUT, "checkout", "--detach", PIN, online=True)

    repo = validate_source(CHECKOUT)
    require(git(repo, "remote", "get-url", "--push", "--all", "origin") == NO_PUSH,
            "The dedicated Web checkout must have pushes disabled.")
    require(git(repo, "rev-parse", "--abbrev-ref", "HEAD") == "HEAD",
            "The managed Web checkout must be detached at the approved revision.")
    require(git(repo, "rev-parse", "--is-shallow-repository") == "false",
            "Shallow history cannot establish a complete comparison.")
    cached = git(repo, "rev-parse", "--verify", BRANCH)
    tip = cached
    if not offline:
        refs = git(repo, "ls-remote", "--symref", "origin", "HEAD", "refs/heads/main", online=True)
        lines = {name: rev for rev, name in (line.split("\t") for line in refs.splitlines())}
        tip = lines.get("refs/heads/main", "")
        require(re.fullmatch("[0-9a-f]{40}", tip) and "ref: refs/heads/main\tHEAD" in refs
                and lines.get("HEAD") == tip, "Google's default branch changed. Review it manually.")
        if tip != cached:
            # Fetch the exact object without applying the remote's default force refspec.
            git(repo, "fetch", "--no-tags", "--no-write-fetch-head", "--no-recurse-submodules",
                "--filter=blob:none", "--refmap=", "origin", tip, online=True)
            git(repo, "merge-base", "--is-ancestor", cached, tip)
    git(repo, "merge-base", "--is-ancestor", PIN, tip)
    report = compare(repo, PIN, tip, online=not offline)
    if tip != cached:
        git(repo, "update-ref", BRANCH, tip, cached)
    report["source"] = "cached, not checked online" if offline else "live origin/main"
    return report


def village_web_manifests():
    # The collection artwork comes entirely from Android, including its license.
    return sorted(file for file in LEGAL.glob("*-sources.json") if file.name != "collection-sources.json")


def inventory():
    inputs = defaultdict(list)
    scenes = set()
    cards = set()
    files = village_web_manifests()
    # tracker-art.json is Android-only.
    for name in ("tracker-route.json", "tracker-map.json", "tracker-postcards.json"):
        files.extend(TRACKER_LEGAL.glob(name))
    for file in files:
        data = json.loads(file.read_text(encoding="utf-8"))
        require(data.get("web", data.get("rev")) == PIN, f"Unexpected pin in {file.name}")
        owner = file.stem.removesuffix("-sources")
        for path in data.get("sha256") or data["sourceSHA256"]:
            inputs[path].append(owner)
            if path.startswith("static/scenes/"):
                scenes.add(path.split("/")[2])
            if path.startswith("static/img/card/"):
                cards.add(Path(path).stem)
    require(inputs, "No recorded Web inputs.")
    return inputs, scenes, cards


def tags(path, scenes, cards):
    found = []
    scene = re.match(r"static/scenes/([^/]+)/", path)
    if scene:
        name = scene[1]
        found.append("scene:" + name)
        if name in scenes:
            found.append("implemented or shared scene")
        elif name in cards:
            found.append("preview scene")
    if path.startswith(("static/src/", "static/third_party/", "static/entrypoint.")):
        found.append("shared code")
    if path.startswith(("_messages", "en_src_messages")) or "/i18n/" in path:
        found.append("translations")
    if "/img/" in path or "/images/" in path or re.search(r"\.(png|jpe?g|gif|webp|svg|avif|glb|gltf|ttf|woff2?)$", path, re.I):
        found.append("graphics")
    if "/audio/" in path or "/klang/" in path or re.search(r"\.(ogg|mp3|wav|m4a)$", path, re.I):
        found.append("sound")
    if LEGAL_PATH.search(path):
        found.append("license or documentation path")
    return found


def compare(repo, base, tip, *, online=False):
    inputs, scenes, cards = inventory()
    span = f"{base}..{tip}"
    # Keep both ends of a move, even when the new path is outside a ported scene.
    flags = ("--no-renames", "--no-ext-diff", "--no-textconv")
    fields = git(repo, "diff", *flags, "--name-status", "-z", base, tip, "--").split("\0")
    status = dict(zip(fields[1::2], fields[::2]))
    history = ("log", "--format=", "--name-only", "-z", "--full-history", "-m", *flags)
    touched = set(git(repo, *history, span, "--").split("\0")) - {""}
    notices = set(git(repo, *history, "-i", "-G", LEGAL_TEXT, span, "--",
                      *("*." + ext for ext in TEXT_TYPES), online=online).split("\0")) - {""}
    changes = []
    for path in sorted(touched | status.keys() | notices):
        categories = tags(path, scenes, cards)
        if path in notices:
            categories.append("license text signal")
        changes.append(dict(path=path, status=status.get(path, "history-only"),
                            inputs=inputs.get(path, []), categories=categories))

    keys = set()
    for messages in ("_messages/de.json", "_messages_postcards/de.json"):
        if messages not in status:
            continue
        def read(rev):
            return json.loads(git(repo, "show", f"{rev}:{messages}", online=online))
        before = {} if status[messages] == "A" else read(base)
        after = {} if status[messages] == "D" else read(tip)
        keys.update(k for k in before.keys() | after.keys()
                    if k not in before or k not in after or before[k] != after[k])

    commits = []
    for line in git(repo, "log", "--format=%H%x09%s", span, "--").splitlines():
        sha, subject = line.split("\t", 1)
        signal = bool(re.search(LEGAL_TEXT + r"|legal|rights", subject, re.I))
        commits.append(dict(sha=sha, subject=subject, legal_signal=signal))
    return dict(pin=base, tip=tip, commits=commits, net=Counter(status.values()),
                recorded_inputs=len(inputs), german_keys=sorted(keys), changes=changes)


def summary(report):
    print(f"Google Web ({report['source']})")
    print(f"Approved  {report['pin']}\nCompared  {report['tip']}")
    changes = report["changes"]
    print(f"{len(report['commits'])} commits, {sum(report['net'].values())} net paths, "
          f"{len(changes)} paths across history. Moves count as deletion and addition.")
    direct = [c for c in changes if c["inputs"]]
    print(f"Recorded inputs touched: {len(direct)} of {report['recorded_inputs']}")
    for c in direct:
        print(f"  {c['status']} {c['path']} ({', '.join(c['inputs'])})")
    counts = Counter(tag for c in changes for tag in c["categories"])
    for tag in sorted(counts):
        print(f"  {tag}: {counts[tag]}")
    if report["german_keys"]:
        print("German keys (net):", ", ".join(report["german_keys"]))
    for c in changes:
        if c["status"] == "history-only" or any(t.startswith("license") for t in c["categories"]):
            print(f"  {c['status']} {c['path']} ({', '.join(c['categories'])})")
    for item in report["commits"]:
        if item["legal_signal"]:
            print("  Review:", item["sha"][:12], item["subject"])
    print("Use --json for all paths and commits. Review notices and actual diffs before adoption.")
    print("No changes imported. The approved revision has not moved.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    check = commands.add_parser("check", help="Compare the approved inputs with Google main")
    check.add_argument("--offline", action="store_true", help="Use the last locally cached tip only")
    check.add_argument("--json", action="store_true", help="Print all paths and commit subjects")
    source = commands.add_parser("source", help="Validate the pinned source for an offline import")
    source.add_argument("directory", nargs="?", type=Path, default=CHECKOUT)
    args = parser.parse_args()
    try:
        if args.command == "source":
            print(json.dumps(dict(path=str(validate_source(args.directory)), revision=PIN)))
        else:
            report = reference(args.offline)
            if args.json:
                print(json.dumps(report, indent=2))
            else:
                summary(report)
    except (ValueError, KeyError, OSError) as exc:
        sys.exit(f"Web reference check incomplete. {exc}")


if __name__ == "__main__":
    main()
