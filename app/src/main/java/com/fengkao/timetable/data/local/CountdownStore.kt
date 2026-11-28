package com.fengkao.timetable.data.local

import android.content.Context
import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.data.model.CountdownDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * 倒数日期的本地持久化。
 *
 * 与 [CourseNoteStore] 同一套做法：一个 JSON 文件、`ignoreUnknownKeys`、
 * 所有读写在 [Dispatchers.IO] 上执行。规模是几十条，不需要数据库。
 *
 * 文件：`files/countdown_dates.json`
 */
class CountdownStore(context: Context) {

    private val appContext = context.applicationContext
    private val file: File = File(appContext.filesDir, "countdown_dates.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(CountdownDate.serializer())

    /** 读全部；文件不存在时先写入预置项，保证首装就有内容可编辑 */
    suspend fun all(): List<CountdownDate> = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            val presets = CountdownCalc.presets()
            write(presets)
            return@withContext presets
        }
        runCatching { json.decodeFromString(serializer, file.readText()) }
            .getOrDefault(emptyList())
    }

    /** 同步读（供桌面 Widget 在后台线程使用，避免每次都要 suspend 上下文） */
    fun allBlocking(): List<CountdownDate> = runCatching {
        if (!file.exists()) return emptyList()
        json.decodeFromString(serializer, file.readText())
    }.getOrDefault(emptyList())

    suspend fun save(items: List<CountdownDate>) = withContext(Dispatchers.IO) {
        write(items)
    }

    /** 新增或按 id 更新 */
    suspend fun upsert(item: CountdownDate) = withContext(Dispatchers.IO) {
        val next = allBlocking().toMutableList()
        val index = next.indexOfFirst { it.id == item.id }
        if (index >= 0) next[index] = item else next += item
        write(next)
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        write(allBlocking().filterNot { it.id == id })
    }

    /** 切换「置顶」；同一时刻只保留一个置顶项，避免语义歧义 */
    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        val next = allBlocking().map {
            when {
                it.id == id -> it.copy(pinned = pinned, updatedAt = System.currentTimeMillis())
                pinned -> it.copy(pinned = false)   // 互斥：其它项取消置顶
                else -> it
            }
        }
        write(next)
    }

    /** 生成新项 id */
    fun newId(): String = "cd_${UUID.randomUUID()}"

    private fun write(items: List<CountdownDate>) {
        runCatching { file.writeText(json.encodeToString(serializer, items)) }
    }
}
