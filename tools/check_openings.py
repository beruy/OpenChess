#!/usr/bin/env python3
"""
Checks app/src/main/assets/openings.json: every line must be legal chess, ids must be unique,
and lines whose note or opening says "mate" must really end in checkmate.

    pip install chess
    python3 tools/check_openings.py
"""
import json
import os
import sys

import chess

PATH = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "openings.json")


def main():
    data = json.load(open(PATH, encoding="utf-8"))
    cats = {c["id"] for c in data["categories"]}
    ids = set()
    errors = 0
    for op in data["openings"]:
        if op["category"] not in cats:
            print(f"{op['id']}: unknown category {op['category']}")
            errors += 1
        if op["side"] not in ("white", "black"):
            print(f"{op['id']}: side must be white or black")
            errors += 1
        for line in op["lines"]:
            if line["id"] in ids:
                print(f"duplicate line id {line['id']}")
                errors += 1
            ids.add(line["id"])
            board = chess.Board()
            for i, san in enumerate(line["moves"].split()):
                try:
                    move = board.parse_san(san)
                except ValueError as e:
                    print(f"{line['id']}: move {i + 1} '{san}' is illegal ({e})\n   {board.fen()}")
                    errors += 1
                    break
                canonical = board.san(move)
                if canonical != san:
                    print(f"{line['id']}: write '{canonical}' instead of '{san}'")
                    errors += 1
                board.push(move)
            else:
                if line["name"] == "The mate" and not board.is_checkmate():
                    print(f"{line['id']}: should end in checkmate")
                    errors += 1
    print(f"{len(data['openings'])} openings, {len(ids)} lines, {errors} errors")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
