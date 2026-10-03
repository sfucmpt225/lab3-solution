import java.util.NoSuchElementException;

/**
 * A generic doubly linked list that keeps references to its first node (head)
 * and its last node (tail).
 *
 * <p>Class invariants, verified by {@link #checkInvariants()}:
 * <ul>
 *   <li>{@code size} equals the number of nodes reachable from {@code head}.</li>
 *   <li>If the list is empty, {@code head == null} and {@code tail == null}.</li>
 *   <li>If the list is non-empty, {@code head.prev == null}, {@code tail.next == null},
 *       and {@code tail} is the last node.</li>
 *   <li>For every node {@code x} that has a successor, {@code x.next.prev == x}.</li>
 *   <li>No node stores a {@code null} element.</li>
 * </ul>
 *
 * @param <E> the type of the elements in the list
 */
public class DoublyLinkedList<E> {

    // =====================================================================
    // PROVIDED CODE - DO NOT MODIFY. The grader depends on it.
    // =====================================================================

    /** A node in a doubly linked list. */
    private static class Node<E> {
        E element;
        Node<E> prev;
        Node<E> next;

        Node(E element, Node<E> prev, Node<E> next) {
            this.element = element;
            this.prev = prev;
            this.next = next;
        }
    }

    private Node<E> head;   // first node, or null if the list is empty
    private Node<E> tail;   // last node, or null if the list is empty
    private int size;       // number of elements in the list

    /** Creates an empty list. */
    public DoublyLinkedList() {
        head = null;
        tail = null;
        size = 0;
    }

    /** Returns the number of elements in the list. */
    public int size() {
        return size;
    }

    /** Returns true if the list contains no elements. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Returns true if the list contains an element equal to e. Relies on your indexOf. */
    public boolean contains(E e) {
        return indexOf(e) != -1;
    }

    /** Removes every element from the list. */
    public void clear() {
        head = null;
        tail = null;
        size = 0;
    }

    /** Returns the elements from head to tail, formatted like "[a, b, c]" ("[]" if empty). */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("[");
        Node<E> cur = head;
        int count = 0;
        while (cur != null && count <= size) {   // bounded, so a corrupted list cannot loop forever
            if (count > 0) {
                sb.append(", ");
            }
            sb.append(cur.element);
            cur = cur.next;
            count++;
        }
        if (cur != null) {
            sb.append(", ...");                   // more nodes than size says: the list is corrupted
        }
        return sb.append("]").toString();
    }

    /**
     * Returns the elements from tail to head, found by following prev links, formatted like
     * "[c, b, a]". A wrong result here means some prev link is wrong.
     */
    public String toReverseString() {
        StringBuilder sb = new StringBuilder("[");
        Node<E> cur = tail;
        int count = 0;
        while (cur != null && count <= size) {
            if (count > 0) {
                sb.append(", ");
            }
            sb.append(cur.element);
            cur = cur.prev;
            count++;
        }
        if (cur != null) {
            sb.append(", ...");
        }
        return sb.append("]").toString();
    }

    /**
     * Verifies the class invariants and throws an IllegalStateException that describes the
     * first violation found. The grader calls this after operations; call it in your own tests too.
     */
    void checkInvariants() {
        if (size < 0) {
            throw new IllegalStateException("size is negative: " + size);
        }
        if (size == 0) {
            if (head != null || tail != null) {
                throw new IllegalStateException("size is 0 but head or tail is not null");
            }
            return;
        }
        if (head == null || tail == null) {
            throw new IllegalStateException("size is " + size + " but head or tail is null");
        }
        if (head.prev != null) {
            throw new IllegalStateException("head.prev is not null");
        }
        Node<E> cur = head;
        for (int i = 0; i < size; i++) {
            if (cur == null) {
                throw new IllegalStateException("size is " + size + " but only " + i
                        + " node(s) are reachable from head");
            }
            if (cur.element == null) {
                throw new IllegalStateException("null element stored at index " + i);
            }
            if (cur.next != null && cur.next.prev != cur) {
                throw new IllegalStateException("broken prev link: the node after index " + i
                        + " does not point back to it");
            }
            if (i == size - 1 && cur != tail) {
                throw new IllegalStateException("tail does not refer to the last node");
            }
            cur = cur.next;
        }
        if (cur != null) {
            throw new IllegalStateException("more than " + size + " node(s) are reachable from head"
                    + " (tail.next is not null, or the list has a cycle)");
        }
    }

    // =====================================================================
    // REFERENCE SOLUTION
    // =====================================================================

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

    // ---- private helpers --------------------------------------------------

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

    /** Inserts e immediately before {@code successor}. Requires successor != null. */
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
}
