#!/usr/bin/env bash
# Grades every student folder inside a submissions folder and prints a CSV of scores.
#
#   ./grade_all.sh submissions/ > scores.csv
#
# Each student folder must contain SinglyLinkedList.java and DoublyLinkedList.java somewhere
# inside it. The grader's full output is saved in that folder as grader-output.txt.
# Extra java options go in JAVA_OPTS, for example: JAVA_OPTS=-Dtimeout=6000 ./grade_all.sh subs/
set -u
kit="$(cd "$(dirname "$0")" && pwd)"
root="${1:?usage: $0 <submissions-folder>}"

echo "student,partA_of_40,partB_of_40,auto_total_of_80,notes"
for dir in "$root"/*/; do
  student="$(basename "$dir")"
  work="$(mktemp -d)"
  cp "$kit/LinkedListGrader.java" "$work/"
  missing=""
  for f in SinglyLinkedList.java DoublyLinkedList.java; do
    src="$(find "$dir" -name "$f" -type f | head -n 1)"
    if [ -n "$src" ]; then cp "$src" "$work/"; else missing="$missing $f"; fi
  done
  if [ -n "$missing" ]; then
    echo "$student,,,,missing:$missing"
  elif ! (cd "$work" && javac -nowarn *.java > compile.txt 2>&1); then
    cp "$work/compile.txt" "$dir/grader-output.txt"
    echo "$student,,,,does not compile (see grader-output.txt)"
  else
    (cd "$work" && java ${JAVA_OPTS:-} LinkedListGrader -q > out.txt 2>&1)
    cp "$work/out.txt" "$dir/grader-output.txt"
    line="$(grep '^AUTOGRADE' "$work/out.txt")"
    a="$(sed -E 's/.* A=([0-9]+).*/\1/' <<< "$line")"
    b="$(sed -E 's/.* B=([0-9]+).*/\1/' <<< "$line")"
    t="$(sed -E 's/.* TOTAL=([0-9]+).*/\1/' <<< "$line")"
    warns="$(grep -c 'WARN' "$work/out.txt")"
    note=""
    if [ "$warns" -gt 0 ]; then note="$warns pre-flight warning(s): review grader-output.txt"; fi
    echo "$student,$a,$b,$t,$note"
  fi
  rm -rf "$work"
done
