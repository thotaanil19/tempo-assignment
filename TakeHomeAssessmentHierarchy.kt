import kotlin.test.*

// The task:
// 1. Read and understand the Hierarchy data structure described in this file.
// 2. Implement filter() function.
// 3. Implement more test cases.
//
// When assessing the submission, we will pay attention to:
// - correctness, efficiency, and clarity of the code;
// - the test cases.

/**
 * A `Hierarchy` stores an arbitrary _forest_ (an ordered collection of ordered trees)
 * as an array of node IDs in the order of DFS traversal, combined with a parallel array of node depths.
 *
 * Parent-child relationships are identified by the position in the array and the associated depth.
 * Each tree root has depth 0, its children have depth 1 and follow it in the array, their children have depth 2 and follow them, etc.
 *
 * Example:
 * nodeIds: 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
 * depths:  0, 1, 2, 3, 1, 0, 1, 0, 1,  1,  2
 *
 * the forest can be visualized as follows:
 * 1
 * - 2
 * - - 3
 * - - - 4
 * - 5
 * 6
 * - 7
 * 8
 * - 9
 * - 10
 * - - 11
 *
 * Invariants on the depths array:
 * * Depth of the first element is 0.
 * * If the depth of a node is `D`, the depth of the next node in the array can be:
 *   * `D + 1` if the next node is a child of this node;
 *   * `D` if the next node is a sibling of this node;
 *   * `d < D` - in this case the next node is not related to this node.
 */
interface Hierarchy {
    /** The number of nodes in the hierarchy. */
    val size: Int

    /**
     * Returns the unique ID of the node identified by the hierarchy index. The depth for this node will be `depth(index)`.
     * @param index must be non-negative and less than [size]
     */
    fun nodeId(index: Int): Int

    /**
     * Returns the depth of the node identified by the hierarchy index. The unique ID for this node will be `nodeId(index)`.
     * @param index must be non-negative and less than [size]
     */
    fun depth(index: Int): Int

    fun formatString(): String {
        return (0 until size).joinToString(
            separator = ", ",
            prefix = "[",
            postfix = "]"
        ) { i -> "${nodeId(i)}:${depth(i)}" }
    }
}

/**
 * A node is present in the filtered hierarchy iff its node ID passes the predicate
 * and all of its ancestors pass it as well.
 */
fun Hierarchy.filter(nodeIdPredicate: (Int) -> Boolean): Hierarchy {
    if (size == 0) return ArrayBasedHierarchy(IntArray(0), IntArray(0))

    val resultIds = ArrayList<Int>()
    val resultDepths = ArrayList<Int>()

    val maxDepth = (0 until size).maxOf { depth(it) }
    // ancestorsOkAtDepth[d] means: node at original depth d on current path is kept
    val ancestorsOkAtDepth = BooleanArray(maxDepth + 1)

    for (i in 0 until size) {
        val d = depth(i)
        val id = nodeId(i)

        val parentOk = if (d == 0) true else ancestorsOkAtDepth[d - 1]
        val passes = parentOk && nodeIdPredicate(id)
        ancestorsOkAtDepth[d] = passes

        if (passes) {
            // New depth = number of kept ancestors with depth < d
            var newDepth = 0
            for (level in 0 until d) {
                if (ancestorsOkAtDepth[level]) newDepth++
            }
            resultIds.add(id)
            resultDepths.add(newDepth)
        }
    }

    return ArrayBasedHierarchy(
        resultIds.toIntArray(),
        resultDepths.toIntArray()
    )
}

class ArrayBasedHierarchy(
    private val myNodeIds: IntArray,
    private val myDepths: IntArray,
) : Hierarchy {
    override val size: Int = myDepths.size

    override fun nodeId(index: Int): Int = myNodeIds[index]

    override fun depth(index: Int): Int = myDepths[index]
}

// ---------------------- Tests ----------------------

class FilterTest {

    // Given sample from the assessment
    @Test
    fun testFilter_sampleFromSpec() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
            intArrayOf(0, 1, 2, 3, 1, 0, 1, 0, 1, 1, 2)
        )
        val filteredActual: Hierarchy = unfiltered.filter { nodeId -> nodeId % 3 != 0 }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 5, 8, 10, 11),
            intArrayOf(0, 1, 1, 0, 1, 2)
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun testFilter_emptyHierarchy() {
        val empty: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(),
            intArrayOf()
        )
        val filtered = empty.filter { true }
        assertEquals("[]", filtered.formatString())
    }

    @Test
    fun testFilter_allPass() {
        val h: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4),
            intArrayOf(0, 1, 2, 1)
        )
        val filtered = h.filter { true }
        assertEquals(h.formatString(), filtered.formatString())
    }

    @Test
    fun testFilter_onlyRootsPass() {
        val h: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4, 5, 6),
            intArrayOf(0, 1, 1, 0, 1, 1) // two roots: 1 and 4
        )
        val filtered = h.filter { id -> id == 1 || id == 4 }
        val expected = ArrayBasedHierarchy(
            intArrayOf(1, 4),
            intArrayOf(0, 0)
        )
        assertEquals(expected.formatString(), filtered.formatString())
    }

    // Fixed: make 4 truly a descendant of 2, so the whole subtree under 2 is removed
    @Test
    fun testFilter_ancestorFailsDropsSubtree() {
        val h: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4, 5),
            intArrayOf(0, 1, 2, 2, 1)
        )
        /*
         * 1
         * - 2
         * - - 3
         * - - 4
         * - 5
         */
        val filtered = h.filter { id -> id != 2 }
        val expected = ArrayBasedHierarchy(
            intArrayOf(1, 5),
            intArrayOf(0, 1)
        )
        assertEquals(expected.formatString(), filtered.formatString())
    }

    @Test
    fun testFilter_multipleRootsMixed() {
        val h: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(10, 11, 12, 20, 21, 22, 23),
            intArrayOf(0, 1, 2, 0, 1, 2, 1)
        )
        /*
         * 10
         * - 11
         * - - 12
         * 20
         * - 21
         * - - 22
         * - 23
         */

        // Keep only even IDs
        val filtered = h.filter { id -> id % 2 == 0 }

        // 10 passes, 11 fails => 11 and 12 are gone.
        // 20 passes, 21 fails => 21 and 22 are gone; 23 is odd => gone.
        // Result: just roots 10 and 20 at depth 0.
        val expected = ArrayBasedHierarchy(
            intArrayOf(10, 20),
            intArrayOf(0, 0)
        )
        assertEquals(expected.formatString(), filtered.formatString())
    }
}

// Optional main to run without a test runner
fun main() {
    val test = FilterTest()
    test.testFilter_sampleFromSpec()
    test.testFilter_emptyHierarchy()
    test.testFilter_allPass()
    test.testFilter_onlyRootsPass()
    test.testFilter_ancestorFailsDropsSubtree()
    test.testFilter_multipleRootsMixed()
    println("All tests passed")
}