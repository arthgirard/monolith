package com.monolith.app.ui.computers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.monolith.app.domain.model.Computer
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.service.FakeComputersRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LinkComputerViewModelTest {

    private val existing = Computer("old", "Firefox on Mac", 1, null, null, false, false)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open(repo: FakeComputersRepository): Pair<ViewModelStore, LinkComputerViewModel> {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LinkComputerViewModel(repo) { testScheduler.currentTime } as T
        }
        val vm = ViewModelProvider(store, factory)[LinkComputerViewModel::class.java]
        runCurrent()
        return store to vm
    }

    private fun repo() = FakeComputersRepository(linked = true).apply {
        computers.value = listOf(existing)
        newCodeResult = LeaderboardResult.Ok(com.monolith.app.domain.repository.LinkCode("K7Q4M2XP", 0))
    }

    @Test
    fun `the code is split in two to read off`() = runTest {
        val (_, vm) = open(repo())

        assertEquals("K7Q4 M2XP", vm.uiState.value.code)
        assertEquals(600, vm.uiState.value.secondsLeft)
    }

    @Test
    fun `the countdown runs out and polling stops`() = runTest {
        val repo = repo()
        val (_, vm) = open(repo)

        advanceTimeBy(10 * 60_000L + 1_000)
        runCurrent()
        assertEquals(0, vm.uiState.value.secondsLeft)
        val polls = repo.refreshCount
        assertEquals(true, polls in 190..210)

        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(polls, repo.refreshCount)
    }

    @Test
    fun `a new code starts the count again`() = runTest {
        val (_, vm) = open(repo())
        advanceTimeBy(10 * 60_000L + 1_000)
        runCurrent()

        vm.newCode()
        runCurrent()

        assertEquals(600, vm.uiState.value.secondsLeft)
    }

    @Test
    fun `leaving stops the polling`() = runTest {
        val repo = repo()
        val (store, _) = open(repo)
        advanceTimeBy(6_500)
        runCurrent()
        val polls = repo.refreshCount

        store.clear()
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(polls, repo.refreshCount)
    }

    @Test
    fun `a computer that wasn't there before is the one that linked`() = runTest {
        val repo = repo()
        val (_, vm) = open(repo)
        repo.onRefresh = { repo.computers.value = listOf(existing, Computer("new", "Chrome on Linux", 2, null, null, false, false)) }

        advanceTimeBy(3_500)
        runCurrent()

        assertEquals("Chrome on Linux", vm.uiState.value.linkedName)
    }

    @Test
    fun `too many computers shows as an error, with no code`() = runTest {
        val repo = repo().apply { newCodeResult = LeaderboardResult.Err(LeaderboardError.TOO_MANY_COMPUTERS) }
        val (_, vm) = open(repo)

        assertEquals(LeaderboardError.TOO_MANY_COMPUTERS, vm.uiState.value.error)
        assertNull(vm.uiState.value.code)
    }
}
