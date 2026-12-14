package com.mirac.zikirmatik

import com.mirac.zikirmatik.data.ZikirAppState
import com.mirac.zikirmatik.data.ZikirItem
import com.mirac.zikirmatik.data.ZikirJsonSerializer
import com.mirac.zikirmatik.data.ZikirRepository
import com.mirac.zikirmatik.data.ZikirStateManager
import com.mirac.zikirmatik.data.ZikirTextSanitizer
import com.mirac.zikirmatik.overlay.MultiTapDetector
import com.mirac.zikirmatik.ui.CurvedRingTextHelper
import com.mirac.zikirmatik.ui.ZikirViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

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
        assertEquals(7L, vm.state.value.totalCount)
    }

    @Test
    fun curvedRingTextHelperSplitsAndSlicesSafely() {
        val longDua = "Allahümme salli alâ seyyidinâ Muhammedin ve alâ âli seyyidinâ Muhammed"
        val (first, second) = CurvedRingTextHelper.splitIntoTwoRings(longDua)
        assertTrue(first.isNotEmpty())
        assertTrue(second.isNotEmpty())
        assertEquals(longDua, "$first $second")

        // Continuous ticker slice test across arbitrary scroll offsets
        val tokens = CurvedRingTextHelper.tokenizeCodePoints("Sübhanallah 📿 ")
        val widths = FloatArray(tokens.size) { 10f }
        for (offset in listOf(0f, 0.1f, 5f, 9.9f, 10f, 10.1f, 145.7f, 999f)) {
            val slice = CurvedRingTextHelper.computeTickerSlice(
                tokens = tokens,
                tokenWidths = widths,
                scrollPx = offset,
                maxVisiblePx = 65f
            )
            assertTrue(slice.leadOffsetPx >= 0f)
            assertTrue(slice.text.isNotEmpty())
        }
    }

    @Test
    fun integerOverflowIsPreventedForCountAndTotalCount() {
        val manyItems = (1..30).map { idx ->
            ZikirItem(id = "item_$idx", title = "Zikir $idx", count = ZikirAppState.MAX_COUNT, target = 33)
        }
        val state = ZikirAppState(items = manyItems, activeId = "item_1")
        val repo = FakeZikirRepository(state)
        val vm = ZikirViewModel(repo)

        // Total across 30 items exceeds Int.MAX_VALUE (2,999,999,970 > 2,147,483,647)
        assertEquals(30L * ZikirAppState.MAX_COUNT.toLong(), vm.state.value.totalCount)
        assertTrue(vm.state.value.totalCount > Int.MAX_VALUE.toLong())

        // Incrementing at MAX_COUNT clamps safely instead of wrapping negative or resetting
        assertFalse(vm.increment(100))
        assertEquals(ZikirAppState.MAX_COUNT, vm.state.value.activeItem.count)

        // Huge step increment also clamps safely
        vm.setExactCount(ZikirAppState.MAX_COUNT - 5)
        vm.increment(Int.MAX_VALUE)
        assertEquals(ZikirAppState.MAX_COUNT, vm.state.value.activeItem.count)
    }

    @Test
    fun oversizedPasteAndSurrogatePairsAreSanitizedSafely() {
        val builder = StringBuilder()
        repeat(499) { builder.append('A') }
        builder.append('\u0000') // null byte injection
        builder.append("📿") // surrogate pair straddling the 500th code point
        repeat(50_000) { builder.append('B') }

        val sanitized = ZikirTextSanitizer.sanitizeTitle(builder.toString())
        assertEquals(ZikirAppState.MAX_TITLE_CODE_POINTS, sanitized.codePointCount(0, sanitized.length))
        assertFalse(sanitized.contains('\u0000'))
        assertTrue(sanitized.endsWith("📿"))
        // Verify no orphaned UTF-16 surrogates exist
        for (i in sanitized.indices) {
            val ch = sanitized[i]
            if (Character.isHighSurrogate(ch)) {
                assertTrue(i + 1 < sanitized.length && Character.isLowSurrogate(sanitized[i + 1]))
            }
            if (Character.isLowSurrogate(ch)) {
                assertTrue(i - 1 >= 0 && Character.isHighSurrogate(sanitized[i - 1]))
            }
        }
    }

    @Test
    fun maliciousAndCorruptedJsonIsHandledGracefully() {
        // 1. Duplicate IDs, negative count, huge 64-bit count, > MAX_ITEMS entries
        val itemsJson = (1..250).joinToString(",") { i ->
            val id = if (i <= 2) "\"dup_id\"" else "\"id_$i\""
            val count = when (i) {
                1 -> "-500"
                2 -> "99999999999999"
                else -> "$i"
            }
            """{"id":$id,"title":"Zikir $i","count":$count,"target":33}"""
        }
        val payload = """{"activeId":"dup_id","items":[$itemsJson]}"""
        val parsed = ZikirJsonSerializer.deserialize(payload)

        assertTrue(parsed.items.size <= ZikirAppState.MAX_ITEMS)
        assertEquals(parsed.items.size, parsed.items.map { it.id }.distinct().size)
        assertEquals(0, parsed.items[0].count)
        assertEquals(ZikirAppState.MAX_COUNT, parsed.items[1].count)

        // 2. Malformed JSON falls back gracefully via repository
        var threw = false
        try {
            ZikirJsonSerializer.deserialize("{bad_json")
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun concurrentIncrementsNeverLoseCounts() {
        val repo = FakeZikirRepository()
        val vm = ZikirViewModel(repo)

        val threadCount = 16
        val perThread = 250
        val pool = Executors.newFixedThreadPool(threadCount)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threadCount)

        repeat(threadCount) {
            pool.submit {
                startGate.await()
                repeat(perThread) {
                    vm.increment(1)
                }
                doneGate.countDown()
            }
        }

        startGate.countDown()
        assertTrue(doneGate.await(15, TimeUnit.SECONDS))
        pool.shutdown()

        assertEquals(threadCount * perThread, vm.state.value.activeItem.count)
        assertEquals(threadCount * perThread, repo.loadState().activeItem.count)
    }

    @Test
    fun sharedStateManagerSyncsMainUiAndSidebarLive() {
        val stateManager = ZikirStateManager(FakeZikirRepository())
        val vm = ZikirViewModel(stateManager)

        assertFalse(vm.isSidebarRunning.value)
        stateManager.setSidebarRunning(true)
        assertTrue(vm.isSidebarRunning.value)

        // Simulate 3 taps on the floating sidebar while browsing another app
        stateManager.increment(1)
        stateManager.increment(1)
        stateManager.increment(1)
        assertEquals(3, vm.state.value.activeItem.count)

        // Simulate 1 decrement tap on the floating sidebar
        assertTrue(stateManager.decrement(1))
        assertEquals(2, vm.state.value.activeItem.count)

        // Simulate editing zikir title in main UI -> reflected in shared stateManager immediately
        vm.updateActiveZikirTitle("Hasbünallah")
        assertEquals("Hasbünallah", stateManager.state.value.activeItem.title)
    }

    @Test
    fun multiTapDetectorTriggersOnDoubleOrTripleTapWithoutDuplicateLaunches() {
        val detector = MultiTapDetector(windowMs = 420L, cooldownMs = 600L)

        // Single tap right after boot -> false
        assertFalse(detector.onTap(0L))

        // Slow second tap (> 420ms) -> false
        assertFalse(detector.onTap(500L))

        // Rapid 2nd tap (250ms <= 420ms) -> true
        assertTrue(detector.onTap(750L))

        // Rapid 3rd tap (130ms < 600ms cooldown) -> false (no duplicate launch)
        assertFalse(detector.onTap(880L))

        // Next pair after cooldown -> first false, second true
        assertFalse(detector.onTap(1600L))
        assertTrue(detector.onTap(1900L))
    }
}
