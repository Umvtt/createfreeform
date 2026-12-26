#!/usr/bin/env python3
"""Turns build and test output into a few readable lines for GitHub. Python 3 standard library only.

  ci_summary.py compile LOG                            why ./gradlew failed: compiler errors, or Gradle's own reason
  ci_summary.py tests RESULTS.jsonl LOG [--title T]    passed and failed game tests

"tests" fails (exit code 1) if a required test failed, if some never reported, or if none ran at all. The game itself
only reports the number of failed tests, so a run that stopped early could look fine otherwise.
"""
import argparse
import json
import os
import re
import sys
from pathlib import Path

LIMIT = 20
IN_GITHUB = os.environ.get("GITHUB_ACTIONS") == "true"


def emit(lines):
    """Prints the lines, and adds them to the job summary when there is one."""
    block = "\n".join(lines) + "\n"
    print(block)
    target = os.environ.get("GITHUB_STEP_SUMMARY")
    if target:
        with open(target, "a", encoding="utf-8") as summary:
            summary.write(block + "\n")


def annotate(message, file=None, line=None):
    """Marks the error on the commit page, next to the code where possible."""
    if not IN_GITHUB:
        return
    escape = lambda value: str(value).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    place = f" file={escape(file).replace(',', '%2C').replace(':', '%3A')},line={line}" if file else ""
    print(f"::error{place}::{escape(message)}")


def one_line(value, length=300):
    value = " ".join(str(value).replace("`", "'").split())
    return value if len(value) <= length else value[:length] + "..."


def log_lines(path):
    file = Path(path)
    if not file.is_file():
        return []
    text = file.read_text("utf-8", "replace")
    return re.sub(r"\x1b\[[0-9;]*m", "", text).splitlines()


def compile_report(log):
    lines = log_lines(log)
    errors = []
    for line in lines:
        match = re.match(r"\s*(?:e: |\[ant:javac\] )?(/?[^\s:]+\.java):(\d+): error: (.*)", line)
        if match and match.groups() not in errors:
            errors.append(match.groups())
    if errors:
        out = [f"### Does not compile: {len(errors)} error{'s' if len(errors) != 1 else ''}", ""]
        root = os.getcwd() + os.sep
        for file, number, message in errors[:LIMIT]:
            file = file.removeprefix(root)
            out.append(f"- `{file}:{number}` {one_line(message)}")
            annotate(message, file, number)
        if len(errors) > LIMIT:
            out.append(f"- and {len(errors) - LIMIT} more, see the log")
        emit(out)
        return
    failed_tests = [one_line(line) for line in lines if re.match(r"\S.* > .* FAILED$", line)]
    reason = []
    for index, line in enumerate(lines):
        if line.startswith("* What went wrong:"):
            for following in lines[index + 1:]:
                if following.startswith("* "):
                    break
                if following.strip():
                    reason.append(one_line(following))
            break
    out = ["### Build failed", ""]
    out += [f"- `{test}`" for test in failed_tests[:LIMIT]] + [f"- {line}" for line in reason[:LIMIT]]
    if len(out) == 2:
        out += ["Last lines of the log:", "", "```", *lines[-15:], "```"]
    annotate(reason[0] if reason else "The build failed, see the log")
    emit(out)


def tests_report(results, log, title):
    expected, finished, tests, notes = None, False, {}, []
    for line in log_lines(results):
        try:
            entry = json.loads(line)
        except ValueError:
            continue  # the last line can be cut off when the game is stopped
        event = entry.get("event")
        if event == "start":
            expected = entry.get("expected")
        elif event == "finish":
            finished = True
        elif event == "note":
            notes.append(one_line(entry.get("text", "")))
        elif event == "test":
            tests[entry["name"]] = entry  # a test that is tried again counts by its last try

    passed = [test for test in tests.values() if test["passed"]]
    failed = [test for test in tests.values() if not test["passed"] and test["required"]]
    optional = [test for test in tests.values() if not test["passed"] and not test["required"]]
    missing = max(0, (expected or 0) - len(tests))
    good = finished and not failed and not missing and bool(tests)

    out = [f"### {title}: " + (f"all {len(passed)} passed" if good and not optional else
                               f"{len(passed)} passed, {len(failed) + len(optional)} failed"
                               + (f", {missing} never finished" if missing else "")), ""]
    for test in failed[:LIMIT]:
        out.append(f"- **{test['name']}**: {one_line(test.get('error', 'no reason given'))}")
        annotate(f"{test['name']}: {test.get('error', 'no reason given')}")
    if len(failed) > LIMIT:
        out.append(f"- and {len(failed) - LIMIT} more")
    for test in optional[:LIMIT]:
        out.append(f"- {test['name']} (optional): {one_line(test.get('error', 'no reason given'))}")
    out += [f"- {note}" for note in notes] + [""] * bool(notes)
    if not tests or not finished:
        why = "The game stopped before the tests were done." if tests or expected else "No game test ran: the game did not start."
        annotate(why)
        out += [why, "", *crash_lines(log)]
    if passed:
        slowest = max(passed, key=lambda test: test.get("ms", 0))
        out += ["", f"<details><summary>Passed ({len(passed)})</summary>", "",
                *(f"- {name}" for name in sorted(test["name"] for test in passed)), "",
                f"Slowest: {slowest['name']}, {slowest.get('ms', 0) / 1000:.1f} s", "</details>"]
    emit(out)
    return 0 if good else 1


def crash_lines(log):
    """The most telling lines of the game's log: the first fatal ones and every cause."""
    lines = log_lines(log)
    telling = []
    for line in lines:
        if re.search(r"/(FATAL|ERROR)\]|^Caused by: |^\S*(Exception|Error): |crash report|-- Mod loading issue|\* What went wrong", line):
            short = one_line(line, 240)
            if short not in telling:
                telling.append(short)
    return ["```", *(telling[:LIMIT] or lines[-LIMIT:] or ["(the log is empty)"]), "```"]


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    command = commands.add_parser("compile")
    command.add_argument("log")
    command = commands.add_parser("tests")
    command.add_argument("results")
    command.add_argument("log")
    command.add_argument("--title", default="Game tests")
    options = parser.parse_args()
    if options.command == "compile":
        compile_report(options.log)
        return 0
    return tests_report(options.results, options.log, options.title)


if __name__ == "__main__":
    sys.exit(main())
