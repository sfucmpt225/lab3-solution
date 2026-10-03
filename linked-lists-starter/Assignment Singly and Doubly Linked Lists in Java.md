By the end you should be able to change a linked structure without corrupting it. You will keep invariants such as "`tail` refers to the last node" true after every operation. You will also meet stated time bounds and explain when each kind of list is the better choice.Breaking either of the first two rules costs the points for every affected method, even if its tests pass. The automated checks enforce the rest.







## Part C: Written questions (10 points)

Answer in a PDF or plain-text file, in a few sentences per question.

**Q1 (4 points).** Give the worst-case time of each operation in your two implementations, where n is the list's size.

| Operation | SinglyLinkedList | DoublyLinkedList |
| --- | --- | --- |
| `addFirst` |  |  |
| `addLast` |  |  |
| `removeFirst` |  |  |
| `removeLast` |  |  |
| `get(i)` |  |  |
| `indexOf(e)` |  |  |

**Q2 (2 points).** Your singly linked list keeps a `tail` reference, yet `removeLast()` is still O(n). Explain why, and name the field of the doubly linked node that makes it O(1).

**Q3 (2 points).** Your doubly linked `get(i)` starts from the closer end. For a list of n elements, about how many links can it follow at most? Does this change its Big-O class compared with the singly linked `get(i)`? Explain.

**Q4 (2 points).** Describe one situation where a singly linked list is the better choice and one where a doubly linked list is clearly better. Justify each with the cost of an operation or with memory use.

## Part D: Code quality (10 points)

A TA reads your code and awards up to 10 points on three criteria.

| Criterion | Points | What earns full marks |
| --- | --- | --- |
| Readability | 4 | Clear names, consistent formatting, and short comments where links change in a non-obvious way |
| Structure | 3 | Shared private helpers, such as one method that finds the node at an index, instead of repeated traversal code |
| Robustness | 3 | Arguments checked before the list changes, exceptions with informative messages, and no leftover debug printing |

## Example

`Demo.java` in the starter files runs the code below. Once both classes work, its output should match the comments exactly.

```java
SinglyLinkedList<String> s = new SinglyLinkedList<>();
s.addLast("b");
s.addFirst("a");
s.addLast("d");
s.add(2, "c");
System.out.println(s);                    // [a, b, c, d]
System.out.println(s.get(1));             // b
System.out.println(s.removeLast());       // d
s.reverse();
System.out.println(s);                    // [c, b, a]

DoublyLinkedList<Integer> d = new DoublyLinkedList<>();
d.addLast(1);
d.addLast(2);
d.addLast(3);
d.addLast(2);
d.addLast(1);
System.out.println(d.isPalindrome());     // true
System.out.println(d.remove(3));          // 2
System.out.println(d);                    // [1, 2, 3, 1]
System.out.println(d.toReverseString());  // [1, 3, 2, 1]
System.out.println(d.isPalindrome());     // false
```

## Testing and grading

Parts A and B are graded by 80 automated checks worth 1 point each, 40 per class. The test suite is not part of the starter files, so test your own code thoroughly.

The checks target the places where linked-list bugs hide: empty and one-element lists, the first and last nodes, invalid arguments, and duplicate values. Some compare thousands of random operations against Java's built-in collections. Others time your methods on lists of 100,000 to 300,000 elements, so a method slower than its required bound fails.

Each check builds its input lists directly from the fields, so a bug in one method costs only that method's checks. Call `checkInvariants()` after every operation in your own tests. It is package-private, so any test class in the same folder can call it.

## Submission

Submit three files: `SinglyLinkedList.java`, `DoublyLinkedList.java`, and your Part C answers as a PDF or text file. Before submitting, check that both classes compile with the unmodified `Demo.java` and that its output matches the comments. Your instructor sets the due date and late policy.

| Component | Points | Graded by |
| --- | --- | --- |
| Part A: SinglyLinkedList | 40 | Automated checks |
| Part B: DoublyLinkedList | 40 | Automated checks |
| Part C: Written questions | 10 | TA |
| Part D: Code quality | 10 | TA |
| Total | 100 |  |
