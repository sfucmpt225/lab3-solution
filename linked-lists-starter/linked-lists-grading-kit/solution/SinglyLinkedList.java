import java.util.NoSuchElementException;

/**
 * A generic singly linked list that keeps references to its first node (head)
 * and its last node (tail).
 *
 * <p>Class invariants, verified by {@link #checkInvariants()}:
 * <ul>
 *   <li>{@code size} equals the number of nodes reachable from {@code head}.</li>
 *   <li>If the list is empty, {@code head == null} and {@code tail == null}.</li>
 *   <li>If the list is non-empty, {@code tail} is the last node and {@code tail.next == null}.</li>
 *   <li>No node stores a {@code null} element.</li>
 * </ul>
 *
 * @param <E> the type of the elements in the list
 */
public class SinglyLinkedList<E> {

    // =====================================================================
    // PROVIDED CODE - DO NOT MODIFY. The grader depends on it.
    // =====================================================================

    /** A node in a singly linked list. */
    private static class Node<E> {
        E element;
        Node<E> next;

        Node(E element, Node<E> next) {
            this.element = element;
            this.next = next;
        }
    }

    private Node<E> head;   // first node, or null if the list is empty
    private Node<E> tail;   // last node, or null if the list is empty
    private int size;       // number of elements in the list

    /** Creates an empty list. */
    public SinglyLinkedList() {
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
        Node<E> cur = head;
        for (int i = 0; i < size; i++) {
            if (cur == null) {
                throw new IllegalStateException("size is " + size + " but only " + i
                        + " node(s) are reachable from head");
            }
            if (cur.element == null) {
                throw new IllegalStateException("null element stored at index " + i);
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

    // ---- private helpers --------------------------------------------------

    /** Returns the node at index. Requires 0 <= index < size. */
    private Node<E> nodeAt(int index) {
        Node<E> cur = head;
        for (int i = 0; i < index; i++) {
            cur = cur.next;
        }
        return cur;
    }

    /** Unlinks the node after {@code before} and returns its element. Requires before.next != null. */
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
}
