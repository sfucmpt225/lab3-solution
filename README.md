# lab3-solution
CMPT 225 Lab3 Solution

## Overview
You will implement two generic list classes from scratch, `SinglyLinkedList<E>` and `DoublyLinkedList<E>`. The lab is graded out of 100 points: 50 points for each class and 10 points for code quality.

Both classes store elements in nodes and keep three fields: `head` (the first node), `tail` (the last node), and `size`. A singly linked node points only to the next node. A doubly linked node also points back to the previous one, which changes the cost of several operations.

## Repo Structure
The repo contains three files. You edit only the first two.

| File | Contents |
| --- | --- |
| `SinglyLinkedList.java` | The `Node` class, the fields, the provided methods, and 10 method stubs for you to implement |
| `DoublyLinkedList.java` | The `Node` class, the fields, the provided methods, and 11 method stubs for you to implement |
| `Demo.java` | A short program that uses both classes, with its expected output in comments |

Each stub throws `UnsupportedOperationException` until you replace its body. The methods below are already written. Do not change them, otherwise marks will be docked.

| Provided method | What it does |
| --- | --- |
| `size()`, `isEmpty()` | Return the element count |
| `contains(E e)` | Returns the result of `indexOf(e) != -1`, so it works once your `indexOf` does |
| `clear()` | Empties the list |
| `toString()` | Returns the elements from head to tail, formatted like `[a, b, c]` (`[]` when empty) |
| `toReverseString()` | Doubly linked list only: the elements from tail to head, found by following `prev` links |
| `checkInvariants()` | Throws `IllegalStateException` naming the first broken invariant, such as a wrong `size`, a `tail` that is not the last node, or a broken `prev` link |

## Rules & Suggestions
| Rule | Details |
| --- | --- |
| Keep the provided code | Do not change the `Node` class, the fields, the provided methods, or any method signature. Do not add fields or a `package` statement. You may add private helper methods. |
| Nodes only | Store elements only in nodes. Do not use arrays or any `java.util` collection (`ArrayList`, `LinkedList`, `ArrayDeque`, and so on). The only allowed imports are `java.util.NoSuchElementException` and `java.util.Objects`. |
| Loops, not recursion | Some checks use lists of up to 300,000 elements, and deep recursion overflows the call stack and your program will crash |
| No null elements | `addFirst`, `addLast`, and `add` throw `IllegalArgumentException` for `null`. `indexOf(null)` returns -1 and `removeFirstOccurrence(null)` returns `false`. |
| Exceptions | Bad index: `IndexOutOfBoundsException`. Removing from an empty list: `java.util.NoSuchElementException`. Null element: `IllegalArgumentException`. |
| Validate first | Check arguments before changing anything. A method call that throws an exception must leave the list exactly as it was. |
| Compare with `equals` | Compare elements with `equals()`, never with `==`. |

## Part A: SinglyLinkedList (40 points)
Implement the 10 stubs in `SinglyLinkedList.java`. In the table below, n is the list's size and every index is zero-based.

| Method | Behavior | Time | Throws |
| --- | --- | --- | --- |
| `void addFirst(E e)` | Inserts `e` at the front | O(1) | `IllegalArgumentException` if `e` is null |
| `void addLast(E e)` | Inserts `e` at the end, using `tail` | O(1) | `IllegalArgumentException` if `e` is null |
| `void add(int index, E e)` | Inserts `e` so that it ends up at `index`; later elements move back one place. `add(size(), e)` basically appends to the list. | O(n) | `IndexOutOfBoundsException` if `index < 0` or `index > size()`; `IllegalArgumentException` if `e` is null |
| `E get(int index)` | Returns the element at `index` | O(n) | `IndexOutOfBoundsException` if `index < 0` or `index >= size()` |
| `int indexOf(E e)` | Returns the index of the first occurrence of `e`, or -1 if there is none | O(n), one pass | None |
| `E removeFirst()` | Removes and returns the first occurrence of `e` (returns the value not the index) | O(1) | `NoSuchElementException` if empty |
| `E removeLast()` | Removes and returns the last occurrence of `e` (returns the value not the index)| O(n) | `NoSuchElementException` if empty |
| `E remove(int index)` | Removes and returns the element at `index`; later elements move forward one place | O(n) | `IndexOutOfBoundsException` if `index < 0` or `index >= size()` |
| `boolean removeFirstOccurrence(E e)` | Removes the first occurrence of `e` and returns true if successfully removed; otherwise it will return false | O(n), one pass | None |
| `void reverse()` | Reverses the list in place by re-linking the existing nodes | O(n) time, O(1) extra space | None |

**Note 1**: "One pass" means a single walk down the list. Calling `get(i)` inside a loop makes a method O(n<sup>2</sup>), and the timed checks will fail it.

**Note 2**: `reverse()` must not create nodes, change any node's element, or use an array, a collection, or recursion. The marker will check that the reversed list is made of the original node objects in the opposite order. That is, the identify of the elements will be checked. 

**Note 3**: Every method must keep all invariants true in the edge cases too: an empty list, a one-element list, and changes at the first or last node. Forgetting to update `tail` is the most common bug in this part.

## Part B: DoublyLinkedList (40 points)

Implement the 11 stubs in `DoublyLinkedList.java`. Methods shared with Part A keep the same behavior and exceptions; what changes is the time bounds, the `prev` links, and one new method.

| Method | Required time | What changes from Part A |
| --- | --- | --- |
| `addFirst`| O(1) | Also set the `prev` links of the new node and its neighbour |
| `addLast` | O(1) | Also set the `prev` links of the new node and its neighbour |
| `add(int index, E e)` | O(min(index, n - index)) | Walk from whichever end is closer to `index` |
| `get(int index)` | O(min(index, n - index)) | Walk from whichever end is closer to `index` |
| `indexOf(E e)` | O(n), one pass | No change |
| `removeFirst()` | O(1) | The new first node's `prev` must become null |
| `removeLast()` | O(1) | No traversal: the node before the tail is `tail.prev`, and it becomes the new tail |
| `remove(int index)` | O(min(index, n - index)) | Walk from whichever end is closer to `index` |
| `removeFirstOccurrence(E e)` | O(n), one pass | No change |
| `reverse()` | O(n) time, O(1) extra space | Same rules as Part A: re-link the existing nodes in place |
| `boolean isPalindrome()` | O(n) time, O(1) extra space | New method, described below |

**Note 4**: `isPalindrome()` returns `true` when the list reads the same forward and backward, such as `[r, a, c, e, c, a, r]` or `[1, 2, 2, 1]`. Empty and one-element lists are palindromes. Move one reference forward from `head` and one backward from `tail`, comparing elements with `equals()`, without modifying or copying the list.

## Part C: Code quality (10 points)
The marker will your code and awards up to 10 points on three criteria.
| Criterion | Points | What earns full marks |
| --- | --- | --- |
| Readability | 4 | Clear names, consistent formatting, and short comments on where nodelinks change in a non-obvious way |
| Structure | 3 | Shared private helpers, such as one method that finds the node at an index, instead of repeated traversal code |
| Robustness | 3 | Arguments checked before the list changes, exceptions with informative messages, and no leftover debug printing |

## Sample Output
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






