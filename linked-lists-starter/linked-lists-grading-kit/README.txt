Linked Lists assignment: grading kit (for instructors and TAs only; do not share with students)

LinkedListGrader.java   automated checks for Parts A and B (80 points, 1 point per check)
grade_all.sh            grades a folder of submissions and prints a CSV of scores
solution/               reference SinglyLinkedList.java and DoublyLinkedList.java

Grade one submission:
  1. Put the student's SinglyLinkedList.java and DoublyLinkedList.java in an empty folder
     together with LinkedListGrader.java (delete any "package" line).
  2. javac *.java
  3. java LinkedListGrader          (add -q to show only failures and the summary)

Grade a whole class (macOS, Linux, or WSL; one subfolder per student):
  ./grade_all.sh submissions/ > scores.csv

Options:
  java LinkedListGrader A7 B10.2          run only checks whose ids start with A7 or B10.2
  java -Dtimeout=6000 LinkedListGrader    raise the per-check time limit (default 3000 ms)

The reference solution scores 80/80; the unmodified starter scores 0/80.
The answer sheet has the rubric, the model answers for Part C, and the grading policies.
