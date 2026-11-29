package com.fengkao.timetable.ui.qbank

/**
 * 题库内部的页面层级。
 *
 * 一级：题库列表（底部 tab 直接显示）
 * 二级：某个题库的详情 / 新建或编辑题库
 * 三级：添加或编辑题目、刷题、错题本、导入预览、导入导出
 *
 * 用和「我的」页相同的 [com.fengkao.timetable.ui.navigation.PageStack] 承载，
 * 所以进/退都带横向滑动 + 淡入淡出，与 App 其它页面一致。
 */
internal enum class QBankPage(val title: String) {
    BANKS("我的题库"),
    BANK("题库详情"),
    BANK_EDIT("新建题库"),
    DETAIL_EDIT("编辑题库"),
    QUESTION("添加题目"),
    QUESTION_EDIT("编辑题目"),
    QUIZ("刷题"),
    WRONG("错题本"),
    PREVIEW("导入预览"),
    PREVIEW_EDIT("校对题目"),
    IMPORT("导入题库"),
}

internal fun pushQBankPage(stack: List<String>, page: QBankPage): List<String> =
    if (stack.lastOrNull() == page.name) stack else stack + page.name

internal fun popQBankPage(stack: List<String>): List<String> =
    if (stack.size > 1) stack.dropLast(1) else listOf(QBankPage.BANKS.name)
