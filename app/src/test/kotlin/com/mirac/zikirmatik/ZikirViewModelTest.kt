package com.mirac.zikirmatik

import com.mirac.zikirmatik.data.ZikirAppState
import com.mirac.zikirmatik.data.ZikirRepository
import com.mirac.zikirmatik.ui.ZikirViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeZikirRepository(
    private var stored: ZikirAppState = ZikirAppState()
) : ZikirRepository {
    override fun loadState(): ZikirAppState = stored
    override fun saveState(state: ZikirAppState) {
        stored = state
    }
}

class ZikirViewModelTest {

    @Test
    fun writeZikirAndIncrementDecrementWorksCorrectly() {
        val repo = FakeZikirRepository()
        val vm = ZikirViewModel(repo)

        vm.updateActiveZikirTitle("Lâ havle velâ kuvvete illâ billâh")
        assertEquals("Lâ havle velâ kuvvete illâ billâh", vm.state.value.activeItem.title)

        // Increment 3 times
        assertFalse(vm.increment())
        assertFalse(vm.increment())
        assertFalse(vm.increment())
        assertEquals(3, vm.state.value.activeItem.count)

        // Decrement once -> 2
        assertTrue(vm.decrement())
        assertEquals(2, vm.state.value.activeItem.count)

        // Reset -> 0, decrement at 0 should stay 0
        vm.resetActiveCount()
        assertEquals(0, vm.state.value.activeItem.count)
        assertFalse(vm.decrement())
        assertEquals(0, vm.state.value.activeItem.count)

        // Persistence check
        assertEquals("Lâ havle velâ kuvvete illâ billâh", repo.loadState().activeItem.title)
    }

    @Test
    fun targetMilestoneTriggersAtMultiplesOfTarget() {
        val repo = FakeZikirRepository()
        val vm = ZikirViewModel(repo)

        vm.setTarget(3)
        assertFalse(vm.increment()) // 1
        assertFalse(vm.increment()) // 2
        assertTrue(vm.increment())  // 3 -> milestone!
        assertFalse(vm.increment()) // 4
    }

    @Test
    fun switchingBetweenZikirsPreservesIndividualCounts() {
        val repo = FakeZikirRepository()
        val vm = ZikirViewModel(repo)

        val firstId = vm.state.value.activeItem.id
        vm.increment(5)
        assertEquals(5, vm.state.value.activeItem.count)

        vm.addNewZikir("Salavat-ı Şerife", target = 100)
        assertEquals("Salavat-ı Şerife", vm.state.value.activeItem.title)
        assertEquals(0, vm.state.value.activeItem.count)
        vm.increment(2)
        assertEquals(2, vm.state.value.activeItem.count)

        // Switch back to first zikir
        vm.selectZikir(firstId)
        assertEquals(5, vm.state.value.activeItem.count)
        assertEquals(7, vm.state.value.totalCount)
    }

    @Test
    fun curvedRingTextHelperSplitsAndSlicesSafely() {
        val longDua = "Allahümme salli alâ seyyidinâ Muhammedin ve alâ âli seyyidinâ Muhammed"
        val (first, second) = com.mirac.zikirmatik.ui.CurvedRingTextHelper.splitIntoTwoRings(longDua)
        assertTrue(first.isNotEmpty())
        assertTrue(second.isNotEmpty())
        assertEquals(longDua, "$first $second")

        // Continuous ticker slice test across arbitrary scroll offsets
        val tokens = com.mirac.zikirmatik.ui.CurvedRingTextHelper.tokenizeCodePoints("Sübhanallah 📿 ")
        val widths = FloatArray(tokens.size) { 10f }
        for (offset in listOf(0f, 0.1f, 5f, 9.9f, 10f, 10.1f, 145.7f, 999f)) {
            val slice = com.mirac.zikirmatik.ui.CurvedRingTextHelper.computeTickerSlice(
                tokens = tokens,
                tokenWidths = widths,
                scrollPx = offset,
                maxVisiblePx = 65f
            )
            assertTrue(slice.leadOffsetPx >= 0f)
            assertTrue(slice.text.isNotEmpty())
        }
    }
}
