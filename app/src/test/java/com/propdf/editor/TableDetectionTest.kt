package com.propdf.editor

import com.propdf.editor.ui.viewer.TableGraphicBox
import com.propdf.editor.ui.viewer.TableLayoutBlock
import com.propdf.editor.ui.viewer.detectTablesFromLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableDetectionTest {

    @Test
    fun bulletListIsNotDetectedAsTable() {
        val blocks = listOf(
            TableLayoutBlock(0, 0.08f, 0.20f, 0.095f, 0.215f, "•"),
            TableLayoutBlock(1, 0.11f, 0.20f, 0.90f, 0.230f, "Two Pointers & Sliding Window: Used on linear sequences."),
            TableLayoutBlock(2, 0.08f, 0.245f, 0.095f, 0.260f, "•"),
            TableLayoutBlock(3, 0.11f, 0.245f, 0.90f, 0.275f, "Breadth-First Search & Depth-First Search: Tree and graph traversal."),
            TableLayoutBlock(4, 0.08f, 0.290f, 0.095f, 0.305f, "•"),
            TableLayoutBlock(5, 0.11f, 0.290f, 0.90f, 0.320f, "Dynamic Programming: Breaks complex problems into overlapping subproblems.")
        )
        val detected = detectTablesFromLayout(blocks)
        assertTrue(detected.isEmpty())
    }

    @Test
    fun twoByTwoCardGridIsNotDetectedAsTable() {
        val blocks = listOf(
            TableLayoutBlock(0, 0.09f, 0.35f, 0.30f, 0.368f, "Singleton Pattern (Creational)"),
            TableLayoutBlock(1, 0.52f, 0.35f, 0.76f, 0.368f, "Factory Method (Creational)"),
            TableLayoutBlock(2, 0.09f, 0.372f, 0.47f, 0.422f, "Ensures a class has only one instance while providing a global access point to it."),
            TableLayoutBlock(3, 0.52f, 0.372f, 0.90f, 0.422f, "Defines an interface for creating objects, but lets subclasses decide which class."),
            TableLayoutBlock(4, 0.09f, 0.440f, 0.32f, 0.458f, "Observer Pattern (Behavioral)"),
            TableLayoutBlock(5, 0.52f, 0.440f, 0.76f, 0.458f, "Strategy Pattern (Behavioral)"),
            TableLayoutBlock(6, 0.09f, 0.462f, 0.47f, 0.512f, "Defines a one-to-many dependency so that when one object changes state, dependents update."),
            TableLayoutBlock(7, 0.52f, 0.462f, 0.90f, 0.512f, "Enables selecting an algorithm's behavior at runtime by encapsulating algorithms.")
        )
        val cardBoxes = listOf(
            TableGraphicBox(0.08f, 0.34f, 0.49f, 0.43f),
            TableGraphicBox(0.51f, 0.34f, 0.92f, 0.43f),
            TableGraphicBox(0.08f, 0.435f, 0.49f, 0.52f),
            TableGraphicBox(0.51f, 0.435f, 0.92f, 0.52f)
        )
        assertTrue(detectTablesFromLayout(blocks, cardBoxes).isEmpty())
        assertTrue(detectTablesFromLayout(blocks, emptyList()).isEmpty())
    }

    @Test
    fun twoColumnTableWithNormalPaddingIsDetected() {
        val blocks = listOf(
            TableLayoutBlock(0, 0.09f, 0.55f, 0.22f, 0.566f, "Focus Area"),
            TableLayoutBlock(1, 0.31f, 0.55f, 0.46f, 0.566f, "Verification Action"),
            TableLayoutBlock(2, 0.09f, 0.598f, 0.20f, 0.614f, "Correctness"),
            TableLayoutBlock(3, 0.31f, 0.598f, 0.85f, 0.614f, "Verify boundary conditions, off-by-one errors, and memory usage."),
            TableLayoutBlock(4, 0.09f, 0.646f, 0.18f, 0.662f, "Security"),
            TableLayoutBlock(5, 0.31f, 0.646f, 0.85f, 0.662f, "Check for unvalidated inputs, SQL injections, and exposed endpoints."),
            TableLayoutBlock(6, 0.09f, 0.694f, 0.21f, 0.710f, "Performance"),
            TableLayoutBlock(7, 0.31f, 0.694f, 0.85f, 0.710f, "Identify unintended nested loops, memory leaks, and missing indexes.")
        )
        val graphics = listOf(
            TableGraphicBox(0.08f, 0.542f, 0.92f, 0.574f)
        )
        val detected = detectTablesFromLayout(blocks, graphics)
        assertEquals(1, detected.size)
        assertEquals(4, detected.first().rows.size)
        assertEquals(2, detected.first().rows.first().size)
    }

    @Test
    fun wrappedCellsStayInTableWithFourColumns() {
        val blocks = listOf(
            TableLayoutBlock(0, 0.09f, 0.55f, 0.28f, 0.566f, "Data Structure"),
            TableLayoutBlock(1, 0.32f, 0.55f, 0.48f, 0.566f, "Access / Search"),
            TableLayoutBlock(2, 0.52f, 0.55f, 0.70f, 0.566f, "Insertion / Deletion"),
            TableLayoutBlock(3, 0.76f, 0.55f, 0.90f, 0.566f, "Space"),
            TableLayoutBlock(4, 0.09f, 0.585f, 0.26f, 0.601f, "Linked List"),
            TableLayoutBlock(5, 0.32f, 0.585f, 0.48f, 0.601f, "O(n) Access"),
            TableLayoutBlock(6, 0.52f, 0.585f, 0.69f, 0.601f, "O(1)"),
            TableLayoutBlock(7, 0.76f, 0.585f, 0.82f, 0.601f, "O(n)"),
            TableLayoutBlock(8, 0.09f, 0.620f, 0.27f, 0.652f, "Binary Search Tree (Balanced)"),
            TableLayoutBlock(9, 0.32f, 0.628f, 0.42f, 0.644f, "O(log n)"),
            TableLayoutBlock(10, 0.52f, 0.628f, 0.62f, 0.644f, "O(log n)"),
            TableLayoutBlock(11, 0.76f, 0.628f, 0.82f, 0.644f, "O(n)"),
            TableLayoutBlock(12, 0.09f, 0.672f, 0.27f, 0.688f, "QuickSort / MergeSort"),
            TableLayoutBlock(13, 0.32f, 0.672f, 0.46f, 0.688f, "O(n log n)"),
            TableLayoutBlock(14, 0.52f, 0.672f, 0.58f, 0.688f, "N/A"),
            TableLayoutBlock(15, 0.76f, 0.666f, 0.89f, 0.696f, "O(log n) / O(n) Space")
        )
        val detected = detectTablesFromLayout(blocks)
        assertEquals(1, detected.size)
        assertEquals(4, detected.first().rows.size)
    }

    @Test
    fun twoColumnTableWithMergedDataRowsIsDetectedWhenHeaderGraphicExists() {
        val blocks = listOf(
            TableLayoutBlock(0, 0.09f, 0.55f, 0.22f, 0.566f, "Focus Area"),
            TableLayoutBlock(1, 0.31f, 0.55f, 0.46f, 0.566f, "Verification Action"),
            TableLayoutBlock(2, 0.09f, 0.590f, 0.21f, 0.700f, "Correctness\nSecurity\nPerformance\nMaintainability"),
            TableLayoutBlock(3, 0.31f, 0.590f, 0.85f, 0.700f, "Verify boundary conditions.\nCheck for unvalidated inputs.\nIdentify nested loops.\nEnsure team style guides.")
        )
        val graphics = listOf(
            TableGraphicBox(0.08f, 0.542f, 0.92f, 0.574f)
        )
        val detected = detectTablesFromLayout(blocks, graphics)
        assertEquals(1, detected.size)
        assertEquals(2, detected.first().rows.size)
        assertEquals(2, detected.first().rows.first().size)
    }
}
