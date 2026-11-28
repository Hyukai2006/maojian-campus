package com.fengkao.timetable.ui.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.glass.liquidGlassSurface
import com.fengkao.timetable.ui.theme.appBackground
import com.fengkao.timetable.ui.xuexitong.NoticeCenterSheet
import com.fengkao.timetable.ui.xuexitong.XuexitongLauncher
import com.fengkao.timetable.ui.xuexitong.XuexitongViewModel
import androidx.compose.ui.platform.LocalContext

/**
 * 底部导航「通知」页：直接复用课程页的通知中心，作为全屏页展示。
 * 数据与课程页那张卡片完全同源，已读/归档状态共享，不额外请求。
 */
@Composable
fun NoticePage(
    xuexitongModel: XuexitongViewModel,
    mainModel: MainViewModel,
) {
    val xuexitong by xuexitongModel.state.collectAsStateWithLifecycle()
    val mainState by mainModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val courses = mainState.schedule?.courses.orEmpty()
    val nowMillis = remember { System.currentTimeMillis() }

    // 进入通知页时静默刷新一次（后台不打扰用户，失败静默）
    var refreshedOnce by remember { mutableStateOf(false) }
    LaunchedEffect(xuexitong.loggedIn) {
        if (xuexitong.loggedIn && !refreshedOnce) {
            refreshedOnce = true
            xuexitongModel.refresh()
        }
    }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        NoticeCenterSheet(
            notices = xuexitong.notices,
            locallyReadIds = xuexitong.locallyReadIds,
            archivedIds = xuexitong.archivedIds,
            doneTaskKeys = xuexitong.doneTaskKeys,
            unreadCount = xuexitong.unreadCount,
            lastFetchAt = xuexitong.lastFetchAt,
            loggedIn = xuexitong.loggedIn,
            sessionExpired = xuexitong.sessionExpired,
            busy = xuexitong.busy,
            courses = courses,
            onDismiss = {},
            onRefresh = { xuexitongModel.refresh() },
            onMarkAllRead = { xuexitongModel.markAllRead() },
            onMarkRead = xuexitongModel::markRead,
            onArchive = xuexitongModel::archive,
            onUnarchive = xuexitongModel::unarchive,
            onArchiveRead = { xuexitongModel.archiveRead() },
            onTaskDone = { key, done -> xuexitongModel.setTaskDone(key, done) },
            onConnect = { },
            onOpenChaoxing = { XuexitongLauncher.open(context) },
            now = nowMillis,
            onApplyChange = { },
            asPage = true,
        )
    }
}
