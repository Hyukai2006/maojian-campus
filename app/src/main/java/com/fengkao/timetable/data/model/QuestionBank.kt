package com.fengkao.timetable.data.model

import kotlinx.serialization.Serializable

/**
 * 一个独立题库。
 *
 * 之前所有题目挤在一个池子里，无法区分「内科」「外科」这类资料；
 * 现在每个题库彼此独立，各自的题目、错题记录都分开。
 *
 * [id] 生成后不变，题目用 [Question.bankId] 指向它。
 */
@Serializable
data class QuestionBank(
    val id: String = "",
    val name: String = "",
    /** 新建时间 */
    val createdAt: Long = 0L,
    /** 最后修改时间（改名、加题都会更新） */
    val updatedAt: Long = 0L,
) {
    val isValid: Boolean get() = name.isNotBlank()

    companion object {
        /** 老版本数据迁移用的兜底题库 id */
        const val DEFAULT_ID = "default"
        const val DEFAULT_NAME = "我的题库"
        /** 题库名长度上限，避免列表被撑破 */
        const val NAME_MAX = 20
    }
}
