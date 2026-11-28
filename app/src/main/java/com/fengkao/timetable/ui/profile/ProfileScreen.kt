package com.fengkao.timetable.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.fengkao.timetable.SyncScheduler
import com.fengkao.timetable.data.TermCalculator
import com.fengkao.timetable.ui.MainViewModel
import com.fengkao.timetable.ui.discover.DiscoverScreen
import com.fengkao.timetable.ui.shower.ShowerViewModel
import com.fengkao.timetable.ui.water.WaterViewModel
import com.fengkao.timetable.ui.xuexitong.XuexitongAccountPage
import com.fengkao.timetable.ui.xuexitong.XuexitongViewModel
import com.fengkao.timetable.ui.theme.*
import com.fengkao.timetable.ui.navigation.PageStack

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    waterModel: WaterViewModel,
    showerModel: ShowerViewModel,
    xuexitongModel: XuexitongViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val water by waterModel.state.collectAsStateWithLifecycle()
    val shower by showerModel.state.collectAsStateWithLifecycle()
    val xuexitong by xuexitongModel.state.collectAsStateWithLifecycle()
    val infoModel: ProfileInfoViewModel = composeViewModel()
    // 倒数日的 ViewModel 提到页面级：入口卡片与管理页共用同一个实例，
    // 否则两处各自 reload 会导致入口显示的天数滞后。
    val countdownViewModel: com.fengkao.timetable.ui.countdown.CountdownViewModel = composeViewModel()
    val context = LocalContext.current
    val pageStateHolder = rememberSaveableStateHolder()
    var stack by rememberSaveable { mutableStateOf(listOf(ProfilePage.HOME.name)) }
    fun go(next: ProfilePage) { stack = pushProfilePage(stack, next) }
    fun back() { stack = popProfilePage(stack) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    var avatarPicker by remember { mutableStateOf(false) }

    // 相册选图：用系统图片选择器，只取图片，不申请存储权限（Android 13+ 推荐做法）
    val avatarLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setAvatar(uri)
    }
    if (avatarPicker) {
        avatarPicker = false
        avatarLauncher.launch(
            androidx.activity.result.PickVisualMediaRequest(
                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
            )
        )
    }
    val s = state.settings
    val student = state.schedule?.student
    val realName = student?.name?.takeIf { it.isNotBlank() } ?: s.account.ifBlank { "当前用户" }
    val name = s.nickname.takeIf { it.isNotBlank() } ?: realName
    val studentId = student?.studentId?.takeIf { it.isNotBlank() } ?: s.account
    val term = state.term ?: TermCalculator.autoTerm()
    val start = viewModel.termStartOf(s, term)
    val today = TermCalculator.today()
    val week = TermCalculator.weekOf(start, today)
    val weekText = when {
        today.isBefore(start) -> "尚未开学 · 共 ${s.termWeeks} 周"
        week > s.termWeeks -> "学期已结束 · 共 ${s.termWeeks} 周"
        else -> "当前第 $week 周 · 共 ${s.termWeeks} 周"
    }
    SettingsTheme {
        // 倒数日组件被点击时，直接跳到倒数日期管理页。
        // LaunchedEffect 在首次组合和 key 变化时都会执行，所以即使 ProfileScreen
        // 是在 flag 已置位后才组合的（用户在别的 tab 时点了组件），也能正确跳转。
        LaunchedEffect(state.openCountdownRequested) {
            if (state.openCountdownRequested) {
                stack = pushProfilePage(listOf(ProfilePage.HOME.name), ProfilePage.COUNTDOWN)
                viewModel.consumeOpenCountdown()
            }
        }
        PageStack(stack, ::back) { key ->
        val page = ProfilePage.valueOf(key)
        if (page == ProfilePage.INSIGHTS) DiscoverScreen(viewModel, onBack = ::back)
        // 倒数日页面自己带 LazyColumn，必须脱离 SettingsPage 的 verticalScroll，
        // 否则嵌套滚动会因高度无限大而崩溃（白屏闪退）。
        else if (page == ProfilePage.COUNTDOWN)
            com.fengkao.timetable.ui.countdown.CountdownScreen(
                viewModel = countdownViewModel,
                onBack = ::back,
            )
        else pageStateHolder.SaveableStateProvider(page.name) {
        SettingsPage(page.title, if (page == ProfilePage.HOME) null else ::back) {
            when (page) {
                ProfilePage.HOME -> {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardWhite)
                        .clickable { go(ProfilePage.ACCOUNT) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        StudentAvatar(name, avatarFile = s.avatarFile)
                        Column(Modifier.weight(1f)) {
                            Text(name, color = InkDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("学号 ${studentId.ifBlank { "暂无信息" }}", color = InkGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray)
                    }
                    SettingsSection("课程与同步") {
                        SettingsItem("课程表设置", Icons.Outlined.CalendarMonth, "学期、上课时间、显示设置", divider = true) { go(ProfilePage.SCHEDULE) }
                        SettingsItem("桌面组件", Icons.Outlined.Widgets, "把「下一节课」放到桌面", divider = true) {
                            context.startActivity(
                                android.content.Intent(context, com.fengkao.timetable.ui.widget.WidgetGalleryActivity::class.java)
                            )
                        }
                        SettingsItem("同步与数据", Icons.Outlined.Sync, "教务同步、自动更新") { go(ProfilePage.SYNC) }
                    }
                    SettingsSection("学习工具") {
                        com.fengkao.timetable.ui.countdown.CountdownEntry(countdownViewModel) {
                            go(ProfilePage.COUNTDOWN)
                        }
                    }
                    SettingsSection("学习通") { SettingsItem("学习通账户", Icons.Outlined.Notifications, "通知 · 待办") { go(ProfilePage.XUEXITONG) } }
                    SettingsSection("其他") {
                        SettingsItem("应用设置", Icons.Outlined.Settings, divider = true) { go(ProfilePage.APP) }
                        SettingsItem("关于", Icons.Outlined.Info) { go(ProfilePage.ABOUT) }
                    }
                }
                ProfilePage.ACCOUNT -> {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudentAvatar(name, large = true, avatarFile = s.avatarFile)
                        Text(name, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = InkDark)
                        Text("学号 ${studentId.ifBlank { "暂无信息" }}", color = InkGray, fontSize = 13.sp)
                    }
                    SettingsSection {
                        SettingsItem("编辑昵称与头像", Icons.Outlined.Badge, "自定义显示名称与头像", divider = true) { go(ProfilePage.EDIT_PROFILE) }
                        SettingsItem("个人信息", Icons.Outlined.Person, divider = true) { go(ProfilePage.PERSONAL_INFO) }
                        SettingsItem("教务系统账户", Icons.Outlined.School) { go(ProfilePage.TEACHING_ACCOUNT) }
                    }
                    SettingsSection(danger = true) {
                        SettingsItem("退出当前用户", Icons.AutoMirrored.Outlined.Logout, danger = true,
                            enabled = !state.syncing && !state.backgroundSyncing) { confirm = "user" }
                    }
                    if (state.syncing || state.backgroundSyncing) SettingsHint("正在同步，完成后可退出当前用户")
                }
                ProfilePage.EDIT_PROFILE -> {
                    EditProfilePage(
                        nickname = s.nickname,
                        realName = realName,
                        avatarFile = s.avatarFile,
                        onNickname = viewModel::setNickname,
                        onPickAvatar = { avatarPicker = true },
                        onClearAvatar = viewModel::clearAvatar,
                    )
                }
                ProfilePage.PERSONAL_INFO -> {
                    SettingsSection {
                        SettingsValue("姓名", student?.name.orEmpty()); SettingsValue("学号", studentId)
                        SettingsValue("专业", student?.major.orEmpty()); SettingsValue("年级", student?.grade.orEmpty())
                        SettingsValue("学院", student?.department.orEmpty()); SettingsValue("班级", student?.className.orEmpty())
                    }
                    SettingsHint(if (student == null) "暂无学生信息，完成教务同步后会自动显示" else "个人信息来自教务系统，本页仅展示当前学生身份")
                }
                ProfilePage.TEACHING_ACCOUNT -> {
                    SettingsSection {
                        SettingsValue("账号", maskAccount(s.account)); SettingsValue("账户状态", if (state.loggedIn) "已绑定" else "未绑定")
                        SettingsValue("同步凭据", if (s.passwordEnc.isNotBlank()) "已加密保存" else "未保存，自动同步不可用")
                    }
                    SettingsHint("更换当前用户请返回个人账户退出后重新登录。")
                }
                ProfilePage.SCHEDULE -> {
                    SettingsSection {
                        SettingsItem("学期设置", Icons.Outlined.CalendarMonth, weekText, divider = true) { go(ProfilePage.TERM) }
                        SettingsItem("上课时间", Icons.Outlined.Schedule, divider = true) { go(ProfilePage.PERIODS) }
                        SettingsSwitchItem("显示周末", Icons.Outlined.DateRange, "在课程表中显示周六 / 周日", s.showWeekend, viewModel::setShowWeekend)
                    }
                    SettingsSection { SettingsItem("管理已添加课程", Icons.AutoMirrored.Outlined.List) { go(ProfilePage.COURSES) } }
                }
                ProfilePage.TERM -> {
                    SettingsSection {
                        SettingsValue("当前学期", term.label)
                        SettingsItem("第一周第一天", Icons.Outlined.Event, value = start.toString(), divider = true) { editor = "date" }
                        SettingsItem("学期周数", Icons.Outlined.DateRange, value = "${s.termWeeks} 周") { editor = "weeks" }
                    }
                    SettingsHint(weekText)
                }
                ProfilePage.PERIODS -> {
                    SettingsSection {
                        s.periodTimes().forEach { SettingsValue("第 ${it.period} 节", "${it.startText()} – ${it.endText()}") }
                        SettingsItem("编辑上课时间", Icons.Outlined.Edit) { editor = "periods" }
                    }
                }
                ProfilePage.COURSES -> CourseManagement(state, viewModel)
                ProfilePage.SYNC -> {
                    SyncSummary(state, viewModel::refresh)
                    SettingsSection {
                        SettingsSwitchItem("自动更新课程表", Icons.Outlined.Sync,
                            "启动时自动同步，并每 ${SyncScheduler.PERIOD_HOURS} 小时后台更新", s.autoSync, viewModel::setAutoSync, divider = true)
                        SettingsItem("教务同步设置", Icons.Outlined.School, divider = true) { go(ProfilePage.TEACHING_SYNC) }
                        SettingsItem("课程表洞察", Icons.Outlined.Insights, "课程异动 · 课表统计") { go(ProfilePage.INSIGHTS) }
                    }
                }
                ProfilePage.TEACHING_SYNC -> {
                    SettingsSection {
                        SettingsValue("同步账号", maskAccount(s.account)); SettingsValue("数据来源", "强智教务系统")
                        SettingsItem("教务系统地址", Icons.Outlined.Language, value = hostOf(s.baseUrl)) { editor = "url" }
                    }
                    SettingsHint("同步使用已有教务账户和课表引擎，自动更新频率由现有后台任务管理。")
                    SettingsHint("当前适配广东茂名健康职业学院强智教务系统；地址仅供显示，修改不会切换学校。")
                }
                ProfilePage.SERVICES -> {
                    SettingsSection {
                        AccountItem("学习通账户", Icons.Outlined.Notifications, maskAccount(xuexitong.phone), xuexitong.loggedIn && !xuexitong.sessionExpired, xuexitong.busy, { go(ProfilePage.XUEXITONG) })
                    }
                    SettingsHint("学习通账户单独管理，用于通知与待办提醒。")
                }
                ProfilePage.WATER -> WaterAccountPage(water, waterModel) { confirm = it }
                ProfilePage.SHOWER -> ShowerAccountPage(shower, showerModel) { confirm = it }
                ProfilePage.XUEXITONG -> XuexitongAccountPage(xuexitong, xuexitongModel)
                ProfilePage.APP -> {
                    // 权限状态在这里实时读取：用户可能刚从系统设置页回来
                    var notifyGranted by remember { mutableStateOf(true) }
                    var exactGranted by remember { mutableStateOf(true) }
                    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    ) { notifyGranted = com.fengkao.timetable.data.permission.AppPermissions.hasNotification(context) }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        notifyGranted = com.fengkao.timetable.data.permission.AppPermissions.hasNotification(context)
                        exactGranted = com.fengkao.timetable.data.permission.AppPermissions.hasExactAlarm(context)
                    }
                    // 从系统设置返回后重新读一次（onResume 无法直接在 Compose 里拿到，用生命周期观察）
                    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                notifyGranted = com.fengkao.timetable.data.permission.AppPermissions.hasNotification(context)
                                exactGranted = com.fengkao.timetable.data.permission.AppPermissions.hasExactAlarm(context)
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    SettingsSection("通知与提醒权限") {
                        PermissionRow(
                            title = "通知权限",
                            subtitle = if (notifyGranted) "已开启，可收到笔记与学习通提醒"
                            else "未开启，课程笔记提醒和新通知收不到",
                            granted = notifyGranted,
                            actionLabel = if (notifyGranted) null else "去开启",
                            onAction = {
                                if (com.fengkao.timetable.data.permission.AppPermissions.canRequestNotification()) {
                                    permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    com.fengkao.timetable.data.permission.AppPermissions
                                        .openNotificationSettings(context)
                                }
                            },
                        )
                        if (!exactGranted) {
                            PermissionRow(
                                title = "精确闹钟",
                                subtitle = "未开启，笔记提醒与零点刷新可能延迟",
                                granted = false,
                                actionLabel = "去开启",
                                onAction = {
                                    com.fengkao.timetable.data.permission.AppPermissions
                                        .openExactAlarmSettings(context)
                                },
                                divider = false,
                            )
                        }
                    }
                    SettingsSection {
                        SettingsItem("外观", Icons.Outlined.DarkMode, value = ThemeMode.of(s.themeMode).label,
                            divider = true) { editor = "theme" }
                        SettingsItem("欢迎与初次设置", Icons.Outlined.WavingHand,
                            "账户连接、课表偏好", divider = true, onClick = viewModel::reopenWelcome)
                        SettingsItem("高级设置", Icons.Outlined.Settings) { go(ProfilePage.ADVANCED) }
                    }
                }
                ProfilePage.ADVANCED -> {
                    SettingsSection {
                        SettingsItem("教务连接设置", Icons.Outlined.Language, "地址与数据来源", divider = true) { go(ProfilePage.TEACHING_SYNC) }
                        SettingsSwitchItem("预测性返回手势", Icons.Outlined.Swipe, "返回时随手势预览上一页，可取消返回", s.predictiveBack, viewModel::setPredictiveBack)
                    }
                    SettingsHint("连接设置与同步与数据使用同一份配置")
                }
                ProfilePage.ABOUT -> AboutPage(
                    openLicenses = { go(ProfilePage.LICENSES) },
                    state = state,
                    onCheckUpdate = { viewModel.checkUpdate(manual = true) },
                    onOpenUpdate = { com.fengkao.timetable.ui.update.openUpdatePage(context, it) },
                )
                ProfilePage.LICENSES -> LicensesPage(infoModel)
                ProfilePage.INSIGHTS -> Unit
            }
        }
        }
        }
        ProfileEditors(editor, s, start, viewModel) { editor = null }
        confirm?.let { action ->
            val user = action == "user"
            val waterAction = action.startsWith("water")
            val relogin = action.endsWith("login")
            val service = if (waterAction) "喝水" else "洗澡"
            val busy = if (user) state.syncing || state.backgroundSyncing else if (waterAction) water.busy else shower.busy
            AlertDialog(onDismissRequest = { confirm = null }, title = { Text(if (user) "确认退出当前用户？" else if (relogin) "重新登录${service}账户？" else "退出${service}账户？") },
                text = { Text(if (user) "将清除本机保存的教务账号密码与课表缓存，之后需要重新登录。喝水与洗澡账户不受影响。"
                    else "仅移除${service}服务的登录凭据，保留同一账户的默认设备，其他账户不受影响。") },
                confirmButton = { TextButton(enabled = !busy, onClick = {
                    confirm = null
                    if (user) viewModel.logout() else if (waterAction) waterModel.logout() else showerModel.logout()
                }) { Text(if (relogin) "重新登录" else "退出", color = DangerFg) } },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } }, containerColor = CardWhite)
        }
    }
}

private fun hostOf(url: String) = runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)
