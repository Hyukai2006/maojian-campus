package com.fengkao.timetable.ui.countdown

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fengkao.timetable.TimetableApp
import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.data.model.CountdownDate
import com.fengkao.timetable.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 倒数日页面的 UI 状态 */
data class CountdownUiState(
    /** 已按「未来 → 未设置 → 过期」排好序 */
    val items: List<CountdownDate> = emptyList(),
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
)

/**
 * 倒数日：读写本地 JSON，任何增删改后立刻刷新桌面组件。
 *
 * 「今天」在每次 reload 时重新取：App 长期挂在后台跨天后，
 * 重新进入页面能得到正确的剩余天数。
 */
class CountdownViewModel(app: Application) : AndroidViewModel(app) {

    private val store get() = (getApplication() as TimetableApp).container.countdowns

    private val _state = MutableStateFlow(CountdownUiState())
    val state: StateFlow<CountdownUiState> = _state.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val today = LocalDate.now()
            val raw = runCatching { store.all() }.getOrDefault(emptyList())
            _state.value = CountdownUiState(
                items = CountdownCalc.sortForList(raw, today),
                loading = false,
                today = today,
            )
        }
    }

    /** 新增或更新。返回后自动刷新列表与桌面组件。 */
    fun save(item: CountdownDate) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val toSave = item.copy(
                title = item.title.trim(),
                note = item.note.trim(),
                updatedAt = now,
                createdAt = if (item.createdAt > 0) item.createdAt else now,
            )
            runCatching { store.upsert(toSave) }
            reloadInternal()
            refreshWidget()
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            runCatching { store.delete(id) }
            reloadInternal()
            refreshWidget()
        }
    }

    fun setPinned(id: String, pinned: Boolean) {
        viewModelScope.launch {
            runCatching { store.setPinned(id, pinned) }
            reloadInternal()
            refreshWidget()
        }
    }

    /** 生成新项 id（给编辑弹窗用） */
    fun newId(): String = store.newId()

    private suspend fun reloadInternal() {
        val today = LocalDate.now()
        val raw = runCatching { store.all() }.getOrDefault(emptyList())
        _state.value = CountdownUiState(
            items = CountdownCalc.sortForList(raw, today),
            loading = false,
            today = today,
        )
    }

    /** 数据变了立刻回写桌面组件（课表/倒数日一起刷新） */
    private fun refreshWidget() {
        runCatching { WidgetUpdater.requestUpdateAll(getApplication()) }
    }
}
