package com.monolith.app.ui.friends

import com.monolith.app.domain.model.BoardRow
import com.monolith.app.domain.model.GroupInfo
import com.monolith.app.domain.model.Identity
import com.monolith.app.domain.model.LeaderboardError
import com.monolith.app.domain.model.LeaderboardResult
import com.monolith.app.domain.model.ShareSettings
import com.monolith.app.domain.model.StoneColor
import com.monolith.app.domain.usecase.FakeAppRepository
import com.monolith.app.domain.usecase.FakeBlockRepository
import com.monolith.app.domain.usecase.FakeLeaderboardRepository
import com.monolith.app.domain.usecase.SyncLeaderboardUseCase
import com.monolith.app.service.LeaderboardSyncer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StoneColorPickTest {

    private val share = ShareSettings(saved = true, streak = true, pauses = true, apps = true)
    private fun group(id: String) = GroupInfo(id, "ABCDEFGH", null, 2, listOf("Sam"), share)
    private fun row(name: String, isMe: Boolean, color: StoneColor = StoneColor.PEARL) =
        BoardRow(name, isMe, null, null, false, null, null, null, null, color = color)

    private val repo = FakeLeaderboardRepository(Identity("tok", "Ana", listOf(group("g1"), group("g2")))).apply {
        boardRows = listOf(row("Ana", isMe = true), row("Sam", isMe = false, color = StoneColor.MINT))
    }
    private val store = ViewModelStore()

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open(): FriendsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val blocks = FakeBlockRepository()
        val apps = FakeAppRepository()
        val syncer = LeaderboardSyncer(blocks, apps, repo, SyncLeaderboardUseCase(blocks, repo, apps)) { }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = FriendsViewModel(repo, syncer) as T
        }
        return ViewModelProvider(store, factory)[FriendsViewModel::class.java].also { runCurrent() }
    }

    /** The view model ticks once a second for ever: clear it, or the test never ends. */
    private fun close() = store.clear()

    @Test
    fun `a pick shows before the server has it, and stays once it does`() = runTest {
        val vm = open()
        val answer = CompletableDeferred<LeaderboardResult<Unit>>()
        repo.onColor = { answer.await() }

        vm.pickColor(StoneColor.VIOLET)
        runCurrent()
        assertEquals(listOf(StoneColor.VIOLET, StoneColor.MINT), vm.uiState.value.board.map { it.color })

        repo.boardRows = repo.boardRows.withMyColor(StoneColor.VIOLET)
        answer.complete(LeaderboardResult.Ok(Unit))
        runCurrent()
        assertEquals(StoneColor.VIOLET, vm.uiState.value.myColor)
        assertNull(vm.uiState.value.pickedColor)
        assertEquals(listOf("g1" to StoneColor.VIOLET), repo.savedColors)
        close()
    }

    @Test
    fun `a board that lands mid-save does not bring the old colour back`() = runTest {
        val vm = open()
        val answer = CompletableDeferred<LeaderboardResult<Unit>>()
        repo.onColor = { answer.await() }

        vm.pickColor(StoneColor.VIOLET)
        vm.refresh()
        runCurrent()

        assertEquals(StoneColor.VIOLET, vm.uiState.value.myColor)
        close()
    }

    @Test
    fun `of colours tried during a save, only the last is sent`() = runTest {
        val vm = open()
        val answer = CompletableDeferred<LeaderboardResult<Unit>>()
        repo.onColor = { answer.await() }

        vm.pickColor(StoneColor.VIOLET)
        runCurrent()
        vm.pickColor(StoneColor.SKY)
        vm.pickColor(StoneColor.LIME)
        answer.complete(LeaderboardResult.Ok(Unit))
        runCurrent()

        assertEquals(listOf(StoneColor.VIOLET, StoneColor.LIME), repo.savedColors.map { it.second })
        close()
    }

    @Test
    fun `a refused save goes back to the old colour and says why`() = runTest {
        val vm = open()
        repo.onColor = { LeaderboardResult.Err(LeaderboardError.NETWORK) }

        vm.pickColor(StoneColor.VIOLET)
        runCurrent()

        assertEquals(StoneColor.PEARL, vm.uiState.value.myColor)
        assertEquals(FriendsMessage.NETWORK, vm.uiState.value.message)
        close()
    }

    @Test
    fun `switching groups drops an unsaved pick and closes the picker`() = runTest {
        val vm = open()
        repo.onColor = { CompletableDeferred<LeaderboardResult<Unit>>().await() }
        vm.openSheet(FriendsSheet.COLOR)
        vm.pickColor(StoneColor.VIOLET)
        runCurrent()

        vm.selectGroup("g2")
        runCurrent()

        assertEquals(StoneColor.PEARL, vm.uiState.value.myColor)
        assertNull(vm.uiState.value.sheet)
        close()
    }

    @Test
    fun `picking the colour you have sends nothing`() = runTest {
        val vm = open()
        vm.pickColor(StoneColor.PEARL)
        runCurrent()
        assertEquals(emptyList<Pair<String, StoneColor>>(), repo.savedColors)
        close()
    }
}
