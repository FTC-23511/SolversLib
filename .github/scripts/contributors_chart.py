#!/usr/bin/env python3
"""
Generates .github/contributors.svg: a packed bubble chart of every SolversLib
contributor's GitHub avatar, where a bigger bubble means more commits. Commits
inherited from FTCLib don't count.

Avatars are embedded as base64 because GitHub's image proxy won't let an SVG
load external images when it's shown in a README.

Usage: python3 .github/scripts/contributors_chart.py [output.svg]
Set GITHUB_TOKEN to avoid API rate limits.
"""

import base64
import json
import math
import os
import sys
import urllib.request

REPO = "FTC-23511/SolversLib"
BRANCH = "master"
# SolversLib forked from FTCLib, so its history starts with FTCLib's commits
UPSTREAM_REPO = "FTCLib/FTCLib"
UPSTREAM_BRANCH = "master"
DEFAULT_OUTPUT = os.path.join(os.path.dirname(__file__), "..", "contributors.svg")

MIN_RADIUS = 16
MAX_RADIUS = 72
PADDING = 4
MARGIN = 8
# Stretches the packing sideways so the chart is wider than it is tall
ASPECT = 1.8


def request(url):
    req = urllib.request.Request(url, headers={"User-Agent": "solverslib-contributors-chart"})
    token = os.environ.get("GITHUB_TOKEN")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read(), resp.headers.get("Content-Type", "image/png")


def fetch_commits(repo, branch):
    commits = []
    page = 1
    while True:
        url = "https://api.github.com/repos/%s/commits?sha=%s&per_page=100&page=%d" % (repo, branch, page)
        body, _ = request(url)
        batch = json.loads(body)
        if not batch:
            break
        commits.extend(batch)
        page += 1
    return commits


def fetch_contributors():
    """
    Counts commits per GitHub user, but only commits made in SolversLib itself.
    The fork's history still contains all of FTCLib, so anything that's also in
    FTCLib's history is skipped. Merge commits are skipped too.
    """
    ftclib_shas = set()
    for c in fetch_commits(UPSTREAM_REPO, UPSTREAM_BRANCH):
        ftclib_shas.add(c["sha"])

    by_login = {}
    for c in fetch_commits(REPO, BRANCH):
        if c["sha"] in ftclib_shas:
            continue
        if len(c["parents"]) > 1:
            continue
        author = c.get("author")
        if not author or author.get("type") != "User":
            continue
        login = author["login"]
        if login not in by_login:
            by_login[login] = {"login": login, "avatar_url": author["avatar_url"], "contributions": 0}
        by_login[login]["contributions"] += 1

    contributors = list(by_login.values())
    contributors.sort(key=lambda c: (-c["contributions"], c["login"].lower()))
    return contributors


def radius_for(contributions, most):
    if most <= 1:
        return MAX_RADIUS
    t = math.sqrt((contributions - 1) / (most - 1))
    return MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * t


def overlaps(x, y, r, placed):
    for px, py, pr in placed:
        if math.hypot(x - px, y - py) < r + pr + PADDING:
            return True
    return False


def pack(radii):
    """Places circles largest-first along an outward spiral, taking the first free spot."""
    placed = []
    for r in radii:
        if not placed:
            placed.append((0.0, 0.0, r))
            continue
        angle = 0.0
        dist = 0.0
        while True:
            x = math.cos(angle) * dist * ASPECT
            y = math.sin(angle) * dist
            if not overlaps(x, y, r, placed):
                placed.append((x, y, r))
                break
            angle += 0.1
            dist += 0.04
    return placed


def main():
    output = DEFAULT_OUTPUT
    if len(sys.argv) > 1:
        output = sys.argv[1]

    contributors = fetch_contributors()
    most = contributors[0]["contributions"]
    radii = [radius_for(c["contributions"], most) for c in contributors]
    circles = pack(radii)

    min_x = min(x - r for x, _, r in circles) - MARGIN
    min_y = min(y - r for _, y, r in circles) - MARGIN
    max_x = max(x + r for x, _, r in circles) + MARGIN
    max_y = max(y + r for _, y, r in circles) + MARGIN
    width = math.ceil(max_x - min_x)
    height = math.ceil(max_y - min_y)

    parts = [
        '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" '
        'width="%d" height="%d" viewBox="0 0 %d %d">' % (width, height, width, height),
        "<title>SolversLib contributors</title>",
    ]
    for i, (c, (x, y, r)) in enumerate(zip(contributors, circles)):
        cx = round(x - min_x, 1)
        cy = round(y - min_y, 1)
        r = round(r, 1)
        # Fetch at 2x the drawn size so avatars stay sharp on high-DPI screens
        size = int(math.ceil(r * 4))
        sep = "&"
        if "?" not in c["avatar_url"]:
            sep = "?"
        data, mime = request("%s%ss=%d" % (c["avatar_url"], sep, size))
        href = "data:%s;base64,%s" % (mime.split(";")[0], base64.b64encode(data).decode("ascii"))
        noun = "contributions"
        if c["contributions"] == 1:
            noun = "contribution"
        parts.append(
            '<g><title>%s (%d %s)</title>'
            '<clipPath id="c%d"><circle cx="%s" cy="%s" r="%s"/></clipPath>'
            '<image x="%s" y="%s" width="%s" height="%s" clip-path="url(#c%d)" '
            'preserveAspectRatio="xMidYMid slice" xlink:href="%s"/>'
            '<circle cx="%s" cy="%s" r="%s" fill="none" stroke="#8888" stroke-width="1"/></g>'
            % (c["login"], c["contributions"], noun, i, cx, cy, r,
               round(cx - r, 1), round(cy - r, 1), r * 2, r * 2, i, href, cx, cy, r)
        )
    parts.append("</svg>")

    with open(output, "w") as f:
        f.write("\n".join(parts) + "\n")
    print("Wrote %s (%d contributors, %dx%d)" % (output, len(contributors), width, height))


if __name__ == "__main__":
    main()
