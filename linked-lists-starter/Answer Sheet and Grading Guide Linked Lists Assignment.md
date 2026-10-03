# Answer Sheet and Grading Guide: Linked Lists Assignment

Oct 1, 2026 · @Amin Jafarpour

The autograder scores Parts A and B (80 points); you grade Parts C and D by hand (20 points) with this sheet. It is for instructors and TAs only, so do not share it with students.

## Grading workflow

The grading kit, `linked-lists-grading-kit.zip`, holds the autograder (`LinkedListGrader.java`), a batch script (`grade_all.sh`), and the reference solution. Grade each submission in a fresh folder so files never mix between students.

| Step | Action |
| --- | --- |
| 1. Set up | Copy the student's `SinglyLinkedList.java` and `DoublyLinkedList.java` into an empty folder with `LinkedListGrader.java`. Delete any `package` line. |
| 2. Compile | Run `javac *.java`. If it fails, apply the compile policy below. |
| 3. Run | Run `java LinkedListGrader`, or add `-q` to show only failures and the summary. |
| 4. Check warnings | Read any `WARN` lines in the pre-flight section and apply the matching policy. |
| 5. Record | Copy the Part A and Part B scores from the summary into the score sheet. |
| 6. Hand-grade | Mark Part C with the model answers and Part D with the rubric. |

To grade a whole class, put one folder per student inside a `submissions` folder and run `./grade_all.sh submissions/ > scores.csv` on macOS, Linux, or WSL. Each student's full output is saved as `grader-output.txt` in their folder.

Each check builds its input lists directly from the fields, so a bug costs only the checks for the method that has it. Checks run in a separate JVM with a 3-second limit each; a hung check is killed and grading continues. On a slow machine, raise the limit with `java -Dtimeout=6000 LinkedListGrader`. To re-run selected checks, pass their ids, as in `java LinkedListGrader A7 B10.2`.

For calibration, the reference solution scores 80/80 in about 2 seconds, and the unmodified starter scores 0/80.

## Score sheet

Copy this table for each student. The automated scores come from the grader's last line, which starts with `AUTOGRADE`.

| Component | Max | Score | Notes |
| --- | --- | --- | --- |
| Part A: SinglyLinkedList (automated) | 40 |  |  |
| Part B: DoublyLinkedList (automated) | 40 |  |  |
| Part C, Q1: complexity table | 4 |  |  |
| Part C, Q2: removeLast | 2 |  |  |
| Part C, Q3: closer-end get | 2 |  |  |
| Part C, Q4: when to use each list | 2 |  |  |
| Part D: readability | 4 |  |  |
| Part D: structure | 3 |  |  |
| Part D: robustness | 3 |  |  |
| Policy deductions |  |  |  |
| Total | 100 |  |  |

## Part A: SinglyLinkedList checks (40 points)

Each check is worth 1 point. The grader prints every check's id and description, so this table only groups them and names the usual cause of a failure.

| Checks | Method | Points | What they verify | Usual cause of failure |
| --- | --- | --- | --- | --- |
| A1.1–A1.3 | `addFirst` | 3 | Empty list, non-empty list, null rejected | `tail` not set when the list was empty |
| A2.1–A2.3 | `addLast` | 3 | Empty list, non-empty list, null rejected | `head` not set when the list was empty |
| A3.1–A3.4 | `add(int, E)` | 4 | Front, middle, end, bad arguments | Off-by-one walk; `tail` not updated on append; list changed before throwing |
| A4.1–A4.3 | `get` | 3 | Both ends, every index, bad indexes | No bounds check, so a `NullPointerException` replaces `IndexOutOfBoundsException` |
| A5.1–A5.3 | `indexOf` | 3 | First occurrence, the -1 cases, `equals` | `==` instead of `equals`; null not handled |
| A6.1–A6.3 | `removeFirst` | 3 | Normal case, only element, empty list | `tail` still points at the removed node |
| A7.1–A7.4 | `removeLast` | 4 | Normal case, only element, repeated calls, empty list | `tail` not moved back; new `tail.next` not cleared |
| A8.1–A8.4 | `remove(int)` | 4 | First, middle, last, bad indexes | `tail` not updated when the last node is removed |
| A9.1–A9.4 | `removeFirstOccurrence` | 4 | First match only, both ends, no match, `equals` | `tail` not updated; `==` instead of `equals` |
| A10.1–A10.4 | `reverse` | 4 | Small lists, a long list, original nodes reused | `tail` not updated; a new list built or elements swapped (fails A10.4) |
| A11.1–A11.2 | Randomized | 2 | 10,000 end operations and 5,000 mixed operations compared with `java.util` | Any edge-case bug left over; the message names the failing step |
| A12.1–A12.3 | Performance | 3 | `addLast` is O(1); `indexOf` and `removeFirstOccurrence` make one pass; `reverse` handles 300,000 nodes | `addLast` walks from `head`; `get(i)` inside a loop; recursion |

## Part B: DoublyLinkedList checks (40 points)

Every Part B check also walks the list backward through `prev` links, so a missing back-link fails the check for the method that broke it.

| Checks | Method | Points | What they verify | Usual cause of failure |
| --- | --- | --- | --- | --- |
| B1.1–B1.4 | `addFirst`, `addLast` | 4 | Empty and non-empty lists, interleaved calls, null rejected | Old head's `prev` or old tail's `next` not set |
| B2.1–B2.4 | `add(int, E)` | 4 | Both ends, front half, back half, bad arguments | One of the four links around the new node not set |
| B3.1–B3.3 | `get` | 3 | Both ends, every index in odd and even sizes, bad indexes | Off-by-one when walking backward from `tail` |
| B4.1–B4.2 | `indexOf` | 2 | First occurrence, the -1 cases, `equals` | `==` instead of `equals` |
| B5.1–B5.5 | `removeFirst`, `removeLast` | 5 | Each end, only element, draining from alternating ends, empty list | New `head.prev` or new `tail.next` not cleared |
| B6.1–B6.4 | `remove(int)` | 4 | Both ends, front half, back half, bad indexes | A neighbour's `prev` not relinked |
| B7.1–B7.4 | `removeFirstOccurrence` | 4 | First match only, both ends, no match, `equals` | Head or tail case not handled |
| B8.1–B8.4 | `reverse` | 4 | Small lists, a long list, original nodes reused | `head` and `tail` not swapped; stale `prev` links |
| B9.1–B9.4 | `isPalindrome` | 4 | Empty and one-element lists, palindromes, non-palindromes, `equals` without changing the list | Loop stops one pair early, or overruns on even lengths |
| B10.1–B10.3 | Randomized | 3 | 10,000 end operations and two runs of 5,000 mixed operations, checked in both directions | Any edge-case bug left over |
| B11.1–B11.3 | Performance | 3 | `removeFirst` and `removeLast` are O(1); `get`, `add` and `remove` walk from the closer end | `removeLast` walks from `head`; every walk starts at `head` |

## Reading grader messages

Each failure line explains what went wrong, and when student code threw an exception it also names the file and line. These are the messages you will see most often.

| Message in the output | Likely bug |
| --- | --- |
| `broken list structure: tail does not refer to the last node` | `tail` not updated after an append, a removal at the end, or `reverse()` |
| `size is 0 but head or tail is not null` | Removing the only element cleared `head` but not `tail` |
| `list walked backward through prev links: expected ... but got ...` | A `prev` link was not set or not relinked |
| `broken list structure: head.prev is not null` | `removeFirst` or `reverse` left a stale `prev` on the new head |
| `size(): expected ... but got ...` | A missing `size++` or `size--` |
| `expected IllegalArgumentException but got NullPointerException` | The null check is missing or comes after the element is used |
| `expected IndexOutOfBoundsException but got NullPointerException` | The index is not validated, so the walk runs off the end of the list |
| `... threw ... but changed the list` | The list was modified before the arguments were validated |
| `timed out` in a functional check | An infinite loop: usually a reference that never advances, or a cycle from relinking in the wrong order |
| `timed out` in a performance check | The method is slower than its required bound |
| `unexpected StackOverflowError` | Recursion on a long list |
| `unexpected UnsupportedOperationException: TODO` | The method was never implemented |
| `the test JVM stopped unexpectedly` | Student code called `System.exit` |

## Part C: Model answers (10 points)

Accept any wording that shows the same reasoning.

**Q1 (4 points).** Take off 0.5 per wrong cell, down to 0.

| Operation | SinglyLinkedList | DoublyLinkedList |
| --- | --- | --- |
| `addFirst` | O(1) | O(1) |
| `addLast` | O(1) | O(1) |
| `removeFirst` | O(1) | O(1) |
| `removeLast` | O(n) | O(1) |
| `get(i)` | O(n) | O(n), or O(min(i, n − i)) |
| `indexOf(e)` | O(n) | O(n) |

Accept O(n/2) for the doubly linked `get(i)`, with a comment that Big-O drops constant factors.

**Q2 (2 points).** Removing the last node means making the second-to-last node the new tail and setting its `next` to null. Singly linked nodes point only forward, so finding that node takes a walk of n − 1 links from `head`. The doubly linked node's `prev` field gives it directly as `tail.prev`, so the removal is O(1). Give 1 point for explaining the need to find the second-to-last node and 1 point for naming `prev`.

**Q3 (2 points).** At most ⌊(n − 1)/2⌋ links, roughly n/2, because an index in the front half is reached from `head` and one in the back half from `tail`. The Big-O class is still O(n), since halving the work is a constant factor. Give 1 point for about n/2 (accept n/2 or ⌊n/2⌋) and 1 point for "still O(n)" with that reason.

**Q4 (2 points).** Give 1 point for each situation that comes with a justification tied to cost or memory. Strong answers include these.

| Better choice | Situation | Justification |
| --- | --- | --- |
| Singly linked | A stack, or a FIFO queue that adds at the tail and removes at the head | Every operation it needs is O(1), and each node stores one fewer reference: n + 2 references in total versus 2n + 2 |
| Doubly linked | A deque that removes from both ends | `removeLast` is O(1) instead of O(n) |
| Doubly linked | Backward traversal, such as undo and redo or browser history | A full backward walk is O(n) with `prev`, but O(n²) in a singly linked list without extra memory |
| Doubly linked | Removing a node you already hold, as in an LRU cache | Unlinking is O(1) because the node knows its predecessor |

## Part D: Code quality rubric (10 points)

Read both classes once and score the three criteria. Do not take points here for bugs the automated checks already penalized.

| Criterion | Full marks | Partial | Zero |
| --- | --- | --- | --- |
| Readability (4) | 4: clear names, consistent formatting, comments on the non-obvious link changes | 2–3: some unclear names, or no comments in the tricky spots | 0–1: hard to follow, or comments that mislead |
| Structure (3) | 3: shared helpers, such as finding the node at an index, checking indexes, and unlinking a node | 1–2: some copied traversal or validation code | 0: every method repeats the same walking code |
| Robustness (3) | 3: arguments validated before any change, exception messages that name the bad value, no debug printing | 1–2: generic exception messages or leftover prints | 0: several of these problems across both classes |

## Grading policies

These are suggested defaults; adjust them to your course policy. Apply them the same way for every student.

| Situation | Action |
| --- | --- |
| The submission does not compile | Fix trivial errors (about 3 lines or fewer) and deduct 5 points. If a method cannot be fixed that easily, replace its body with `throw new UnsupportedOperationException();` and grade the rest. |
| A `package` line is present | Delete it before compiling, with no deduction. |
| Pre-flight warns that provided code was changed | Restore the provided code from the starter files, re-run the grader, and record that result. |
| Pre-flight warns about extra fields | Record the checks as they come out; the rules forbid extra fields, so checks that depend on them fail on their own. |
| The scan flags a collection, an array, or a `java.util` import | Read the flagged lines. If the student really stores or copies elements in a collection or an array, give zero for every check in that method's group (Parts A and B tables). |
| The scan flags console printing | Deduct under Part D robustness, not from the automated score. |
| A performance check timed out on a slow machine | Re-run it with a higher limit, as in `java -Dtimeout=10000 LinkedListGrader A12`, and record that result. |

## Reference solution: SinglyLinkedList

This is one correct implementation of the 10 required methods and their private helpers; the complete file is in the grading kit. Other correct designs earn full marks.

```java
public void addFirst(E e) {
    requireElement(e);
    head = new Node<>(e, head);
    if (tail == null) {            // the list was empty, so the new node is also the last
        tail = head;
    }
    size++;
}

public void addLast(E e) {
    requireElement(e);
    Node<E> node = new Node<>(e, null);
    if (tail == null) {            // empty list: the new node is both first and last
        head = node;
    } else {
        tail.next = node;
    }
    tail = node;
    size++;
}

public void add(int index, E e) {
    checkPositionIndex(index);
    requireElement(e);
    if (index == 0) {
        addFirst(e);
    } else if (index == size) {
        addLast(e);
    } else {
        Node<E> before = nodeAt(index - 1);
        before.next = new Node<>(e, before.next);
        size++;
    }
}

public E get(int index) {
    checkElementIndex(index);
    return nodeAt(index).element;
}

public int indexOf(E e) {
    if (e == null) {
        return -1;
    }
    int index = 0;
    for (Node<E> cur = head; cur != null; cur = cur.next) {
        if (cur.element.equals(e)) {
            return index;
        }
        index++;
    }
    return -1;
}

public E removeFirst() {
    if (head == null) {
        throw new NoSuchElementException("removeFirst() on an empty list");
    }
    E removed = head.element;
    head = head.next;
    if (head == null) {            // removed the only node
        tail = null;
    }
    size--;
    return removed;
}

public E removeLast() {
    if (head == null) {
        throw new NoSuchElementException("removeLast() on an empty list");
    }
    if (head == tail) {            // one node: same as removing the first
        return removeFirst();
    }
    return removeAfter(nodeAt(size - 2));   // O(n): walk to the node before tail
}

public E remove(int index) {
    checkElementIndex(index);
    if (index == 0) {
        return removeFirst();
    }
    return removeAfter(nodeAt(index - 1));
}

public boolean removeFirstOccurrence(E e) {
    if (e == null || head == null) {
        return false;
    }
    if (head.element.equals(e)) {
        removeFirst();
        return true;
    }
    for (Node<E> before = head; before.next != null; before = before.next) {
        if (before.next.element.equals(e)) {
            removeAfter(before);
            return true;
        }
    }
    return false;
}

public void reverse() {
    Node<E> previous = null;
    Node<E> current = head;
    tail = head;                   // the old first node becomes the last node
    while (current != null) {
        Node<E> following = current.next;
        current.next = previous;   // flip one link
        previous = current;
        current = following;
    }
    head = previous;
}

// ---- private helpers ----

/** Returns the node at index. Requires 0 <= index < size. */
private Node<E> nodeAt(int index) {
    Node<E> cur = head;
    for (int i = 0; i < index; i++) {
        cur = cur.next;
    }
    return cur;
}

/** Unlinks the node after `before` and returns its element. Requires before.next != null. */
private E removeAfter(Node<E> before) {
    Node<E> target = before.next;
    before.next = target.next;
    if (target == tail) {
        tail = before;
    }
    size--;
    return target.element;
}

private void checkElementIndex(int index) {
    if (index < 0 || index >= size) {
        throw new IndexOutOfBoundsException("index " + index + " out of bounds for size " + size);
    }
}

private void checkPositionIndex(int index) {
    if (index < 0 || index > size) {
        throw new IndexOutOfBoundsException("index " + index + " out of bounds for size " + size);
    }
}

private static void requireElement(Object e) {
    if (e == null) {
        throw new IllegalArgumentException("null elements are not allowed");
    }
}
```

## Reference solution: DoublyLinkedList

The 11 required methods share two helpers: `nodeAt` walks from the closer end, and `unlink` removes any node in O(1). The complete file is in the grading kit.

```java
public void addFirst(E e) {
    requireElement(e);
    Node<E> node = new Node<>(e, null, head);
    if (head == null) {            // empty list: the new node is both first and last
        tail = node;
    } else {
        head.prev = node;
    }
    head = node;
    size++;
}

public void addLast(E e) {
    requireElement(e);
    Node<E> node = new Node<>(e, tail, null);
    if (tail == null) {
        head = node;
    } else {
        tail.next = node;
    }
    tail = node;
    size++;
}

public void add(int index, E e) {
    checkPositionIndex(index);
    requireElement(e);
    if (index == size) {
        addLast(e);                // also covers inserting into an empty list
    } else {
        linkBefore(e, nodeAt(index));
    }
}

public E get(int index) {
    checkElementIndex(index);
    return nodeAt(index).element;
}

public int indexOf(E e) {
    if (e == null) {
        return -1;
    }
    int index = 0;
    for (Node<E> cur = head; cur != null; cur = cur.next) {
        if (cur.element.equals(e)) {
            return index;
        }
        index++;
    }
    return -1;
}

public E removeFirst() {
    if (head == null) {
        throw new NoSuchElementException("removeFirst() on an empty list");
    }
    return unlink(head);
}

public E removeLast() {
    if (tail == null) {
        throw new NoSuchElementException("removeLast() on an empty list");
    }
    return unlink(tail);           // O(1): tail.prev is the new last node
}

public E remove(int index) {
    checkElementIndex(index);
    return unlink(nodeAt(index));
}

public boolean removeFirstOccurrence(E e) {
    if (e == null) {
        return false;
    }
    for (Node<E> cur = head; cur != null; cur = cur.next) {
        if (cur.element.equals(e)) {
            unlink(cur);
            return true;
        }
    }
    return false;
}

public void reverse() {
    Node<E> cur = head;
    while (cur != null) {
        Node<E> following = cur.next;
        cur.next = cur.prev;       // swap this node's two links
        cur.prev = following;
        cur = following;
    }
    Node<E> oldHead = head;
    head = tail;
    tail = oldHead;
}

public boolean isPalindrome() {
    Node<E> left = head;
    Node<E> right = tail;
    for (int i = 0; i < size / 2; i++) {    // compare pairs from both ends toward the middle
        if (!left.element.equals(right.element)) {
            return false;
        }
        left = left.next;
        right = right.prev;
    }
    return true;
}

// ---- private helpers ----

/** Returns the node at index, walking from whichever end is closer. Requires 0 <= index < size. */
private Node<E> nodeAt(int index) {
    if (index < size / 2) {
        Node<E> cur = head;
        for (int i = 0; i < index; i++) {
            cur = cur.next;
        }
        return cur;
    }
    Node<E> cur = tail;
    for (int i = size - 1; i > index; i--) {
        cur = cur.prev;
    }
    return cur;
}

/** Inserts e immediately before `successor`. Requires successor != null. */
private void linkBefore(E e, Node<E> successor) {
    Node<E> predecessor = successor.prev;
    Node<E> node = new Node<>(e, predecessor, successor);
    successor.prev = node;
    if (predecessor == null) {
        head = node;
    } else {
        predecessor.next = node;
    }
    size++;
}

/** Removes node x in O(1) and returns its element. */
private E unlink(Node<E> x) {
    Node<E> predecessor = x.prev;
    Node<E> successor = x.next;
    if (predecessor == null) {
        head = successor;
    } else {
        predecessor.next = successor;
    }
    if (successor == null) {
        tail = predecessor;
    } else {
        successor.prev = predecessor;
    }
    size--;
    return x.element;
}

private void checkElementIndex(int index) {
    if (index < 0 || index >= size) {
        throw new IndexOutOfBoundsException("index " + index + " out of bounds for size " + size);
    }
}

private void checkPositionIndex(int index) {
    if (index < 0 || index > size) {
        throw new IndexOutOfBoundsException("index " + index + " out of bounds for size " + size);
    }
}

private static void requireElement(Object e) {
    if (e == null) {
        throw new IllegalArgumentException("null elements are not allowed");
    }
}
```
